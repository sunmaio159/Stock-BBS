package com.stockbbs;

import com.stockbbs.controller.AuthController;
import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.dto.LoginRequest;
import com.stockbbs.service.SecurityService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

  @Mock private SecurityService securityService;
  @Mock private HttpServletRequest request;
  private AuthController controller;

  @BeforeEach
  void setUp() {
    controller = new AuthController(securityService);
  }

  @Test
  void login_shouldReturnOkWhenSuccess() {
    when(request.getRemoteAddr()).thenReturn("127.0.0.1");
    when(request.getHeader("User-Agent")).thenReturn("JUnit");
    when(securityService.login("admin", "admin123", "127.0.0.1", "JUnit")).thenReturn(Map.of("username", "admin", "token", "abc"));

    LoginRequest loginReq = new LoginRequest();
    loginReq.setUsername("admin");
    loginReq.setPassword("admin123");
    ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.login(loginReq, request);

    assertEquals(200, response.getStatusCodeValue());
    ApiResponse<Map<String, Object>> body = response.getBody();
    assertNotNull(body);
    assertEquals(200, body.getCode());
    assertEquals("admin", body.getData().get("username"));
  }

  @Test
  void me_shouldReturnUnauthorizedWhenEmpty() {
    when(securityService.resolveBearerToken(request)).thenReturn("");
    when(securityService.currentUser("")).thenReturn(Map.of());

    ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.me(request);

    assertEquals(401, response.getStatusCodeValue());
  }
}
