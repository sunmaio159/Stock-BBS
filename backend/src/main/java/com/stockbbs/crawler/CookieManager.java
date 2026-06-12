package com.stockbbs.crawler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Cookie 管理：内存缓存 + 文件持久化双写。
 * CookieFetcher 刷新后写入此处，CommentCrawler 从这里读。
 */
@Component
public class CookieManager {

    private static final Logger log = LoggerFactory.getLogger(CookieManager.class);

    private static final String COOKIE_FILE_NAME = "guba_cookie.txt";
    private static final String COOKIE_STORE_KEY = "EAST_MONEY_GUBA_COOKIE";

    private final CookieFetcher cookieFetcher;
    private final Path cookieFilePath;

    private volatile String cachedCookie;
    private volatile long lastRefreshTime = 0;
    private static final long TTL_MS = 40 * 60 * 1000L; // 40 分钟

    public CookieManager(CookieFetcher cookieFetcher) {
        this.cookieFetcher = cookieFetcher;
        this.cookieFilePath = resolveProjectRootCookiePath();
        loadFromFile(); // 启动时尝试从文件恢复
    }

    // ==================== 公开接口 ====================

    /**
     * 获取当前 Cookie（带缓存和 TTL）。
     */
    public synchronized String getCookie() {
        long now = System.currentTimeMillis();
        if (isCacheValid(now)) {
            return cachedCookie;
        }
        loadFromFile();
        if (isCacheValid(System.currentTimeMillis())) {
            return cachedCookie;
        }
        // 缓存过期且文件无可用 Cookie → 尝试刷新
        refreshCookie();
        return cachedCookie;
    }

    /**
     * 当前 Cookie 是否有效（非空且包含必要字段）。
     */
    public synchronized boolean isCookieValid() {
        String cookie = getCookie();
        return cookie != null
                && !cookie.isBlank()
                && cookie.contains("=")
                && !cookie.startsWith("COOKIE_ERROR");
    }

    /**
     * 刷新 Cookie（同步，由定时任务调用）。
     */
    public synchronized void refreshCookie() {
        cookieFetcher.refresh();
        String fresh = cookieFetcher.getCachedCookie();
        if (fresh != null && !fresh.isBlank()) {
            cachedCookie = fresh;
            lastRefreshTime = System.currentTimeMillis();
            persistToFile(fresh);
            log.info("[cookie-manager] refreshed & persisted cookie len={}", fresh.length());
        } else {
            log.warn("[cookie-manager] refresh returned empty cookie");
        }
    }

    /**
     * 返回距离上次刷新的时间（毫秒）。
     */
    public long getAgeMs() {
        return System.currentTimeMillis() - lastRefreshTime;
    }

    // ==================== 文件持久化 ====================

    private void persistToFile(String cookie) {
        try {
            Files.writeString(cookieFilePath, cookie,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            log.warn("[cookie-manager] persist failed: {}", e.getMessage());
        }
    }

    private void loadFromFile() {
        try {
            if (Files.exists(cookieFilePath)) {
                String content = Files.readString(cookieFilePath).trim();
                if (!content.isBlank()) {
                    cachedCookie = content;
                    lastRefreshTime = System.currentTimeMillis();
                    log.info("[cookie-manager] loaded cookie from file len={}", content.length());
                }
            }
        } catch (IOException e) {
            log.warn("[cookie-manager] load file failed: {}", e.getMessage());
        }
    }

    private Path resolveProjectRootCookiePath() {
        Path workDir = Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        Path projectRoot = "backend".equals(workDir.getFileName().toString()) && workDir.getParent() != null
                ? workDir.getParent()
                : workDir;
        return projectRoot.resolve(COOKIE_FILE_NAME);
    }

    private boolean isCacheValid(long now) {
        return cachedCookie != null
                && !cachedCookie.isBlank()
                && (now - lastRefreshTime) < TTL_MS;
    }
}
