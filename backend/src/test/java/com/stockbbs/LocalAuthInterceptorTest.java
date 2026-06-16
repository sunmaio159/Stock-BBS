package com.stockbbs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockbbs.config.LocalAuthInterceptor;
import com.stockbbs.controller.EnhancementController;
import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.EnhancementService;
import com.stockbbs.service.SecurityService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LocalAuthInterceptorTest {

  @Mock private HttpServletRequest request;
  @Mock private HttpServletResponse response;
  @Mock private EnhancementService enhancementService;
  @Mock private SecurityService securityService;

  @Test
  void protectedApiWithoutToken_shouldReject() throws Exception {
    StringWriter body = new StringWriter();
    when(request.getRequestURI()).thenReturn("/api/admin/roles");
    when(securityService.resolveBearerToken(request)).thenReturn("");
    when(securityService.authenticate("")).thenReturn(Map.of());
    when(response.getWriter()).thenReturn(new PrintWriter(body));

    boolean allowed = new LocalAuthInterceptor(securityService, new ObjectMapper()).preHandle(request, response, new Object());

    assertFalse(allowed);
    verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    assertTrue(body.toString().contains("login required"));
  }

  @Test
  void protectedApiWithAdminToken_shouldPass() throws Exception {
    when(request.getRequestURI()).thenReturn("/api/admin/roles");
    when(request.getMethod()).thenReturn("GET");
    when(securityService.resolveBearerToken(request)).thenReturn("token");
    when(securityService.authenticate("token")).thenReturn(Map.of("username", "admin", "roleName", "ADMIN"));
    when(securityService.hasPermission("ADMIN", "/api/admin/roles", "GET")).thenReturn(true);

    boolean allowed = new LocalAuthInterceptor(securityService, new ObjectMapper()).preHandle(request, response, new Object());

    assertTrue(allowed);
  }

  @Test
  void backtestCompareController_shouldDelegate() {
    when(enhancementService.compareBacktests(List.of("A", "B"))).thenReturn(List.of(Map.of("taskCode", "A")));
    EnhancementController controller = new EnhancementController(enhancementService);

    List<Map<String, Object>> result = controller.compareBacktests(Map.of("taskCodes", List.of("A", "B"))).getBody().getData();

    assertEquals("A", result.get(0).get("taskCode"));
  }
}
