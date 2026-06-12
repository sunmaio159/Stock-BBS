package com.stockbbs;

import com.stockbbs.crawler.CommentCrawler;
import com.stockbbs.crawler.CookieManager;
import com.stockbbs.model.Comment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentCrawlerTest {

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private CookieManager cookieManager;

    @Test
    void fetchComments_currentReField_shouldReturnParsedComments() {
        String response = """
                {"re":[{
                  "reply_id":9907447505,
                  "source_post_id":1725882131,
                  "user_id":"7817315913442120",
                  "reply_time":"2026-06-12 19:17:43",
                  "reply_publish_time":"2026-06-12 19:17:43",
                  "reply_text":"新闻你写的？什么时候播",
                  "reply_like_count":3,
                  "reply_is_author":false,
                  "reply_user":{"user_nickname":"测试用户"}
                }],"reply_total_count":1,"rc":1,"me":"操作成功"}
                """;
        when(cookieManager.getCookie()).thenReturn("qgqp_b_id=test; st_si=test");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok(response));

        CommentCrawler crawler = new CommentCrawler(restTemplate, cookieManager);
        List<Comment> comments = crawler.fetchComments("301526", "1725882131");

        assertEquals(1, comments.size());
        Comment comment = comments.get(0);
        assertEquals("9907447505", comment.getReplyId());
        assertEquals("301526", comment.getStockCode());
        assertEquals("1725882131", comment.getPostFid());
        assertEquals("7817315913442120", comment.getUserId());
        assertEquals("测试用户", comment.getAuthor());
        assertEquals("新闻你写的？什么时候播", comment.getContent());
        assertEquals("2026-06-12 19:17:43", comment.getReplyTime());
        assertEquals(3, comment.getLikeCount());

        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), entityCaptor.capture(), eq(String.class));
        assertTrue(entityCaptor.getValue().getHeaders().containsKey(HttpHeaders.COOKIE));
    }
}
