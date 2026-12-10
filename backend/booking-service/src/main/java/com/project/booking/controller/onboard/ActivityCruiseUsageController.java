
package com.project.booking.controller.onboard;

import com.project.booking.dto.onboard.ActivityCruiseUsageManagementResponse;
import com.project.booking.dto.onboard.ActivityCruiseUsageRequest;
import com.project.booking.dto.onboard.ActivityCruiseUsageResponse;
import com.project.booking.service.onboard.ActivityCruiseUsageService;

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
@RequestMapping("/api/onboard/activity-cruise-usages")
public class ActivityCruiseUsageController {

    private final ActivityCruiseUsageService activityCruiseUsageService;

    public ActivityCruiseUsageController(
            ActivityCruiseUsageService activityCruiseUsageService) {

        this.activityCruiseUsageService = activityCruiseUsageService;
    }

    /**
     * Onboard quẹt NFC:
     * - Check-in nếu passenger chưa tham gia activity.
     * - Check-out nếu passenger đang tham gia activity.
     */
    @PostMapping
    @PreAuthorize("hasRole('ONBOARD')")
    public ResponseEntity<ActivityCruiseUsageResponse> scan(
            @Valid @RequestBody ActivityCruiseUsageRequest request,
            Principal principal) {

        UUID actorId = extractUserId(principal);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(activityCruiseUsageService.create(request, actorId));
    }

    @GetMapping
    @PreAuthorize("hasRole('ONBOARD')")
    public ResponseEntity<List<ActivityCruiseUsageManagementResponse>> getManagementUsages() {

        return ResponseEntity.ok(
                activityCruiseUsageService.getManagementUsages());
    }

    @GetMapping("/booking-passenger/{bookingPassengerId}")
    @PreAuthorize("hasRole('ONBOARD')")
    public ResponseEntity<List<ActivityCruiseUsageResponse>> getByBookingPassenger(
            @PathVariable Long bookingPassengerId) {

        return ResponseEntity.ok(
                activityCruiseUsageService.getByBookingPassengerId(
                        bookingPassengerId));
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
