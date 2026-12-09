
package com.project.booking.service.onboard;

import java.util.List;
import java.util.UUID;

import com.project.booking.dto.onboard.ActivityCruiseUsageManagementResponse;
import com.project.booking.dto.onboard.ActivityCruiseUsageRequest;
import com.project.booking.dto.onboard.ActivityCruiseUsageResponse;

public interface ActivityCruiseUsageService {

        ActivityCruiseUsageResponse create(
                        ActivityCruiseUsageRequest request,
                        UUID actorId);

        List<ActivityCruiseUsageResponse> getByBookingPassengerId(
                        Long bookingPassengerId);

        List<ActivityCruiseUsageResponse> getByUserId(UUID userId);

        List<ActivityCruiseUsageManagementResponse> getManagementUsages();
}
