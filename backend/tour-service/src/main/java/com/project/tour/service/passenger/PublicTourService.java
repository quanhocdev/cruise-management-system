package com.project.tour.service.passenger;

import com.project.tour.dto.guest.PublicTourDetailResponse;
import com.project.tour.dto.guest.PublicTourSummaryResponse;
import com.project.tour.exception.AppException;
import com.project.tour.mapper.guest.TourPublicMapper;
import com.project.tour.model.shore.VisitTour;
import com.project.tour.model.enums.tour.TourBookingStatus;
import com.project.tour.model.enums.tour.TourStatusTrip;
import com.project.tour.model.onboard.ActivityCruiseTour;
import com.project.tour.model.operation.PackageBenefit;
import com.project.tour.model.operation.TourPackage;
import com.project.tour.model.scheduler.Schedule;
import com.project.tour.model.scheduler.ScheduleStop;
import com.project.tour.model.scheduler.Tour;
import com.project.tour.repository.tour.*;
import com.project.tour.repository.tour.schedule.ScheduleRepository;
import com.project.tour.repository.tour.schedule.ScheduleStopRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.project.tour.model.convenience.product.ProductTour;
import com.project.tour.model.convenience.service.ServiceTour;
import com.project.tour.repository.convenience.ProductTourRepository;
import com.project.tour.repository.convenience.ServiceTourRepository;
import com.project.tour.repository.onboard.ActivityCruiseTourRepository;
import com.project.tour.repository.scheduler.TourRepository;
import com.project.tour.repository.shore.VisitTourRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PublicTourService {

        private final TourRepository tourRepository;
        private final TourPackageRepository tourPackageRepository;
        private final PackageBenefitRepository packageBenefitRepository;
        private final ScheduleRepository scheduleRepository;
        private final ScheduleStopRepository scheduleStopRepository;

        private final VisitTourRepository visitTourRepository;

        private final ActivityCruiseTourRepository activityCruiseTourAssignmentRepository;

        private final ProductTourRepository productTourRepository;
        private final ServiceTourRepository serviceTourRepository;

        public PublicTourService(
                        TourRepository tourRepository,
                        TourPackageRepository tourPackageRepository,
                        PackageBenefitRepository packageBenefitRepository,
                        ScheduleRepository scheduleRepository,
                        ScheduleStopRepository scheduleStopRepository,
                        VisitTourRepository visitTourRepository,
                        ActivityCruiseTourRepository activityCruiseTourAssignmentRepository,
                        ProductTourRepository productTourRepository,
                        ServiceTourRepository serviceTourRepository) {

                this.tourRepository = tourRepository;
                this.tourPackageRepository = tourPackageRepository;
                this.packageBenefitRepository = packageBenefitRepository;
                this.scheduleRepository = scheduleRepository;
                this.scheduleStopRepository = scheduleStopRepository;
                this.visitTourRepository = visitTourRepository;
                this.activityCruiseTourAssignmentRepository = activityCruiseTourAssignmentRepository;
                this.productTourRepository = productTourRepository;
                this.serviceTourRepository = serviceTourRepository;
        }

        private boolean checkAndUpdateBookingStatus(Tour tour) {

                // Ép lấy thời gian hiện tại theo đúng múi giờ Việt Nam (GMT+7)
                LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));

                TourBookingStatus originalStatus = tour.getStatusBooking();

                if (tour.getBookingStart() != null && tour.getBookingEnd() != null) {

                        if (originalStatus == TourBookingStatus.WAITING
                                        && !now.isBefore(tour.getBookingStart())
                                        && now.isBefore(tour.getBookingEnd())) {

                                tour.setStatusBooking(TourBookingStatus.OPEN);
                                tourRepository.saveAndFlush(tour);
                                return true;

                        } else if (originalStatus == TourBookingStatus.OPEN
                                        && !now.isBefore(tour.getBookingEnd())) {

                                tour.setStatusBooking(TourBookingStatus.CLOSED);
                                tourRepository.saveAndFlush(tour);
                                return true;
                        }
                }

                return false;
        }

        // 1. Lấy danh sách tour tóm tắt cho trang chủ
        @Transactional
        public List<PublicTourSummaryResponse> getPublicTourSummaries() {

                // Chỉ lấy 3 trạng thái công khai: READY, IN_PROGRESS, COMPLETED
                List<TourStatusTrip> allowedStatuses = List.of(
                                TourStatusTrip.READY,
                                TourStatusTrip.IN_PROGRESS,
                                TourStatusTrip.COMPLETED);

                List<Tour> tours = tourRepository
                                .findAllByStatusTripInOrderByStartDateAsc(allowedStatuses);

                return tours.stream()
                                .map(tour -> {

                                        checkAndUpdateBookingStatus(tour);

                                        BigDecimal startingPrice = tourPackageRepository
                                                        .findLowestPriceByTourId(tour.getId());

                                        return TourPublicMapper.toSummaryResponse(
                                                        tour,
                                                        startingPrice);
                                })
                                .toList();
        }

        // 2. Lấy chi tiết đầy đủ của một tour
        @Transactional
        public PublicTourDetailResponse getPublicTourDetail(UUID tourId) {

                // Chỉ cho phép xem chi tiết nếu tour nằm trong 3 trạng thái công khai
                List<TourStatusTrip> allowedStatuses = List.of(
                                TourStatusTrip.READY,
                                TourStatusTrip.IN_PROGRESS,
                                TourStatusTrip.COMPLETED);

                Tour tour = tourRepository
                                .findByIdAndStatusTripIn(tourId, allowedStatuses)
                                .orElseThrow(() -> new AppException(
                                                "Không tìm thấy Tour hoặc tour chưa được mở công khai",
                                                HttpStatus.NOT_FOUND));

                checkAndUpdateBookingStatus(tour);

                // Lấy danh sách lịch trình
                List<Schedule> schedules = scheduleRepository
                                .findAllByTour_IdOrderByDayNumberAsc(tourId);

                // Map Schedule ID sang danh sách ScheduleStop
                Map<UUID, List<ScheduleStop>> scheduleIdToStopsMap = schedules.stream()
                                .collect(Collectors.toMap(
                                                Schedule::getId,
                                                s -> scheduleStopRepository
                                                                .findAllBySchedule_IdOrderByStopOrderAsc(s.getId())));

                // Map ScheduleStop ID sang VisitTour
                Map<UUID, VisitTour> stopIdToVisitMap = visitTourRepository
                                .findAllByTourIdOrderByStartTimeAsc(tourId)
                                .stream()
                                .collect(Collectors.toMap(
                                                VisitTour::getScheduleStopId,
                                                v -> v,
                                                (v1, v2) -> v1));

                // Lấy danh sách gói tour & benefits
                List<TourPackage> packages = tourPackageRepository.findAllByTourId(tourId);

                Map<UUID, List<PackageBenefit>> packageIdToBenefitsMap = packages.stream()
                                .collect(Collectors.toMap(
                                                TourPackage::getId,
                                                pkg -> packageBenefitRepository
                                                                .findAllByTourPackageId(pkg.getId())));

                // Lấy các Activity Cruise trên tàu
                List<ActivityCruiseTour> onboardActivities = activityCruiseTourAssignmentRepository
                                .findAllByTourId(tourId);

                // Lấy các assignment khác trên tàu
                List<ProductTour> products = productTourRepository
                                .findAllByTourIdOrderByCreatedAtAsc(tourId);

                List<ServiceTour> services = serviceTourRepository
                                .findAllByTourIdOrderByCreatedAtAsc(tourId);

                // Ủy quyền toàn bộ việc lắp ráp dữ liệu sang Mapper
                return TourPublicMapper.toDetailResponse(
                                tour,
                                schedules,
                                scheduleIdToStopsMap,
                                stopIdToVisitMap,
                                packages,
                                packageIdToBenefitsMap,
                                onboardActivities,
                                products,
                                services);
        }
}
