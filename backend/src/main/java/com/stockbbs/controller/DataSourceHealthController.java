package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

/**
 * 数据源健康检查控制器
 * 对各外部数据源执行快速连通性检测，返回状态供前端展示
 */
@RestController
@RequestMapping("/api/datasource-health")
public class DataSourceHealthController {

    private final HttpClient httpClient;

    /** 待检测的数据源定义 */
    private static final List<Map<String, String>> DATA_SOURCES = List.of(
        Map.of("id", "push2", "name", "东方财富 push2", "url", "https://push2.eastmoney.com/api/qt/stock/get?secid=1.000001&fields=f12,f14"),
        Map.of("id", "sina", "name", "新浪财经", "url", "https://hq.sinajs.cn/list=sh000001"),
        Map.of("id", "tencent", "name", "腾讯财经", "url", "https://qt.gtimg.cn/q=sh000001"),
        Map.of("id", "eastmoney", "name", "东方财富行情", "url", "https://quote.eastmoney.com/sh000001.html")
    );

    public DataSourceHealthController() {
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    }

    /** 获取所有数据源健康状态 */
    @GetMapping
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> checkAll() {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, String> ds : DATA_SOURCES) {
            Map<String, Object> status = new LinkedHashMap<>();
            status.put("id", ds.get("id"));
            status.put("name", ds.get("name"));
            long start = System.currentTimeMillis();
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(ds.get("url")))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .GET()
                    .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                long elapsed = System.currentTimeMillis() - start;
                status.put("status", response.statusCode() == 200 ? "UP" : "DEGRADED");
                status.put("statusCode", response.statusCode());
                status.put("latencyMs", elapsed);
                status.put("message", response.statusCode() == 200 ? "正常" : "HTTP " + response.statusCode());
            } catch (Exception e) {
                long elapsed = System.currentTimeMillis() - start;
                status.put("status", "DOWN");
                status.put("statusCode", 0);
                status.put("latencyMs", elapsed);
                status.put("message", e.getClass().getSimpleName() + ": " + e.getMessage());
            }
            results.add(status);
        }
        return ResponseEntity.ok(ApiResponse.success(results));
    }

    /** 检查单个数据源 */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkOne(String id) {
        // 为了方便，这里简化处理：仅返回第一个匹配数据源
        for (Map<String, String> ds : DATA_SOURCES) {
            if (ds.get("id").equals(id)) {
                Map<String, Object> status = new LinkedHashMap<>();
                status.put("id", ds.get("id"));
                status.put("name", ds.get("name"));
                long start = System.currentTimeMillis();
                try {
                    HttpRequest request = HttpRequest.newBuilder(URI.create(ds.get("url")))
                        .timeout(Duration.ofSeconds(5))
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                        .GET()
                        .build();
                    HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                    long elapsed = System.currentTimeMillis() - start;
                    status.put("status", response.statusCode() == 200 ? "UP" : "DEGRADED");
                    status.put("statusCode", response.statusCode());
                    status.put("latencyMs", elapsed);
                    status.put("message", response.statusCode() == 200 ? "正常" : "HTTP " + response.statusCode());
                } catch (Exception e) {
                    long elapsed = System.currentTimeMillis() - start;
                    status.put("status", "DOWN");
                    status.put("statusCode", 0);
                    status.put("latencyMs", elapsed);
                    status.put("message", e.getClass().getSimpleName() + ": " + e.getMessage());
                }
                return ResponseEntity.ok(ApiResponse.success(status));
            }
        }
        return ResponseEntity.ok(ApiResponse.notFound("未知数据源: " + id));
    }
}