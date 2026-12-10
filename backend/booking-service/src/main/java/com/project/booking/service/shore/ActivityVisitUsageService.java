
package com.project.booking.service.shore;

import java.util.List;
import java.util.UUID;

import com.project.booking.dto.shore.ActivityVisitUsageManagementResponse;
import com.project.booking.dto.shore.ActivityVisitUsageRequest;
import com.project.booking.dto.shore.ActivityVisitUsageResponse;

public interface ActivityVisitUsageService {

        ActivityVisitUsageResponse create(
                        ActivityVisitUsageRequest request,
                        UUID actorId);

        List<ActivityVisitUsageResponse> getByBookingPassengerId(
                        Long bookingPassengerId);

        List<ActivityVisitUsageResponse> getByUserId(
                        UUID userId);

        List<ActivityVisitUsageManagementResponse> getManagementUsages();
}
