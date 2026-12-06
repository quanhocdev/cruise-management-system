package com.project.booking.controller.convenience;

import com.project.booking.dto.convenience.service.ServiceUsageManagementResponse;
import com.project.booking.dto.convenience.service.ServiceUsageRequest;
import com.project.booking.dto.convenience.service.ServiceUsageResponse;
import com.project.booking.service.convenience.service.ServiceUsageService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/convenience/service-usages")
public class ServiceUsageController {

    private final ServiceUsageService serviceUsageService;

    public ServiceUsageController(ServiceUsageService serviceUsageService) {
        this.serviceUsageService = serviceUsageService;
    }

    /**
     * Convenience quẹt NFC:
     * - Check-in nếu passenger chưa sử dụng service.
     * - Check-out nếu passenger đang sử dụng service.
     */
    @PostMapping
    @PreAuthorize("hasRole('CONVENIENCE')")
    public ResponseEntity<ServiceUsageResponse> scan(
            @Valid @RequestBody ServiceUsageRequest request,
            Principal principal) {

        UUID actorId = extractUserId(principal);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(serviceUsageService.scan(request, actorId));
    }

    @GetMapping
    @PreAuthorize("hasRole('CONVENIENCE')")
    public ResponseEntity<List<ServiceUsageManagementResponse>> getManagementUsages() {
        return ResponseEntity.ok(
                serviceUsageService.getManagementUsages());
    }

    @GetMapping("/booking-passenger/{bookingPassengerId}")
    @PreAuthorize("hasRole('CONVENIENCE')")
    public ResponseEntity<List<ServiceUsageResponse>> getByBookingPassenger(
            @PathVariable Long bookingPassengerId) {

        return ResponseEntity.ok(
                serviceUsageService.getByBookingPassengerId(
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