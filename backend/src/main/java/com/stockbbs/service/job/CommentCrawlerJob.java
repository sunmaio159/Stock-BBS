package com.stockbbs.service.job;

import com.stockbbs.crawler.CookieManager;
import com.stockbbs.service.CommentService;
import com.stockbbs.service.PostService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 定时爬取帖子的评论数据。
 *
 * 策略: 每 30 分钟跑一次，优先爬被标记为 monitor 的股票。
 * 需要 CookieManager 持续提供有效 cookie。
 */
@Component
public class CommentCrawlerJob {

    private static final Logger log = LoggerFactory.getLogger(CommentCrawlerJob.class);

    private final CommentService commentService;
    private final PostService postService;
    private final CookieManager cookieManager;

    public CommentCrawlerJob(CommentService commentService,
                             PostService postService,
                             CookieManager cookieManager) {
        this.commentService = commentService;
        this.postService = postService;
        this.cookieManager = cookieManager;
    }

    /**
     * 每 30 分钟执行：爬取 monitor 股票的帖子评论。
     * cron: 每小时的 0 分和 30 分执行
     */
    @Scheduled(cron = "${crawl.comment-cron:0 0,30 * * * ?}")
    public void crawlComments() {
        if (!cookieManager.isCookieValid()) {
            log.warn("[comment-job] cookie invalid, skip this run");
            return;
        }

        try {
            List<String> codes = postService.getMonitorCodes();
            if (codes.isEmpty()) {
                log.info("[comment-job] no monitor codes configured, skip");
                return;
            }

            log.info("[comment-job] start crawling {} stock codes", codes.size());
            for (String code : codes) {
                try {
                    Map<String, Object> result = commentService.crawlStockComments(code);
                    log.info("[comment-job] stock={} result={}", code, result);
                } catch (Exception e) {
                    log.error("[comment-job] failed for stock={}", code, e);
                }
            }
            log.info("[comment-job] run completed");
        } catch (Exception e) {
            log.error("[comment-job] run failed", e);
        }
    }
}
