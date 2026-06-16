package com.stockbbs;

import com.stockbbs.datasource.DataSourceRouter;
import com.stockbbs.datasource.MarketDataClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataSourceRouterTest {

  @Test
  void routeQuote_shouldFallbackWhenPrimaryFails() {
    MarketDataClient primary = mock(MarketDataClient.class);
    MarketDataClient backup = mock(MarketDataClient.class);
    JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    when(primary.sourceCode()).thenReturn("sina_quote");
    when(backup.sourceCode()).thenReturn("eastmoney_quote");
    when(primary.quote("600519")).thenThrow(new IllegalStateException("primary down"));
    when(backup.quote("600519")).thenReturn(Map.of("stockCode", "600519", "price", 100.0));
    when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
        "primarySource", "sina_quote",
        "backupSource", "eastmoney_quote",
        "failThreshold", 3,
        "enabled", 1
    )));

    DataSourceRouter router = new DataSourceRouter(List.of(primary, backup), jdbcTemplate);
    Map<String, Object> result = router.routeQuote("MARKET_QUOTE", "600519");

    assertEquals("BACKUP", result.get("routeType"));
    assertEquals("eastmoney_quote", result.get("selectedSource"));
    verify(jdbcTemplate).update(contains("source_failover_event"), eq("MARKET_QUOTE"), eq("sina_quote"), eq("eastmoney_quote"), eq("600519"), contains("primary down"), eq("SUCCESS"));
  }
}
