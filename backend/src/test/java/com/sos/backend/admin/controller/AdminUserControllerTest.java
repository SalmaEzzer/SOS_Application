package com.sos.backend.admin.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.sos.backend.admin.service.AdminUserReadService;
import com.sos.backend.exception.GlobalExceptionHandler;
import java.util.UUID;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.validation.beanvalidation.MethodValidationInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AdminUserControllerTest {
    private AdminUserReadService users;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        users = mock(AdminUserReadService.class);
        ProxyFactory controllerProxy = new ProxyFactory(new AdminUserController(users));
        controllerProxy.addAdvice(new MethodValidationInterceptor());
        mvc = MockMvcBuilders.standaloneSetup(controllerProxy.getProxy())
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void rejectsMalformedUserUuidAsBadRequest() throws Exception {
        mvc.perform(get("/api/v1/admin/users/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(users);
    }

    @Test
    void rejectsInvalidPageAndSize() throws Exception {
        mvc.perform(get("/api/v1/admin/users").param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/users").param("size", "51"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(users);
    }

    @Test
    void routesValidDetailIdToService() throws Exception {
        UUID id = UUID.randomUUID();
        when(users.get(id)).thenReturn(null);
        mvc.perform(get("/api/v1/admin/users/{userId}", id)).andExpect(status().isOk());
        verify(users).get(id);
    }
}
