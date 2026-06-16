package com.stockbbs;

import com.stockbbs.controller.PostController;
import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.PostService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostControllerTest {

  @Mock private PostService postService;
  private PostController controller;

  @BeforeEach
  void setUp() {
    controller = new PostController(postService);
  }

@Test
  void overview_shouldReturnOverview() {
    String code = "600519";
    Map<String, Object> mockOverview = Map.of("stockCode", code, "total", 10L);
    when(postService.getOverview(code)).thenReturn(mockOverview);

    ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.overview(code);

    assertEquals(200, response.getStatusCodeValue());
    assertEquals(code, response.getBody().getData().get("stockCode"));
  }

@Test
void list_defaultParams_shouldUseDefaults() {
    Map<String, Object> mockPage = Map.of("totalElements", 0L, "content", List.of());
    when(postService.getPosts(isNull(), isNull(), isNull(), anyInt(), anyInt())).thenReturn(mockPage);

    ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.list(null, null, null, null, null);

    assertEquals(200, response.getStatusCodeValue());
    verify(postService).getPosts(isNull(), isNull(), isNull(), eq(0), eq(10));
}

  @Test
  void list_customParams_shouldPass() {
    String code = "000858";
    String keyword = "利好";
    Map<String, Object> mockPage = Map.of("totalElements", 0L, "content", List.of());
    when(postService.getPosts(eq(code), eq(keyword), eq("LATEST_REPLY"), eq(1), eq(5))).thenReturn(mockPage);

    ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.list(code, keyword, "LATEST_REPLY", 1, 5);

    assertEquals(200, response.getStatusCodeValue());
    verify(postService).getPosts(eq(code), eq(keyword), eq("LATEST_REPLY"), eq(1), eq(5));
  }

  @Test
  void crawl_shouldReturnResult() throws Exception {
    List<String> codes = List.of("600519", "000858");
    Map<String, Object> mockResult = Map.of("requested", 2, "fetched", 10, "added", 5);
    when(postService.refreshPosts(codes)).thenReturn(mockResult);

    ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.crawl(Map.of("codes", codes));

    assertEquals(200, response.getStatusCodeValue());
    assertEquals(2, response.getBody().getData().get("requested"));
  }

  @Test
  void crawl_serviceThrows_shouldReturnError() throws Exception {
    when(postService.refreshPosts(anyList())).thenThrow(new RuntimeException("service error"));

    ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.crawl(Map.of("codes", List.of("600519")));

    assertEquals(500, response.getStatusCodeValue());
  }

  @Test
  void crawl_missingCodesKey_shouldDefaultToEmpty() throws Exception {
    Map<String, Object> mockResult = Map.of("requested", 0, "fetched", 0, "added", 0);
    when(postService.refreshPosts(List.of())).thenReturn(mockResult);

    ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.crawl(Map.of());

    assertEquals(200, response.getStatusCodeValue());
  }
  }
}
