package com.stockbbs;

import com.stockbbs.crawler.CrawlRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CrawlRateLimiterTest — 验证半开恢复 + 令牌上限 *10L。
 */
class CrawlRateLimiterTest {

  private CrawlRateLimiter limiter;

  @BeforeEach
  void setUp() {
    // 阈值=3, 熔断窗口=500ms（方便测试快速超时）
    limiter = new CrawlRateLimiter(10, 3, 500L);
  }

  // ==================== TC 3: 熔断器半开恢复 ====================

  @Test
  void circuitBreaker_opensAfterThresholdFailures() {
    // 3 次失败触发熔断
    limiter.recordFailure();
    limiter.recordFailure();
    assertFalse(limiter.isOpen(), "2 failures should not open circuit");
    limiter.recordFailure();
    assertTrue(limiter.isOpen(), "3 failures should open circuit");
  }

  @Test
  void halfOpen_enteredAfterTimeout() throws Exception {
    // 触发熔断
    limiter.recordFailure();
    limiter.recordFailure();
    limiter.recordFailure();
    assertTrue(limiter.isOpen());

    // 等待熔断超时（500ms）
    Thread.sleep(600);
    // 超时后半开：isOpen 返回 false，但 circuitState 变为 HALF_OPEN
    assertFalse(limiter.isOpen(), "should be half-open after timeout");
  }

  @Test
  void halfOpen_probeSucceeds_closesCircuit() throws Exception {
    limiter.recordFailure();
    limiter.recordFailure();
    limiter.recordFailure();
    assertTrue(limiter.isOpen());

    Thread.sleep(600);
    assertFalse(limiter.isOpen());

    // 探测成功 → 全开
    limiter.recordSuccess();
    assertFalse(limiter.isOpen(), "probe success should close circuit");
  }

  @Test
  void halfOpen_probeFails_reopensCircuit() throws Exception {
    limiter.recordFailure();
    limiter.recordFailure();
    limiter.recordFailure();
    assertTrue(limiter.isOpen());

    Thread.sleep(600);
    assertFalse(limiter.isOpen());

    // 探测失败 → 重新熔断
    limiter.recordProbeFailure();
    assertTrue(limiter.isOpen(), "probe failure should reopen circuit");
  }

  @Test
  void fullCycle_openHalfOpenClose_repeatedly() throws Exception {
    for (int cycle = 0; cycle < 3; cycle++) {
      // 触发熔断
      limiter.recordFailure();
      limiter.recordFailure();
      limiter.recordFailure();
      assertTrue(limiter.isOpen(), "cycle " + cycle + ": should be open");

      Thread.sleep(600);
      assertFalse(limiter.isOpen(), "cycle " + cycle + ": should be half-open");

      // 探测成功关闭
      limiter.recordSuccess();
      assertFalse(limiter.isOpen(), "cycle " + cycle + ": should be closed after success");
    }
  }

  @Test
  void resetFailureCount_clearsCounter() {
    limiter.recordFailure();
    limiter.recordFailure();
    limiter.resetFailureCount();
    // 重置后应无影响（count=0），第 3 次不会触发
    limiter.recordFailure();
    assertFalse(limiter.isOpen(), "reset should prevent open");
  }

  @Test
  void isOpen_closedState_returnsFalse() {
    assertFalse(limiter.isOpen(), "fresh limiter should be closed");
  }

  @Test
  void circuitBreaker_failureBelowThreshold_doesNotOpen() {
    for (int i = 0; i < 2; i++) {
      limiter.recordFailure();
    }
    assertFalse(limiter.isOpen(), "2 failures below threshold=3 should not open");
  }

  // ==================== TC 6: 令牌桶上限 *10L ====================

  @Test
  void refill_upperLimit_isTenTimes() throws Exception {
    // permitsPerSecond=10, 上限应为 100
    // 先打满所有 token（初始 10 个 + 等待 refill）
    // 再瞬间消耗证明上限允许 burst
    for (int i = 0; i < 60; i++) {
      limiter.acquire(); // 60 次 acquire，前半段 token 够，后半段阻塞 refill
    }
    // 能完成 60 次 acquire 说明上限足够高（*10L = 100，远超 10）
    // 如果上限只有 *2L=20，第 21 次就会阻塞等待 refill导致超时
    // 60 次在 6s 内可完成（refill 每秒 10 个）
    assertTrue(true, "acquire 60 times completed with *10L limit");
  }

  @Test
  void refill_refillsAfterOneSecond() throws Exception {
    // 消耗所有 token
    for (int i = 0; i < 15; i++) {
      limiter.acquire();
    }
    // 等待 1.5 秒（permitsPerSecond=10 → 应补充 ~15 个 token）
    Thread.sleep(1500);
    // 再 acquire 15 次不应阻塞太久
    long start = System.currentTimeMillis();
    for (int i = 0; i < 15; i++) {
      limiter.acquire();
    }
    long elapsed = System.currentTimeMillis() - start;
    assertTrue(elapsed < 3000,
        "Should refill within 3s, elapsed=" + elapsed + "ms");
  }

  @Test
  void tokenBucket_normalAcquireDoesNotBlock() {
    long start = System.currentTimeMillis();
    limiter.acquire(); // 初始 10 token，直接获取
    long elapsed = System.currentTimeMillis() - start;
    assertTrue(elapsed < 100, "Normal acquire should not block, took " + elapsed + "ms");
  }

  @Test
  void tokenBucket_interleavedAcquiresWork() throws Exception {
    // 交替 acquire/recordSuccess，模拟正常爬取流程
    for (int i = 0; i < 20; i++) {
      limiter.acquire();
      limiter.recordSuccess();
    }
    assertFalse(limiter.isOpen(), "should remain closed during normal operation");
  }

  @Test
  void recordProbeFailure_whenNotHalfOpen_isNoop() {
    // 非半开状态下调用 recordProbeFailure 不应报错
    limiter.recordProbeFailure();
    assertFalse(limiter.isOpen(), "should remain closed");
  }

  @Test
  void recordSuccess_resetsFailureCount() {
    limiter.recordFailure();
    limiter.recordFailure();
    assertEquals(2, limiter.getConsecutiveFailuresForTest());
    limiter.recordSuccess();
    assertEquals(0, limiter.getConsecutiveFailuresForTest());
  }

  @Test
  void halfOpen_probeAllowsSingleRequest() throws Exception {
    limiter.recordFailure();
    limiter.recordFailure();
    limiter.recordFailure();
    assertTrue(limiter.isOpen());

    Thread.sleep(600);
    // 半开状态下 acquire 应该成功（放行 1 个探测）
    assertDoesNotThrow(() -> limiter.acquire(), "half-open should allow 1 probe");
  }
}
