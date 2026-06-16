package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.dto.LoginRequest;
import com.stockbbs.service.SecurityService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final SecurityService securityService;

  public AuthController(SecurityService securityService) {
    this.securityService = securityService;
  }

  @PostMapping("/login")
  public ResponseEntity<ApiResponse<Map<String, Object>>> login(@RequestBody @Valid LoginRequest loginReq, HttpServletRequest request) {
    Map<String, Object> result = securityService.login(
        loginReq.getUsername(),
        loginReq.getPassword(),
        request.getRemoteAddr(),
        request.getHeader("User-Agent"));
    if ("FAILED".equals(result.get("status")) || "LOCKED".equals(result.get("status"))) {
        String status = String.valueOf(result.get("status"));
        return ResponseEntity.status("LOCKED".equals(status) ? 423 : 401)
                .body(ApiResponse.error(401, String.valueOf(result.getOrDefault("message", "用户名或密码错误"))));
    }
    return ResponseEntity.ok(ApiResponse.success(result));
  }

  @PostMapping("/refresh")
  public ResponseEntity<ApiResponse<Map<String, Object>>> refresh(@RequestBody Map<String, Object> body, HttpServletRequest request) {
    Map<String, Object> result = securityService.refresh(
            body == null ? null : String.valueOf(body.getOrDefault("refreshToken", "")),
            request.getRemoteAddr(),
            request.getHeader("User-Agent"));
    if ("FAILED".equals(result.get("status"))) {
        return ResponseEntity.status(401).body(ApiResponse.error(401, String.valueOf(result.getOrDefault("message", "refresh token 无效"))));
    }
    return ResponseEntity.ok(ApiResponse.success(result));
  }

  @PostMapping("/logout")
  public ResponseEntity<ApiResponse<Map<String, Object>>> logout(HttpServletRequest request) {
    return ResponseEntity.ok(ApiResponse.success(securityService.logout(securityService.resolveBearerToken(request), request.getRemoteAddr())));
  }

  @GetMapping("/me")
  public ResponseEntity<ApiResponse<Map<String, Object>>> me(HttpServletRequest request) {
    Map<String, Object> user = securityService.currentUser(securityService.resolveBearerToken(request));
    return user.isEmpty() ? ResponseEntity.status(401).body(ApiResponse.error(401, "未登录")) : ResponseEntity.ok(ApiResponse.success(user));
  }
}
