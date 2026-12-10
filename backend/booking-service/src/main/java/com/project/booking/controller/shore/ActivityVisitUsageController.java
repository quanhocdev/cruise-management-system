package com.project.booking.controller.shore;

import com.project.booking.dto.shore.ActivityVisitUsageManagementResponse;
import com.project.booking.dto.shore.ActivityVisitUsageRequest;
import com.project.booking.dto.shore.ActivityVisitUsageResponse;
import com.project.booking.service.shore.ActivityVisitUsageService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@RestController
@RequestMapping("/api/shore/activity-visit-usages")
public class ActivityVisitUsageController {

    private final ActivityVisitUsageService activityVisitUsageService;

    public ActivityVisitUsageController(
            ActivityVisitUsageService activityVisitUsageService) {

        this.activityVisitUsageService = activityVisitUsageService;
    }

    @PostMapping
    @PreAuthorize("hasRole('SHORE')")
    public ResponseEntity<ActivityVisitUsageResponse> create(
            @Valid @RequestBody ActivityVisitUsageRequest request,
            Principal principal) {

        UUID actorId = extractUserId(principal);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(activityVisitUsageService.create(request, actorId));
    }

    @GetMapping
    @PreAuthorize("hasRole('SHORE')")
    public ResponseEntity<List<ActivityVisitUsageManagementResponse>> getManagementUsages() {

        return ResponseEntity.ok(
                activityVisitUsageService.getManagementUsages());
    }

    private UUID extractUserId(Principal principal) {

        if (principal instanceof JwtAuthenticationToken jwtAuth) {

            Object userIdClaim = jwtAuth.getTokenAttributes().get("userId");

            if (userIdClaim != null) {
                try {
                    return UUID.fromString(userIdClaim.toString());
                } catch (IllegalArgumentException e) {
                    throw new IllegalStateException(
                            "userId trong token không đúng định dạng UUID.");
                }
            }
        }

        if (principal != null) {
            try {
                return UUID.fromString(principal.getName());
            } catch (Exception e) {
                throw new IllegalStateException(
                        "Không thể xác định userId dạng UUID từ token xác thực.");
            }
        }

        throw new IllegalStateException(
                "Không tìm thấy thông tin tài khoản đăng nhập.");
    }
}