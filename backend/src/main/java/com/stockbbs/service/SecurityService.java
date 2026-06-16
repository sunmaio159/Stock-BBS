package com.stockbbs.service;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

public interface SecurityService {

  Map<String, Object> login(String username, String password, String remoteIp, String userAgent);

  Map<String, Object> refresh(String refreshToken, String remoteIp, String userAgent);

  Map<String, Object> logout(String accessToken, String remoteIp);

  Map<String, Object> currentUser(String accessToken);

  Map<String, Object> authenticate(String accessToken);

  boolean hasPermission(String roleName, String uri, String method);

  void audit(String username, String operationType, String targetType, String targetId, String detail);

  void auditSecurityEvent(String username, String eventType, String severity, String message, String ipAddress);

  String resolveBearerToken(HttpServletRequest request);
}
