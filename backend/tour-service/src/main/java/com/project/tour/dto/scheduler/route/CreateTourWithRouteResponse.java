
package com.project.tour.dto.scheduler.route;

import com.project.tour.dto.scheduler.tour.TourResponse;

public record CreateTourWithRouteResponse(
                TourResponse tour,
                TourRouteResponse route) {
}
