package com.sos.backend.admin.controller;

import com.sos.backend.admin.dto.AdminUserResponse;
import com.sos.backend.admin.service.AdminUserReadService;
import com.sos.backend.common.PageResponse;
import com.sos.backend.user.entity.UserStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@Validated
@RestController
@RequestMapping("/api/v1/admin/users")
@SecurityRequirement(name = "bearerAuth")
public class AdminUserController {
    private final AdminUserReadService users;

    public AdminUserController(AdminUserReadService users) { this.users = users; }

    @GetMapping
    public PageResponse<AdminUserResponse> list(
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) @Size(max = 120) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size,
            @RequestParam(defaultValue = "createdAt,desc")
            @Pattern(regexp = "^[A-Za-z]+,(asc|desc)$") String sort) {
        return users.list(status, q, page, size, sort);
    }

    @GetMapping("/{userId}")
    public AdminUserResponse get(@PathVariable UUID userId) { return users.get(userId); }
}
