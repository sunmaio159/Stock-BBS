package com.stockbbs.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.SecurityService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;
import java.util.Set;

@Component
public class LocalAuthInterceptor implements HandlerInterceptor {

  /**
   * Public endpoints that do NOT require authentication.
   * All other /api/** paths are protected by default (blacklist pattern).
   */
  private static final Set<String> PUBLIC_PREFIXES = Set.of(
      "/api/auth/login",
      "/api/auth/refresh",
      "/api/public/"
  );

  private final SecurityService securityService;
  private final ObjectMapper objectMapper;

  public LocalAuthInterceptor(SecurityService securityService, ObjectMapper objectMapper) {
    this.securityService = securityService;
    this.objectMapper = objectMapper;
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    String uri = request.getRequestURI();

    // Allow public endpoints without authentication
    if (PUBLIC_PREFIXES.stream().anyMatch(uri::startsWith)) {
      return true;
    }

    // Non-API paths are allowed without authentication
    if (!uri.startsWith("/api/")) {
      return true;
    }

    // Actuator endpoints are allowed
    if (uri.startsWith("/actuator")) {
      return true;
    }

    // All remaining /api/** paths require authentication

    String token = securityService.resolveBearerToken(request);
    Map<String, Object> user = securityService.authenticate(token);
    if (user.isEmpty()) {
      writeApiResponse(response, HttpServletResponse.SC_UNAUTHORIZED,
              ApiResponse.unauthorized("请先登录"));
      return false;
    }

    String roleName = String.valueOf(user.getOrDefault("roleName", "READONLY"));
    if (!securityService.hasPermission(roleName, uri, request.getMethod())) {
      securityService.auditSecurityEvent(String.valueOf(user.getOrDefault("username", "anonymous")), "FORBIDDEN", "WARN", "访问被拒绝：" + uri, request.getRemoteAddr());
      writeApiResponse(response, HttpServletResponse.SC_FORBIDDEN,
              ApiResponse.forbidden("无权限访问该资源"));
      return false;
    }

    if (uri.startsWith("/api/admin/secrets")) {
      securityService.audit(String.valueOf(user.getOrDefault("username", "anonymous")), "READ_SECRET", "SECRET", uri, "读取敏感配置");
    }
    return true;
  }

  private void writeApiResponse(HttpServletResponse response, int status, ApiResponse<?> apiResponse) throws Exception {
    response.setStatus(status);
    response.setContentType("application/json;charset=UTF-8");
    response.getWriter().write(objectMapper.writeValueAsString(apiResponse));
  }
}
