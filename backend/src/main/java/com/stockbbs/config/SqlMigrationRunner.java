package com.stockbbs.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.List;

@Component
public class SqlMigrationRunner implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(SqlMigrationRunner.class);

  private final JdbcTemplate jdbcTemplate;
  private final ResourceLoader resourceLoader;
  private final boolean enabled;
  private final String migrationLocation;

  public SqlMigrationRunner(JdbcTemplate jdbcTemplate, ResourceLoader resourceLoader,
      @Value("${platform.sql-migration.enabled:true}") boolean enabled,
      @Value("${platform.sql-migration.location:classpath:db/migration}") String migrationLocation) {
    this.jdbcTemplate = jdbcTemplate;
    this.resourceLoader = resourceLoader;
    this.enabled = enabled;
    this.migrationLocation = migrationLocation;
  }

  @Override
  public void run(ApplicationArguments args) throws Exception {
    if (!enabled) {
      log.info("[sql-migration] disabled");
      return;
    }

    // 自动扫描 db/migration 目录下所有 V*.sql 文件，按版本号排序
    Resource[] resources;
    try {
      PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver(resourceLoader);
      resources = resolver.getResources(migrationLocation + "/V*.sql");
    } catch (IOException e) {
      log.warn("[sql-migration] 无法扫描迁移目录: {}", e.getMessage());
      return;
    }

    if (resources.length == 0) {
      log.info("[sql-migration] 未发现迁移脚本");
      return;
    }

    // 按版本号排序：V1, V2, ..., V10, V11, ...
    Arrays.sort(resources, Comparator.comparingInt(r -> extractVersion(r.getFilename())));

    log.info("[sql-migration] 发现 {} 个迁移脚本", resources.length);

    for (Resource resource : resources) {
      String filename = resource.getFilename();
      String classpathLocation = migrationLocation + "/" + filename;
      executeScript(classpathLocation);
    }
  }

  /**
   * 从文件名提取版本号，如 V10__xxx.sql -> 10
   */
  private int extractVersion(String filename) {
    try {
      String versionPart = filename.substring(1, filename.indexOf("__"));
      return Integer.parseInt(versionPart);
    } catch (Exception e) {
      return 0;
    }
  }

  private void executeScript(String classpathLocation) throws Exception {
    String resourceName = classpathLocation.replace("classpath:", "");
    InputStream is = resourceLoader.getResource(classpathLocation).getInputStream();
    String sql = readStream(is);
    is.close();

    String scriptName = resourceName;
    String checksum = sha256(sql);

    ensureMigrationLogTable();
    ensurePostSourceColumn();

    // If the script already succeeded in a prior run, skip
    Integer completed = jdbcTemplate.queryForObject(
        "SELECT COUNT(1) FROM schema_migration_log WHERE script_name = ? AND success = 1",
        Integer.class,
        scriptName);
    if (completed != null && completed > 0) {
      log.info("[sql-migration] skip already executed script={}", scriptName);
      return;
    }

    List<String> statements = splitStatements(sql);
    // Clear prior failure so that ON DUPLICATE KEY UPDATE can insert a fresh record
    jdbcTemplate.update("DELETE FROM schema_migration_log WHERE script_name = ? AND success = 0", scriptName);
    try {
      for (String statement : statements) {
        String trimmed = statement.trim();
        if (!trimmed.isBlank()) {
          try {
            jdbcTemplate.execute(trimmed);
          } catch (Exception inner) {
            if (containsMessage(inner, "Duplicate column name")
                || containsMessage(inner, "Duplicate key name")) {
              log.warn("[sql-migration] object already exists in script={}, statement ignored: {}",
                  scriptName, trimmed.substring(0, Math.min(80, trimmed.length())));
            } else {
              throw inner;
            }
          }
        }
      }
      jdbcTemplate.update(
          "INSERT INTO schema_migration_log (script_name, checksum, success, message) VALUES (?, ?, 1, ?) "
          + "ON DUPLICATE KEY UPDATE checksum=VALUES(checksum), success=VALUES(success), message=VALUES(message), executed_at=CURRENT_TIMESTAMP",
          scriptName,
          checksum,
          "executed " + statements.size() + " statements");
      log.info("[sql-migration] executed script={} statements={}", scriptName, statements.size());
    } catch (Exception ex) {
      String msg = ex.getMessage();
      if (msg != null && msg.length() > 500) msg = msg.substring(0, 500);
      jdbcTemplate.update(
          "INSERT INTO schema_migration_log (script_name, checksum, success, message) VALUES (?, ?, 0, ?) "
          + "ON DUPLICATE KEY UPDATE checksum=VALUES(checksum), success=VALUES(success), message=VALUES(message), executed_at=CURRENT_TIMESTAMP",
          scriptName,
          checksum,
          msg);
      throw ex;
    }
  }

  private String readStream(InputStream is) throws IOException {
    byte[] buffer = new byte[8192];
    StringBuilder sb = new StringBuilder();
    int n;
    while ((n = is.read(buffer)) != -1) {
      sb.append(new String(buffer, 0, n, StandardCharsets.UTF_8));
    }
    return sb.toString();
  }

  private void ensureMigrationLogTable() {
    jdbcTemplate.execute("""
        CREATE TABLE IF NOT EXISTS `schema_migration_log` (
          `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
          `script_name` varchar(120) NOT NULL COMMENT '脚本名称',
          `checksum` varchar(64) NOT NULL COMMENT '脚本 SHA-256 校验值',
          `executed_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '执行时间',
          `success` tinyint DEFAULT 1 COMMENT '是否成功：1成功 0失败',
          `message` varchar(500) DEFAULT NULL COMMENT '执行信息',
          PRIMARY KEY (`id`),
          UNIQUE KEY `uk_script_name` (`script_name`)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据库增量脚本执行记录表'
        """);
  }

  private void ensurePostSourceColumn() {
    Integer count = jdbcTemplate.queryForObject("""
        SELECT COUNT(1)
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'guba_post'
          AND COLUMN_NAME = 'post_source'
        """, Integer.class);
    if (count != null && count > 0) {
      return;
    }

    jdbcTemplate.execute("""
        ALTER TABLE `guba_post`
        ADD COLUMN `post_source` varchar(50) DEFAULT 'LATEST_POST' COMMENT '帖子来源维度：LATEST_POST/LATEST_REPLY' AFTER `is_top`
        """);
    log.info("[sql-migration] added missing column guba_post.post_source");
  }

  private String sha256(String value) throws Exception {
    MessageDigest digest = MessageDigest.getInstance("SHA-256");
    return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
  }

  private List<String> splitStatements(String sql) {
    List<String> statements = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean inSingleQuote = false;
    boolean inDoubleQuote = false;

    for (int i = 0; i < sql.length(); i++) {
      char ch = sql.charAt(i);
      if (ch == '\'' && !inDoubleQuote) {
        inSingleQuote = !inSingleQuote;
      } else if (ch == '"' && !inSingleQuote) {
        inDoubleQuote = !inDoubleQuote;
      }

      if (ch == ';' && !inSingleQuote && !inDoubleQuote) {
        addStatement(statements, current.toString());
        current.setLength(0);
      } else {
        current.append(ch);
      }
    }
    addStatement(statements, current.toString());
    return statements;
  }

  private void addStatement(List<String> statements, String statement) {
    String cleaned = statement.lines()
        .map(String::strip)
        .filter(line -> !line.isBlank())
        .filter(line -> !line.startsWith("--"))
        .reduce((left, right) -> left + "\n" + right)
        .orElse("");
    if (!cleaned.isBlank()) {
      statements.add(cleaned);
    }
  }

  private boolean containsMessage(Throwable t, String needle) {
    for (Throwable curr = t; curr != null; curr = curr.getCause()) {
      if (curr.getMessage() != null && curr.getMessage().contains(needle)) {
        return true;
      }
    }
    return false;
  }
}
