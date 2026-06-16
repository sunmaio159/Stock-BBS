package com.stockbbs.config;

import com.stockbbs.crawler.CrawlRateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.core5.util.Timeout;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

@Configuration
@EnableAsync
@EnableScheduling
@OpenAPIDefinition(
        info = @Info(
                title = "Stock-BBS API",
                version = "1.0",
                description = "Stock forum sentiment monitoring system - collection & query API"
        )
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "Token",
        description = "Session-based access token. Use /api/auth/login to obtain."
)
public class AppConfig implements WebMvcConfigurer {

    private final LocalAuthInterceptor localAuthInterceptor;

    public AppConfig(LocalAuthInterceptor localAuthInterceptor) {
        this.localAuthInterceptor = localAuthInterceptor;
    }

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    @Value("${crawl.rate-per-second:3}")
    private int ratePerSecond;

    @Value("${crawl.max-concurrent:3}")
    private int maxConcurrent;

    @Value("${http.pool.max-total:50}")
    private int httpPoolMaxTotal;
    @Value("${http.pool.max-per-route:10}")
    private int httpPoolMaxPerRoute;
    @Value("${http.pool.connection-idle-ms:30000}")
    private int connectionIdleMs;
    @Value("${http.connect-timeout-ms:10000}")
    private int connectTimeoutMs;
    @Value("${http.read-timeout-ms:20000}")
    private int readTimeoutMs;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(localAuthInterceptor);
    }

    @Bean
    public CrawlRateLimiter crawlRateLimiter() {
        log.info("[config] CrawlRateLimiter rate={}/s", ratePerSecond);
        return new CrawlRateLimiter(ratePerSecond);
    }

    @Bean(name = "crawlExecutor")
    public Executor crawlExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(maxConcurrent);
        executor.setMaxPoolSize(maxConcurrent * 2);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("crawl-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("[config] crawlExecutor core={} max={} queue=20", maxConcurrent, maxConcurrent * 2);
        return executor;
    }

    @Bean
    public RestTemplate restTemplate() {
        ConnectionConfig connConfig = ConnectionConfig.custom()
                .setConnectTimeout(Timeout.ofMilliseconds(connectTimeoutMs))
                .setSocketTimeout(Timeout.ofMilliseconds(readTimeoutMs))
                .build();

        PoolingHttpClientConnectionManager cm = new PoolingHttpClientConnectionManager();
        cm.setMaxTotal(httpPoolMaxTotal);
        cm.setDefaultMaxPerRoute(httpPoolMaxPerRoute);
        cm.setDefaultConnectionConfig(connConfig);

        var httpClient = HttpClients.custom()
                .setConnectionManager(cm)
                .evictIdleConnections(org.apache.hc.core5.util.TimeValue.ofMilliseconds(connectionIdleMs))
                .build();

        HttpComponentsClientHttpRequestFactory factory =
                new HttpComponentsClientHttpRequestFactory(httpClient);

        RestTemplate restTemplate = new RestTemplate(factory);
        log.info("[config] RestTemplate with Apache HttpClient5 pool total={} per-route={} idle={}ms",
                httpPoolMaxTotal, httpPoolMaxPerRoute, connectionIdleMs);
        return restTemplate;
    }
}
