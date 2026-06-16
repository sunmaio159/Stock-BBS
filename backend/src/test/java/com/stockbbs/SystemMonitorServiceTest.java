package com.stockbbs;

import com.stockbbs.controller.SystemController;
import com.stockbbs.service.SystemMonitorService;
import com.stockbbs.service.impl.SystemMonitorServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SystemMonitorServiceTest {

  @Mock private JdbcTemplate jdbcTemplate;
  @Mock private StringRedisTemplate redisTemplate;
  @Mock private RedisConnectionFactory redisConnectionFactory;
  @Mock private RedisConnection redisConnection;
  @Mock private SystemMonitorService systemMonitorService;

  @Test
  void health_allChecksUp_shouldReturnUp() {
    when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
    when(redisTemplate.getConnectionFactory()).thenReturn(redisConnectionFactory);
    when(redisConnectionFactory.getConnection()).thenReturn(redisConnection);
    when(redisConnection.ping()).thenReturn("PONG");
    SystemMonitorServiceImpl service = new SystemMonitorServiceImpl(jdbcTemplate, redisTemplate);

    Map<String, Object> result = service.health();

    assertEquals("UP", result.get("status"));
    Map<String, Object> checks = castMap(result.get("checks"));
    assertEquals("UP", castMap(checks.get("database")).get("status"));
    assertEquals("UP", castMap(checks.get("redis")).get("status"));
  }

  @Test
  void health_redisDown_shouldReturnDegraded() {
    when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
    when(redisTemplate.getConnectionFactory()).thenReturn(redisConnectionFactory);
    when(redisConnectionFactory.getConnection()).thenThrow(new IllegalStateException("redis unavailable"));
    SystemMonitorServiceImpl service = new SystemMonitorServiceImpl(jdbcTemplate, redisTemplate);

    Map<String, Object> result = service.health();

    assertEquals("DEGRADED", result.get("status"));
    Map<String, Object> redis = castMap(castMap(result.get("checks")).get("redis"));
    assertEquals("DOWN", redis.get("status"));
    assertTrue(String.valueOf(redis.get("message")).contains("redis unavailable"));
  }

  @Test
  void metrics_shouldIncludeJvmAndOperationalSummaries() {
    when(jdbcTemplate.queryForObject(startsWith("SELECT COUNT(*) FROM"), eq(Long.class))).thenReturn(3L);
    when(jdbcTemplate.queryForObject(startsWith("SELECT MAX("), eq(Object.class))).thenReturn("2026-06-13 10:00:00");
    SystemMonitorServiceImpl service = new SystemMonitorServiceImpl(jdbcTemplate, redisTemplate);

    Map<String, Object> result = service.metrics();

    assertTrue(result.containsKey("memory"));
    assertTrue(result.containsKey("threads"));
    Map<String, Object> data = castMap(result.get("data"));
    assertEquals(3L, data.get("stocks"));
    assertEquals(3L, data.get("opportunities"));
    assertEquals(3L, data.get("taskRuns"));
    assertEquals(3L, data.get("qualityChecks"));
    assertEquals(3L, data.get("screenResults"));
    assertEquals(3L, data.get("alertNotifications"));
    Map<String, Object> tasks = castMap(result.get("tasks"));
    assertEquals(3L, tasks.get("failedRuns"));
    assertEquals("2026-06-13 10:00:00", tasks.get("latestRunTime"));
    Map<String, Object> quality = castMap(result.get("quality"));
    assertEquals(3L, quality.get("warnChecks"));
    Map<String, Object> notifications = castMap(result.get("notifications"));
    assertEquals(3L, notifications.get("pendingNotifications"));
  }

  @Test
  void metrics_whenOptionalTablesUnavailable_shouldReturnZeroSummaries() {
    when(jdbcTemplate.queryForObject(anyString(), eq(Long.class))).thenThrow(new IllegalStateException("missing table"));
    when(jdbcTemplate.queryForObject(startsWith("SELECT MAX("), eq(Object.class))).thenThrow(new IllegalStateException("missing table"));
    SystemMonitorServiceImpl service = new SystemMonitorServiceImpl(jdbcTemplate, redisTemplate);

    Map<String, Object> result = service.metrics();

    Map<String, Object> data = castMap(result.get("data"));
    assertEquals(0L, data.get("taskRuns"));
    assertEquals(0L, data.get("qualityChecks"));
    Map<String, Object> tasks = castMap(result.get("tasks"));
    assertEquals(0L, tasks.get("failedRuns"));
    assertNull(tasks.get("latestRunTime"));
    Map<String, Object> notifications = castMap(result.get("notifications"));
    assertEquals(0L, notifications.get("failedNotifications"));
  }

  @Test
  void recentErrors_shouldClampInvalidLimit() {
    List<Map<String, Object>> rows = List.of(Map.of("status", "FAILED", "taskType", "MARKET"));
    when(jdbcTemplate.queryForList(anyString(), eq(20))).thenReturn(rows);
    SystemMonitorServiceImpl service = new SystemMonitorServiceImpl(jdbcTemplate, redisTemplate);

    List<Map<String, Object>> result = service.recentErrors(0);

    assertEquals(rows, result);
    verify(jdbcTemplate).queryForList(contains("collect_task_run"), eq(20));
  }

  @Test
  void controller_shouldDelegateSystemEndpoints() {
    when(systemMonitorService.health()).thenReturn(Map.of("status", "UP"));
    when(systemMonitorService.metrics()).thenReturn(Map.of("uptimeSeconds", 1));
    when(systemMonitorService.recentErrors(5)).thenReturn(List.of(Map.of("status", "FAILED")));
    SystemController controller = new SystemController(systemMonitorService);

    ResponseEntity<Map<String, Object>> health = controller.health();
    ResponseEntity<Map<String, Object>> metrics = controller.metrics();
    ResponseEntity<List<Map<String, Object>>> errors = controller.errors(5);

    assertEquals("UP", health.getBody().get("status"));
    assertEquals(1, metrics.getBody().get("uptimeSeconds"));
    assertEquals("FAILED", errors.getBody().get(0).get("status"));
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> castMap(Object value) {
    return (Map<String, Object>) value;
  }
}
