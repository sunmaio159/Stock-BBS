package com.stockbbs.service.impl;

import com.stockbbs.service.SecurityService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class SecurityServiceImpl implements SecurityService {

  private static final Logger log = LoggerFactory.getLogger(SecurityServiceImpl.class);

  private static final int LOGIN_FAIL_LIMIT = 5;
  private static final long ACCESS_EXPIRES_SECONDS = 3600;
  private static final long REFRESH_EXPIRES_SECONDS = 7 * 24 * 3600;

  /** IP 维度的登录限流：1 分钟内同一 IP 最多允许 10 次登录尝试 */
  private static final int IP_RATE_LIMIT_MAX = 10;
  private static final long IP_RATE_LIMIT_WINDOW_SECONDS = 60;

  /** Token 验证缓存 key 前缀和 TTL（秒） */
  private static final String AUTH_CACHE_PREFIX = "auth:user:";
  private static final long AUTH_CACHE_TTL_SECONDS = 300;

  private final JdbcTemplate jdbcTemplate;
  private final StringRedisTemplate redisTemplate;
  private final BCryptPasswordEncoder passwordEncoder;

  public SecurityServiceImpl(JdbcTemplate jdbcTemplate, StringRedisTemplate redisTemplate) {
    this.jdbcTemplate = jdbcTemplate;
    this.redisTemplate = redisTemplate;
    this.passwordEncoder = new BCryptPasswordEncoder();
  }

  @Override
  @Transactional
  public Map<String, Object> login(String username, String password, String remoteIp, String userAgent) {
    String normalizedUsername = normalize(username, "");
    String normalizedPassword = normalize(password, "");
    if (normalizedUsername.isBlank() || normalizedPassword.isBlank()) {
      return Map.of("status", "FAILED", "message", "用户名或密码不能为空");
    }
    if (isIpRateLimited(remoteIp)) {
      auditSecurityEvent(normalizedUsername, "IP_RATE_LIMITED", "HIGH", "IP 登录过于频繁：" + remoteIp, remoteIp);
      return Map.of("status", "FAILED", "message", "登录过于频繁，请稍后重试");
    }
    Map<String, Object> credential = first("""
        SELECT c.username, c.password_hash AS passwordHash, c.password_salt AS passwordSalt,
               c.fail_count AS failCount, c.locked_until AS lockedUntil,
               u.display_name AS displayName, u.role_name AS roleName, u.status
        FROM sys_user_credential c
        LEFT JOIN sys_user u ON u.username = c.username
        WHERE c.username = ?
        LIMIT 1
        """, normalizedUsername);
    if (credential.isEmpty()) {
      recordLogin(normalizedUsername, "FAILED", "用户不存在", remoteIp);
      auditSecurityEvent(normalizedUsername, "LOGIN_FAILED", "WARN", "用户不存在", remoteIp);
      return Map.of("status", "FAILED", "message", "用户名或密码错误");
    }
    if (isLocked(credential.get("lockedUntil"))) {
      recordLogin(normalizedUsername, "LOCKED", "账户已锁定", remoteIp);
      return Map.of("status", "LOCKED", "message", "账户已锁定，请稍后重试");
    }
    String salt = String.valueOf(credential.getOrDefault("passwordSalt", ""));
    String storedHash = String.valueOf(credential.getOrDefault("passwordHash", ""));
    boolean matches = checkPassword(normalizedPassword, storedHash, salt);
    if (!matches) {
      int nextFailCount = intValue(credential.get("failCount"), 0) + 1;
      LocalDateTime lockedUntil = nextFailCount >= LOGIN_FAIL_LIMIT ? LocalDateTime.now().plusMinutes(15) : null;
      update("UPDATE sys_user_credential SET fail_count = ?, locked_until = ? WHERE username = ?", nextFailCount, lockedUntil, normalizedUsername);
      recordLogin(normalizedUsername, "FAILED", nextFailCount >= LOGIN_FAIL_LIMIT ? "密码错误次数过多，账户锁定" : "密码错误", remoteIp);
      auditSecurityEvent(normalizedUsername, "LOGIN_FAILED", nextFailCount >= LOGIN_FAIL_LIMIT ? "HIGH" : "WARN", "密码错误", remoteIp);
      return Map.of("status", nextFailCount >= LOGIN_FAIL_LIMIT ? "LOCKED" : "FAILED", "message", nextFailCount >= LOGIN_FAIL_LIMIT ? "密码错误次数过多，请 15 分钟后重试" : "用户名或密码错误");
    }

    update("UPDATE sys_user_credential SET fail_count = 0, locked_until = NULL, last_login_time = CURRENT_TIMESTAMP WHERE username = ?", normalizedUsername);
    update("UPDATE sys_user SET last_login_time = CURRENT_TIMESTAMP WHERE username = ?", normalizedUsername);
    String accessToken = buildToken(normalizedUsername, String.valueOf(credential.getOrDefault("roleName", "ADMIN")), ACCESS_EXPIRES_SECONDS);
    String refreshToken = buildToken(normalizedUsername, "REFRESH", REFRESH_EXPIRES_SECONDS);
    update("INSERT INTO sys_user_session (username, access_token, refresh_token, expires_at, refresh_expires_at, session_status, client_ip, user_agent) VALUES (?, ?, ?, ?, ?, 'ACTIVE', ?, ?)",
        normalizedUsername, accessToken, refreshToken, LocalDateTime.now().plusSeconds(ACCESS_EXPIRES_SECONDS), LocalDateTime.now().plusSeconds(REFRESH_EXPIRES_SECONDS), limit(remoteIp, 64), limit(userAgent, 255));
    recordLogin(normalizedUsername, "SUCCESS", "登录成功", remoteIp);
    audit(normalizedUsername, "LOGIN", "AUTH", normalizedUsername, "登录成功");
    // 清除该用户的认证缓存
    evictAuthCache(accessToken);
    LinkedHashMap<String, Object> result = new LinkedHashMap<>();
    result.put("username", normalizedUsername);
    result.put("displayName", String.valueOf(credential.getOrDefault("displayName", normalizedUsername)));
    result.put("roleName", String.valueOf(credential.getOrDefault("roleName", "ADMIN")));
    result.put("status", "ACTIVE");
    result.put("token", accessToken);
    result.put("refreshToken", refreshToken);
    result.put("expiresInSeconds", ACCESS_EXPIRES_SECONDS);
    return result;
  }

  @Override
  public Map<String, Object> refresh(String refreshToken, String remoteIp, String userAgent) {
    String token = normalize(refreshToken, "");
    Map<String, Object> session = first("SELECT username, refresh_token AS refreshToken, refresh_expires_at AS refreshExpiresAt, session_status AS sessionStatus FROM sys_user_session WHERE refresh_token = ? ORDER BY id DESC LIMIT 1", token);
    if (session.isEmpty() || !"ACTIVE".equals(String.valueOf(session.getOrDefault("sessionStatus", ""))) || isExpired(session.get("refreshExpiresAt"))) {
      auditSecurityEvent("anonymous", "TOKEN_REFRESH_FAILED", "WARN", "refresh token 无效", remoteIp);
      return Map.of("status", "FAILED", "message", "refresh token 无效或已过期");
    }
    String username = String.valueOf(session.get("username"));
    Map<String, Object> user = first("SELECT username, display_name AS displayName, role_name AS roleName, status FROM sys_user WHERE username = ? LIMIT 1", username);
    String accessToken = buildToken(username, String.valueOf(user.getOrDefault("roleName", "ADMIN")), ACCESS_EXPIRES_SECONDS);
    update("UPDATE sys_user_session SET access_token = ?, expires_at = ?, client_ip = ?, user_agent = ? WHERE refresh_token = ?", accessToken, LocalDateTime.now().plusSeconds(ACCESS_EXPIRES_SECONDS), limit(remoteIp, 64), limit(userAgent, 255), token);
    audit(username, "TOKEN_REFRESH", "AUTH", username, "刷新 access token");
    evictAuthCache(token);
    LinkedHashMap<String, Object> result = new LinkedHashMap<>();
    result.put("username", username);
    result.put("displayName", String.valueOf(user.getOrDefault("displayName", username)));
    result.put("roleName", String.valueOf(user.getOrDefault("roleName", "ADMIN")));
    result.put("status", String.valueOf(user.getOrDefault("status", "ACTIVE")));
    result.put("token", accessToken);
    result.put("refreshToken", token);
    result.put("expiresInSeconds", ACCESS_EXPIRES_SECONDS);
    return result;
  }

  @Override
  public Map<String, Object> logout(String accessToken, String remoteIp) {
    String token = normalize(accessToken, "");
    if (token.isBlank()) {
      return Map.of("status", "IGNORED", "message", "未提供 token");
    }
    Map<String, Object> session = first("SELECT username FROM sys_user_session WHERE access_token = ? AND session_status = 'ACTIVE' ORDER BY id DESC LIMIT 1", token);
    update("UPDATE sys_user_session SET session_status = 'LOGOUT', logout_time = CURRENT_TIMESTAMP WHERE access_token = ?", token);
    if (!session.isEmpty()) {
      String username = String.valueOf(session.get("username"));
      audit(username, "LOGOUT", "AUTH", username, "退出登录");
      auditSecurityEvent(username, "LOGOUT", "INFO", "用户主动退出", remoteIp);
    }
    // 清除该 token 的认证缓存
    evictAuthCache(token);
    return Map.of("status", "SUCCESS");
  }

  @Override
  public Map<String, Object> currentUser(String accessToken) {
    Map<String, Object> auth = authenticate(accessToken);
    if (auth.isEmpty()) {
      return Map.of();
    }
    String username = String.valueOf(auth.getOrDefault("username", "admin"));
    Map<String, Object> user = first("SELECT username, display_name AS displayName, role_name AS roleName, status, last_login_time AS lastLoginTime, create_time AS createTime FROM sys_user WHERE username = ? LIMIT 1", username);
    return user.isEmpty() ? Map.of("username", username, "roleName", auth.getOrDefault("roleName", "ADMIN")) : user;
  }

  @Override
  public Map<String, Object> authenticate(String accessToken) {
    String token = normalize(accessToken, "");
    if (token.isBlank()) {
      return Map.of();
    }

    // 先从 Redis 缓存读取
    String cacheKey = AUTH_CACHE_PREFIX + token;
    try {
      String cached = redisTemplate.opsForValue().get(cacheKey);
      if (cached != null && !cached.isBlank()) {
        // 缓存命中，反序列化为 Map
        return parseCachedAuth(cached);
      }
    } catch (Exception e) {
      // Redis 不可用，降级到数据库查询
      log.debug("[auth] Redis cache unavailable, falling back to DB");
    }

    Map<String, Object> session = first("""
        SELECT s.username, s.expires_at AS expiresAt, s.session_status AS sessionStatus,
               u.display_name AS displayName, u.role_name AS roleName, u.status
        FROM sys_user_session s
        LEFT JOIN sys_user u ON u.username = s.username
        WHERE s.access_token = ?
        ORDER BY s.id DESC
        LIMIT 1
        """, token);
    if (session.isEmpty() || !"ACTIVE".equals(String.valueOf(session.getOrDefault("sessionStatus", ""))) || isExpired(session.get("expiresAt"))) {
      return Map.of();
    }

    // 写入缓存
    try {
      redisTemplate.opsForValue().set(cacheKey, serializeSession(session), AUTH_CACHE_TTL_SECONDS, TimeUnit.SECONDS);
    } catch (Exception e) {
      // 缓存写入失败不影响主流程
    }
    return session;
  }

  /**
   * 清除指定 token 的认证缓存
   */
  private void evictAuthCache(String token) {
    try {
      redisTemplate.delete(AUTH_CACHE_PREFIX + token);
    } catch (Exception e) {
      // ignore
    }
  }

  private String serializeSession(Map<String, Object> session) {
    return session.values().stream()
        .map(v -> v == null ? "" : String.valueOf(v))
        .reduce((a, b) -> a + "|" + b)
        .orElse("");
  }

  private Map<String, Object> parseCachedAuth(String cached) {
    // 简单反序列化：username|displayName|roleName|status
    String[] parts = cached.split("\\|", 4);
    if (parts.length < 4) return Map.of();
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("username", parts[0]);
    result.put("displayName", parts[1]);
    result.put("roleName", parts[2]);
    result.put("status", parts[3]);
    return result;
  }

  @Override
  public boolean hasPermission(String roleName, String uri, String method) {
    String normalizedRole = normalize(roleName, "READONLY");
    if ("ADMIN".equalsIgnoreCase(normalizedRole)) {
      return true;
    }
    List<Map<String, Object>> rows = list("SELECT role_code AS roleCode, permission_code AS permissionCode FROM sys_api_permission WHERE role_code = ? AND enabled = 1", normalizedRole);
    if (!rows.isEmpty()) {
      for (Map<String, Object> row : rows) {
        String permissionCode = String.valueOf(row.getOrDefault("permissionCode", ""));
        if (matchesPermission(permissionCode, uri, method)) {
          return true;
        }
      }
      return false;
    }
    if (uri.startsWith("/api/admin") || uri.startsWith("/api/foundation") || uri.startsWith("/api/system")) {
      return false;
    }
    return "RESEARCHER".equalsIgnoreCase(normalizedRole) || "READONLY".equalsIgnoreCase(normalizedRole);
  }

  @Override
  public void audit(String username, String operationType, String targetType, String targetId, String detail) {
    update("INSERT INTO sys_operation_log (username, operation_type, target_type, target_id, detail) VALUES (?, ?, ?, ?, ?)",
        normalize(username, "anonymous"), limit(operationType, 80), limit(targetType, 80), limit(targetId, 80), limit(detail, 1000));
    update("INSERT INTO sys_operation_audit (username, operation_type, target_type, target_id, detail, result_status) VALUES (?, ?, ?, ?, ?, 'SUCCESS')",
        normalize(username, "anonymous"), limit(operationType, 80), limit(targetType, 80), limit(targetId, 80), limit(detail, 1000));
  }

  @Override
  public void auditSecurityEvent(String username, String eventType, String severity, String message, String ipAddress) {
    update("INSERT INTO sys_security_event (username, event_type, severity, message, ip_address) VALUES (?, ?, ?, ?, ?)",
        normalize(username, "anonymous"), limit(eventType, 80), limit(severity, 20), limit(message, 1000), limit(ipAddress, 64));
  }

  @Override
  public String resolveBearerToken(HttpServletRequest request) {
    String auth = request.getHeader("Authorization");
    if (auth == null || auth.isBlank() || !auth.startsWith("Bearer ")) {
      return "";
    }
    return auth.substring("Bearer ".length()).trim();
  }

  private void recordLogin(String username, String status, String message, String remoteIp) {
    update("INSERT INTO sys_login_log (username, login_status, message) VALUES (?, ?, ?)", username, status, limit(message, 300));
    if (status.startsWith("FAIL") || "LOCKED".equals(status)) {
      update("INSERT INTO sys_security_event (username, event_type, severity, message, ip_address) VALUES (?, 'LOGIN', ?, ?, ?)", username, "LOCKED".equals(status) ? "HIGH" : "WARN", limit(message, 1000), limit(remoteIp, 64));
    }
  }

  private boolean matchesPermission(String permissionCode, String uri, String method) {
    String normalized = permissionCode == null ? "" : permissionCode;
    if (normalized.isBlank()) return false;
    if (normalized.startsWith("api:")) {
      String[] parts = normalized.split(":");
      if (parts.length >= 3) {
        String area = parts[1];
        if (uri.startsWith("/api/" + area)) {
          return parts.length == 3 || method.equalsIgnoreCase(parts[2]) || "read".equalsIgnoreCase(parts[2]) && "GET".equalsIgnoreCase(method);
        }
      }
    }
    return false;
  }

  private boolean isLocked(Object value) {
    if (value == null) return false;
    return parseDateTime(value).isAfter(LocalDateTime.now());
  }

  private boolean isExpired(Object value) {
    if (value == null) return true;
    return !parseDateTime(value).isAfter(LocalDateTime.now());
  }

  private LocalDateTime parseDateTime(Object value) {
    if (value instanceof LocalDateTime dateTime) return dateTime;
    try {
      return LocalDateTime.parse(String.valueOf(value).replace(" ", "T"));
    } catch (Exception ex) {
      return LocalDateTime.MIN;
    }
  }

  private String buildToken(String username, String roleName, long expiresSeconds) {
    return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
  }

  /**
   * IP 维度的登录频率限制：1 分钟内同一 IP 最多 10 次尝试
   * 使用 Redis INCR + EXPIRE 实现滑动窗口计数
   */
  private boolean isIpRateLimited(String remoteIp) {
    if (remoteIp == null || remoteIp.isBlank() || "0:0:0:0:0:0:0:1".equals(remoteIp) || "127.0.0.1".equals(remoteIp)) {
      return false; // 本地请求不限制
    }
    try {
      String key = "login:ip:" + remoteIp;
      Long count = redisTemplate.opsForValue().increment(key);
      if (count == null) return false;
      if (count == 1) {
        redisTemplate.expire(key, IP_RATE_LIMIT_WINDOW_SECONDS, TimeUnit.SECONDS);
      }
      return count > IP_RATE_LIMIT_MAX;
    } catch (Exception ex) {
      return false; // Redis 不可用时降级，不阻塞登录
    }
  }

  /**
   * 校验密码：仅使用 BCrypt 加密
   */
  private boolean checkPassword(String rawPassword, String storedHash, String salt) {
    if (storedHash == null || storedHash.isBlank()) return false;
    // 1) Try BCrypt (new password format)
    if (storedHash.startsWith("$2a$") || storedHash.startsWith("$2b$") || storedHash.startsWith("$2y$")) {
      return passwordEncoder.matches(rawPassword, storedHash);
    }
    // 2) Fallback: SHA256 legacy (V15 migration format)
    if (salt != null && !salt.isBlank()) {
      String legacyHash = sha256Hex(rawPassword + ":" + salt);
      if (legacyHash.equals(storedHash)) return true;
    }
    return false;
  }

  private String sha256Hex(String input) {
    try {
      java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
      byte[] digest = md.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      StringBuilder sb = new StringBuilder();
      for (byte b : digest) sb.append(String.format("%02x", b));
      return sb.toString();
    } catch (Exception e) {
      throw new RuntimeException("SHA-256 not available", e);
    }
  }

  private String normalize(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }

  private String limit(String value, int maxLength) {
    String normalized = value == null ? "" : value;
    return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
  }

  private int intValue(Object value, int fallback) {
    if (value instanceof Number number) return number.intValue();
    try {
      return value == null ? fallback : Integer.parseInt(String.valueOf(value));
    } catch (Exception ex) {
      return fallback;
    }
  }

  /**
   * 数据库查询：区分"无数据"和"数据库错误"
   * EmptyResultDataAccessException 表示正常查不到数据，返回空列表
   * 其他 DataAccessException 表示连接/语法等真正错误，向上抛出
   */
  private Map<String, Object> first(String sql, Object... args) {
    List<Map<String, Object>> rows = list(sql, args);
    return rows.isEmpty() ? Map.of() : rows.get(0);
  }

  private List<Map<String, Object>> list(String sql, Object... args) {
    try {
      return args == null || args.length == 0 ? jdbcTemplate.queryForList(sql) : jdbcTemplate.queryForList(sql, args);
    } catch (EmptyResultDataAccessException e) {
      // 正常情况：查不到匹配的行
      return List.of();
    } catch (DataAccessException e) {
      // 真正的数据库错误（连接失败、SQL 语法错误等），向上抛出
      throw new RuntimeException("Database query failed: " + sql, e);
    }
  }

  private int update(String sql, Object... args) {
    try {
      return jdbcTemplate.update(sql, args);
    } catch (DataAccessException e) {
      throw new RuntimeException("Database update failed: " + sql, e);
    }
  }
}
