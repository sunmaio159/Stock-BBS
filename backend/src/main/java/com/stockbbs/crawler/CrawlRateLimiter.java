package com.stockbbs.crawler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 全局速率限制器 + 简单熔断（带半开恢复）。
 * - 基于令牌桶算法，每秒补充 token 到 quota
 * - acquire() 阻塞直到拿到 token
 * - 连续失败计数触发熔断，熔断超时后半开试探恢复
 */
public class CrawlRateLimiter {

  // Circuit breaker states
  private static final int CLOSED = 0;
  private static final int OPEN = 1;
  private static final int HALF_OPEN = 2;

  private static final Logger log = LoggerFactory.getLogger(CrawlRateLimiter.class);

  private final int permitsPerSecond;
  private final AtomicLong availableTokens;
  private final AtomicLong lastRefillNanos;

  // 熔断状态
  private final int failureThreshold;
  private final long circuitBreakerMillis;
  private final AtomicInteger consecutiveFailures;
  private volatile long circuitOpenUntil = 0;
  private volatile int circuitState = CLOSED; // 0=closed 1=open 2=half-open

  public CrawlRateLimiter(int permitsPerSecond) {
    this(permitsPerSecond, 3, 5 * 60 * 1000L);
  }

  public CrawlRateLimiter(int permitsPerSecond, int failureThreshold, long circuitBreakerMillis) {
    this.permitsPerSecond = permitsPerSecond;
    this.failureThreshold = failureThreshold;
    this.circuitBreakerMillis = circuitBreakerMillis;
    this.availableTokens = new AtomicLong(permitsPerSecond);
    this.lastRefillNanos = new AtomicLong(System.nanoTime());
    this.consecutiveFailures = new AtomicInteger(0);
  }

  public int getPermitsPerSecond() {
    return permitsPerSecond;
  }

  /**
   * 获取一个令牌。阻塞直到可用。
   * 半开状态下放行 1 个探测请求。
   */
  public synchronized void acquire() {
    if (isOpen()) {
      throw new RuntimeException("Circuit breaker is open, request blocked");
    }
    refill();

    // 半开状态：只放行 1 个探测请求
    if (circuitState == HALF_OPEN) {
      // 消耗 1 token 做探测
      availableTokens.compareAndSet(availableTokens.get(), availableTokens.get() - 1);
      log.info("[circuit-breaker] half-open probe: allowing 1 test request");
      return;
    }

    while (true) {
      long current = availableTokens.get();
      if (current > 0) {
        if (availableTokens.compareAndSet(current, current - 1)) {
          return;
        }
      } else {
        // 无可用令牌，休眠约 1/permitsPerSecond 秒再试
        long sleepMs = Math.max(1, 1000 / permitsPerSecond);
        try {
          Thread.sleep(sleepMs);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new RuntimeException("Interrupted while waiting for rate limit token", e);
        }
        refill();
      }
    }
  }

  /**
   * 记录一次失败，可能触发熔断
   */
  public void recordFailure() {
    int count = consecutiveFailures.incrementAndGet();
    if (count >= failureThreshold) {
      circuitOpenUntil = System.currentTimeMillis() + circuitBreakerMillis;
      circuitState = OPEN;
      log.warn("[circuit-breaker] opened for {}ms due to {} consecutive failures",
          circuitBreakerMillis, count);
    }
  }

  /**
   * 记录成功，重置熔断计数器
   */
  public void recordSuccess() {
    consecutiveFailures.set(0);
    if (circuitState == HALF_OPEN) {
      // 半开探测成功 → 全开
      circuitOpenUntil = 0;
      circuitState = CLOSED;
      log.info("[circuit-breaker] half-open probe succeeded, closing circuit");
    }
  }

  /**
   * 记录半开状态下的探测失败 → 重新打开熔断
   */
  public void recordProbeFailure() {
    if (circuitState == HALF_OPEN) {
      circuitOpenUntil = System.currentTimeMillis() + circuitBreakerMillis;
      circuitState = OPEN;
      consecutiveFailures.set(0); // 重置计数，等待下次半开
      log.warn("[circuit-breaker] half-open probe failed, reopened for {}ms", circuitBreakerMillis);
    }
  }

  /**
   * 熔断是否打开
   */
  public boolean isOpen() {
    if (circuitOpenUntil == 0 && circuitState == CLOSED) {
      return false;
    }

    long now = System.currentTimeMillis();
    if (now >= circuitOpenUntil) {
      if (circuitState == OPEN) {
        // 熔断超时 → 进入半开状态
        circuitState = HALF_OPEN;
        log.info("[circuit-breaker] timeout elapsed, entering half-open state");
      }
      return false;
    }
    return true;
  }

  public void resetFailureCount() {
    consecutiveFailures.set(0);
  }

  private void refill() {
    long now = System.nanoTime();
    long last = lastRefillNanos.get();
    long elapsedNanos = now - last;

    if (elapsedNanos < 1_000_000_000L) {
      return;
    }

    if (lastRefillNanos.compareAndSet(last, now)) {
      long tokensToAdd = (elapsedNanos * permitsPerSecond) / 1_000_000_000L;
      if (tokensToAdd > 0) {
        long current = availableTokens.get();
        // 上限改为 permitsPerSecond * 10L，允许更大 burst
        long maxTokens = (long) permitsPerSecond * 10L;
        long newTokens = Math.min(current + tokensToAdd, maxTokens);
        availableTokens.compareAndSet(current, newTokens);
      }
    }
  }

  // Test accessor: expose consecutive failure count for assertions
  public int getConsecutiveFailuresForTest() {
    return consecutiveFailures.get();
  }
}
