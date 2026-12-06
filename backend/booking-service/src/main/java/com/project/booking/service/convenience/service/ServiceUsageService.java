package com.project.booking.service.convenience.service;

import java.util.List;
import java.util.UUID;

import com.project.booking.dto.convenience.service.ServiceUsageManagementResponse;
import com.project.booking.dto.convenience.service.ServiceUsageRequest;
import com.project.booking.dto.convenience.service.ServiceUsageResponse;

public interface ServiceUsageService {

        /** Quẹt NFC: đang dùng → checkout, chưa dùng → check-in. */
        ServiceUsageResponse scan(ServiceUsageRequest request, UUID actorId);

        List<ServiceUsageResponse> getByBookingPassengerId(
                        Long bookingPassengerId);

        List<ServiceUsageResponse> getByUserId(UUID userId);

        List<ServiceUsageManagementResponse> getManagementUsages();
}