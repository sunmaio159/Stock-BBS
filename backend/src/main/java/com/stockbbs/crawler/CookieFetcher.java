package com.stockbbs.crawler;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.*;

/**
 * 通过 Puppeteer 打开股吧页面，获取带 session 的 Cookie。
 *
 * 流程:
 *   1. 无头 Chromium 访问 https://guba.eastmoney.com/list,600519.html
 *   2. 等待页面加载（触发 XHR，服务端下发 session cookie）
 *   3. 提取 .eastmoney.com 下所有 cookie，拼接为 "k1=v1; k2=v2" 字符串
 *   4. 写入 CookieManager（文件持久化 + 内存缓存双写）
 */
@Component
public class CookieFetcher {

    private static final Logger log = LoggerFactory.getLogger(CookieFetcher.class);

    /** 访问目标页（任何股吧列表页均可，选择流动性最高的 600519） */
    private static final String TARGET_URL = "https://guba.eastmoney.com/list,600519.html";

    /** Puppeteer node 脚本（内嵌，避免外部文件依赖） */
    private static final String PYTHON_SCRIPT_RAW = """
 import asyncio
 import sys

 async def main():
     try:
         from playwright.async_api import async_playwright
     except ImportError:
         print("COOKIE_ERROR: playwright not installed. Run: pip install playwright")
         sys.exit(1)

     url = "https://guba.eastmoney.com/list,600519.html"
     async with async_playwright() as p:
         browser = await p.chromium.launch(headless=True)
         page = await browser.new_page(
             user_agent='Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36'
         )
         await page.goto(url, wait_until="domcontentloaded", timeout=30000)
         await page.wait_for_timeout(4000)
         await page.evaluate("window.scrollBy(0, 600)")
         await page.wait_for_timeout(2000)

         cookies = await page.context().cookies()
         em_cookies = [
             f"{c['name']}={c['value']}"
             for c in cookies
             if c['domain'].endswith('eastmoney.com') or c['domain'].endswith('dfcfw.com')
         ]
         await browser.close()

         if em_cookies:
             print("COOKIE_START:" + "; ".join(em_cookies) + ":COOKIE_END")
             print("EASTMONEY_COOKIE_COUNT:" + str(len(em_cookies)))
         else:
             print("COOKIE_ERROR: no eastmoney cookies extracted")

 if __name__ == "__main__":
     asyncio.run(main())
 """;

 private static final String PUPPETEER_SCRIPT = """
        const puppeteer = require('puppeteer');
        (async () => {
          const browser = await puppeteer.launch({
            headless: 'new',
            args: ['--no-sandbox', '--disable-setuid-sandbox', '--disable-dev-shm-usage', '--disable-gpu']
          });
          try {
            const page = await browser.newPage();
            await page.setUserAgent('Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36');
            await page.setExtraHTTPHeaders({
              'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8',
              'Accept-Language': 'zh-CN,zh;q=0.9,en;q=0.8',
              'Cache-Control': 'no-cache'
            });

            const resp = await page.goto('TARGET_URL', {
              waitUntil: 'domcontentloaded',
              timeout: 30000
            });

            // 等待几秒让页面 JS 执行完（触发 getData 等 XHR）
            await page.waitForTimeout(4000);
            await page.evaluate(() => window.scrollBy(0, 600));
            await page.waitForTimeout(2000);

            const cookies = await page.context().cookies();
            const eastmoneyCookies = cookies
              .filter(c => c.domain().endsWith('eastmoney.com') || c.domain().endsWith('dfcfw.com'))
              .map(c => c.name() + '=' + c.value)
              .join('; ');

            // 输出纯 cookie 字符串（stdout 首行）
            console.log('COOKIE_START:' + eastmoneyCookies + ':COOKIE_END');
            console.log('COOKIE_COUNT:' + cookies.length);
            console.log('EASTMONEY_COOKIE_COUNT:' + cookies.filter(c => c.domain().endsWith('eastmoney.com') || c.domain().endsWith('dfcfw.com')).length);
          } catch (e) {
            console.log('COOKIE_ERROR:' + e.message);
          } finally {
            await browser.close();
          }
        })();
        """;

 @Value("${cookie.refresh-interval-minutes:45}")
 private int refreshIntervalMinutes;

 @Value("${cookie.fetcher-mode:python}") // python | node | manual
 private String fetcherMode;

 @Value("${cookie.python-path:python}")
 private String pythonPath;

 @Value("${cookie.script-path:}")
 private String scriptPath; // Python 脚本的绝对路径，留空则使用内嵌脚本

 @Value("${cookie.puppeteer-path:}")
 private String puppeteerScriptPath;

 private final RestTemplate restTemplate;
 private volatile String cachedCookie;
 private volatile long lastFetchTime = 0;
 private static final long COOKIE_TTL_MS = 40 * 60 * 1000L; // 40 分钟有效期

 public CookieFetcher(RestTemplate restTemplate) {
 this.restTemplate = restTemplate;
 }

    /**
     * 获取当前有效 Cookie（内存缓存命中则直接返回，否则同步刷新）。
     */
    public synchronized String getCookie() {
        long now = System.currentTimeMillis();
        if (cachedCookie == null || cachedCookie.isBlank() || (now - lastFetchTime) > COOKIE_TTL_MS) {
            log.info("[cookie-fetcher] cache miss or expired, refreshing...");
            refresh();
        }
        return cachedCookie;
    }

 /** 内嵌 Python 脚本（Playwright 版），避免外部文件依赖 */
 private static final String PYTHON_SCRIPT = """
 import asyncio
 import sys
 import os

 async def main():
     try:
         from playwright.async_api import async_playwright
     except ImportError:
         print("COOKIE_ERROR: playwright not installed. Run: pip install playwright")
         sys.exit(1)

     url = "https://guba.eastmoney.com/list,600519.html"
     async with async_playwright() as p:
         browser = await p.chromium.launch(headless=True)
         page = await browser.new_page(
             user_agent='Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36'
         )
         await page.goto(url, wait_until="domcontentloaded", timeout=30000)
         await page.wait_for_timeout(4000)
         await page.evaluate("window.scrollBy(0, 600)")
         await page.wait_for_timeout(2000)

         cookies = await page.context().cookies()
         em_cookies = [
             f"{c['name']}={c['value']}"
             for c in cookies
             if c['domain'].endswith('eastmoney.com') or c['domain'].endswith('dfcfw.com')
         ]
         await browser.close()

         if em_cookies:
             print("COOKIE_START:" + "; ".join(em_cookies) + ":COOKIE_END")
             print("EASTMONEY_COOKIE_COUNT:" + str(len(em_cookies)))
         else:
             print("COOKIE_ERROR: no eastmoney cookies extracted")

 if __name__ == "__main__":
     asyncio.run(main())
 """;

 /**
  * 触发一次 Cookie 刷新（同步阻塞，由 @Scheduled 定时调用）。
  * 支持三种模式：
  *   python  — 调用 Playwright Python 脚本（默认）
  *   node    — 调用 Puppeteer Node 脚本（旧版）
  *   manual  — 跳过自动获取，仅从文件加载（需人工写入 cookie）
  */
 public synchronized void refresh() {
     if ("manual".equalsIgnoreCase(fetcherMode)) {
         log.info("[cookie-fetcher] manual mode, skip auto refresh, load from file only");
         loadFromFile();
         return;
     }

     if ("python".equalsIgnoreCase(fetcherMode)) {
         refreshWithPython();
     } else {
         refreshWithNode();
     }
 }

 /** 使用 Python Playwright 脚本获取 Cookie */
 private void refreshWithPython() {
     try {
         String script = buildPythonScript();
         ProcessBuilder pb = new ProcessBuilder(pythonPath, "-c", script);
         pb.redirectErrorStream(true);
         Process proc = pb.start();
         String output = new String(proc.getInputStream().readAllBytes());
         int exitCode = proc.waitFor();

         if (exitCode != 0) {
             log.warn("[cookie-fetcher] python exitCode={} output={}", exitCode, output.substring(0, Math.min(200, output.length())));
             return;
         }

         String cookie = extractCookie(output);
         if (cookie != null && !cookie.isBlank() && !cookie.startsWith("COOKIE_ERROR")) {
             cachedCookie = cookie;
             lastFetchTime = System.currentTimeMillis();
             persistToFile(cookie);
             log.info("[cookie-fetcher] refreshed cookie via python len={}", cookie.length());
         } else {
             log.warn("[cookie-fetcher] python failed to extract cookie, output: {}", output.substring(0, Math.min(200, output.length())));
         }
     } catch (Exception e) {
         log.warn("[cookie-fetcher] python exception: {}", e.getMessage());
     }
 }

 /** 使用 Node Puppeteer 脚本获取 Cookie（旧版兼容） */
 private void refreshWithNode() {
     String script = buildScript();
     try {
         ProcessBuilder pb = new ProcessBuilder("node", "-e", script);
         pb.redirectErrorStream(true);
         Process proc = pb.start();
         String output = new String(proc.getInputStream().readAllBytes());
         int exitCode = proc.waitFor();

         if (exitCode != 0) {
             log.warn("[cookie-fetcher] node exitCode={} output={}", exitCode, output.substring(0, Math.min(200, output.length())));
             return;
         }

         String cookie = extractCookie(output);
         if (cookie != null && !cookie.isBlank() && !cookie.startsWith("COOKIE_ERROR")) {
             cachedCookie = cookie;
             lastFetchTime = System.currentTimeMillis();
             persistToFile(cookie);
             log.info("[cookie-fetcher] refreshed cookie via node len={}", cookie.length());
         } else {
             log.warn("[cookie-fetcher] node failed to extract cookie, output: {}", output.substring(0, Math.min(200, output.length())));
         }
     } catch (Exception e) {
         log.warn("[cookie-fetcher] node exception: {}", e.getMessage());
     }
 }

    // ==================== 工具方法 ====================

 private String buildPythonScript() {
     // 如果配置了外部 Python 脚本路径，优先读取外部文件
     if (scriptPath != null && !scriptPath.isBlank()) {
         try {
             return new String(java.nio.file.Files.readAllBytes(java.nio.file.Path.of(scriptPath)));
         } catch (Exception e) {
             log.warn("[cookie-fetcher] failed to read external python script from {}, falling back to embedded", scriptPath);
         }
     }
     // 使用内嵌脚本
     return PYTHON_SCRIPT;
 }

 private String buildScript() {
     return PUPPETEER_SCRIPT.replace("TARGET_URL", TARGET_URL);
 }

    private static String extractCookie(String output) {
        int start = output.indexOf("COOKIE_START:");
        int end = output.indexOf(":COOKIE_END");
        if (start >= 0 && end > start) {
            return output.substring(start + "COOKIE_START:".length(), end);
        }
        // fallback: 取最后一行
        String[] lines = output.split("\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].trim();
            if (line.contains("=") && !line.startsWith("COOKIE_")) return line;
        }
        return null;
    }

    public long getLastFetchTime() { return lastFetchTime; }
    public String getCachedCookie() { return cachedCookie; }

    // ==================== 文件持久化 ====================

    private void persistToFile(String cookie) {
        try {
            java.nio.file.Files.writeString(
                    resolveProjectRootCookiePath(),
                    cookie,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.TRUNCATE_EXISTING);
        } catch (Exception e) {
            log.warn("[cookie-fetcher] persist failed: {}", e.getMessage());
        }
    }

    private void loadFromFile() {
        try {
            java.nio.file.Path p = resolveProjectRootCookiePath();
            if (java.nio.file.Files.exists(p)) {
                String content = java.nio.file.Files.readString(p).trim();
                if (!content.isBlank()) {
                    cachedCookie = content;
                    lastFetchTime = System.currentTimeMillis();
                    log.info("[cookie-fetcher] loaded cookie from file len={}", content.length());
                }
            }
        } catch (Exception e) {
            log.warn("[cookie-fetcher] load file failed: {}", e.getMessage());
        }
    }

    private java.nio.file.Path resolveProjectRootCookiePath() {
        java.nio.file.Path workDir = java.nio.file.Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        java.nio.file.Path projectRoot = "backend".equals(workDir.getFileName().toString()) && workDir.getParent() != null
                ? workDir.getParent()
                : workDir;
        return projectRoot.resolve("guba_cookie.txt");
    }
}
