
package com.project.booking.service.shore;

import com.project.booking.client.VisitTourClient;
import com.project.booking.client.VisitTourClient.VisitTourUsageInfo;
import com.project.booking.client.VisitTourManagementClient;
import com.project.booking.dto.shore.ActivityVisitUsageResponse;
import com.project.booking.dto.shore.ActivityVisitUsageManagementInfo;
import com.project.booking.dto.shore.ActivityVisitUsageManagementResponse;
import com.project.booking.dto.shore.ActivityVisitUsageRequest;
import com.project.booking.exception.AppException;
import com.project.booking.kafka.ActivityVisitCompletedEventProducer;
import com.project.booking.mapper.usage.ActivityVisitUsageManagementMapper;
import com.project.booking.mapper.usage.ActivityVisitUsageMapper;
import com.project.booking.model.ActivityVisitUsage;
import com.project.booking.model.BenefitConsumption;
import com.project.booking.model.Booking;
import com.project.booking.model.BookingPassenger;
import com.project.booking.model.PosCommand;
import com.project.booking.repository.ActivityVisitUsageRepository;
import com.project.booking.repository.BookingPassengerRepository;
import com.project.booking.repository.PosCommandRepository;
import com.project.booking.service.common.benefit.BenefitConsumptionService;
import com.project.booking.service.common.pricing.PricingCalculator;
import com.project.booking.service.common.pricing.PricingResult;
import com.project.common.event.ActivityVisitCompletedEvent;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ActivityVisitUsageServiceImpl implements ActivityVisitUsageService {

        private static final int DEFAULT_QUANTITY = 1;
        private static final String OPERATION = "ACTIVITY_VISIT_USAGE";

        private final ActivityVisitUsageRepository activityVisitUsageRepository;
        private final ActivityVisitUsageMapper activityVisitUsageMapper;
        private final VisitTourClient visitTourClient;
        private final BookingPassengerRepository bookingPassengerRepository;
        private final ActivityVisitUsageValidator validator;
        private final PricingCalculator pricingCalculator;
        private final BenefitConsumptionService benefitConsumptionService;
        private final VisitTourManagementClient visitTourManagementClient;
        private final ActivityVisitUsageManagementMapper activityVisitUsageManagementMapper;
        private final ActivityVisitCompletedEventProducer activityVisitCompletedEventProducer;
        private final PosCommandRepository posCommandRepository;

        public ActivityVisitUsageServiceImpl(
                        ActivityVisitUsageRepository activityVisitUsageRepository,
                        ActivityVisitUsageMapper activityVisitUsageMapper,
                        VisitTourClient visitTourClient,
                        BookingPassengerRepository bookingPassengerRepository,
                        ActivityVisitUsageValidator validator,
                        PricingCalculator pricingCalculator,
                        BenefitConsumptionService benefitConsumptionService,
                        VisitTourManagementClient visitTourManagementClient,
                        ActivityVisitUsageManagementMapper activityVisitUsageManagementMapper,
                        ActivityVisitCompletedEventProducer activityVisitCompletedEventProducer,
                        PosCommandRepository posCommandRepository) {

                this.activityVisitUsageRepository = activityVisitUsageRepository;
                this.activityVisitUsageMapper = activityVisitUsageMapper;
                this.visitTourClient = visitTourClient;
                this.bookingPassengerRepository = bookingPassengerRepository;
                this.validator = validator;
                this.pricingCalculator = pricingCalculator;
                this.benefitConsumptionService = benefitConsumptionService;
                this.visitTourManagementClient = visitTourManagementClient;
                this.activityVisitUsageManagementMapper = activityVisitUsageManagementMapper;
                this.activityVisitCompletedEventProducer = activityVisitCompletedEventProducer;
                this.posCommandRepository = posCommandRepository;
        }

        @Override
        @Transactional
        public ActivityVisitUsageResponse create(
                        ActivityVisitUsageRequest request,
                        UUID actorId) {

                if (actorId == null) {
                        throw new AppException(
                                        "Không xác định được nhân viên thực hiện thao tác.",
                                        HttpStatus.UNAUTHORIZED);
                }
                if (request.clientRequestId() == null) {
                        throw new AppException(
                                        "Client request ID không được để trống.",
                                        HttpStatus.BAD_REQUEST);
                }

                // 1. Tạo payload hash để phát hiện request bị thay đổi nội dung.
                String payloadHash = generatePayloadHash(request);

                // 2. Tạo command nếu clientRequestId chưa tồn tại.
                posCommandRepository.insertIfAbsent(
                                UUID.randomUUID(),
                                request.clientRequestId(),
                                actorId,
                                OPERATION,
                                payloadHash);

                // 3. Khóa command để xử lý idempotency.
                PosCommand command = posCommandRepository
                                .findByClientRequestIdForUpdate(request.clientRequestId())
                                .orElseThrow(() -> new AppException(
                                                "Không thể tìm thấy POS command.",
                                                HttpStatus.CONFLICT));

                // 4. Kiểm tra nhân viên, operation và payload.
                if (!actorId.equals(command.getActorId())
                                || !OPERATION.equals(command.getOperation())
                                || !payloadHash.equals(command.getPayloadHash())) {

                        throw new AppException(
                                        "clientRequestId đã được sử dụng cho một yêu cầu khác.",
                                        HttpStatus.CONFLICT);
                }

                // 5. Nếu đã hoàn thành thì trả lại kết quả cũ.
                if (command.getStatus() == PosCommand.CommandStatus.COMPLETED) {

                        Long usageId = command.getActivityVisitUsageId();

                        if (usageId == null) {
                                throw new AppException(
                                                "POS command đã hoàn thành nhưng không có ActivityVisitUsage ID.",
                                                HttpStatus.CONFLICT);
                        }

                        ActivityVisitUsage existingUsage = activityVisitUsageRepository
                                        .findById(usageId)
                                        .orElseThrow(() -> new AppException(
                                                        "Không tìm thấy lượt sử dụng đã được ghi nhận.",
                                                        HttpStatus.NOT_FOUND));

                        return activityVisitUsageMapper.toResponse(existingUsage);
                }

                // PROCESSING không được thực hiện lại để tránh nhân đôi giao dịch.
                if (command.getStatus() != PosCommand.CommandStatus.PROCESSING) {
                        throw new AppException(
                                        "Trạng thái POS command không hợp lệ.",
                                        HttpStatus.CONFLICT);
                }

                // 6. Khóa BookingPassenger để tránh hai lần quẹt đồng thời
                // cùng tạo CHECK-IN cho một hành khách.
                BookingPassenger bookingPassenger = bookingPassengerRepository
                                .findByNfcCardUidForUpdate(request.nfcCardUid())
                                .orElseThrow(() -> new AppException(
                                                "Không tìm thấy hành khách với NFC card UID: "
                                                                + request.nfcCardUid(),
                                                HttpStatus.NOT_FOUND));

                Booking booking = validator.validateBooking(bookingPassenger);

                // 7. Lấy thông tin VisitTour.
                VisitTourUsageInfo visitInfo = visitTourClient.getVisitTourUsageInfo(
                                request.visitTourId(),
                                booking.getTourPackageId());

                // 8. Kiểm tra booking và VisitTour.
                validator.validateVisitTour(booking, visitInfo);

                LocalDateTime now = LocalDateTime.now();

                // 9. Tìm lượt sử dụng chưa CHECK-OUT.
                List<ActivityVisitUsage> activeUsages = activityVisitUsageRepository
                                .findActiveUsagesForUpdate(
                                                bookingPassenger.getId(),
                                                request.visitTourId());

                ActivityVisitUsage savedUsage;

                if (!activeUsages.isEmpty()) {

                        // ================= CHECK-OUT =================

                        ActivityVisitUsage activeUsage = activeUsages.get(0);

                        activeUsage.setEndedAt(now);

                        savedUsage = activityVisitUsageRepository.save(activeUsage);

                        // Chỉ gửi event ở lần CHECK-OUT thực sự.
                        activityVisitCompletedEventProducer.sendAfterCommit(
                                        new ActivityVisitCompletedEvent(
                                                        booking.getId(),
                                                        bookingPassenger.getId(),
                                                        booking.getCreatedByUserId(),
                                                        request.visitTourId(),
                                                        savedUsage.getId(),
                                                        visitInfo.name(),
                                                        savedUsage.getUsedAt(),
                                                        savedUsage.getEndedAt()));

                } else {

                        // ================= CHECK-IN =================

                        // 10. Kiểm tra trạng thái, thời gian, giá và discount.
                        validator.validateCheckIn(visitInfo, now);

                        // 11. Kiểm tra sức chứa.
                        long currentPassengerCount = activityVisitUsageRepository
                                        .countByVisitTourId(request.visitTourId());

                        validator.validateCapacity(
                                        visitInfo.maxPassengers(),
                                        currentPassengerCount);

                        // 12. Benefit + lock row.
                        int benefitQuantity = visitInfo.benefitQuantity() == null
                                        ? 0
                                        : Math.max(visitInfo.benefitQuantity(), 0);

                        BenefitConsumption benefitConsumption = null;
                        long usedBenefitQuantity = 0;

                        if (visitInfo.packageBenefitId() != null && benefitQuantity > 0) {

                                benefitConsumption = benefitConsumptionService.getForUpdate(
                                                booking.getId(),
                                                visitInfo.packageBenefitId());

                                usedBenefitQuantity = benefitConsumption.getUsedQuantity() == null
                                                ? 0
                                                : benefitConsumption.getUsedQuantity();
                        }

                        // 13. Tính giá.
                        PricingResult amount = pricingCalculator.calculate(
                                        visitInfo.price(),
                                        visitInfo.discountPercent(),
                                        DEFAULT_QUANTITY,
                                        benefitQuantity,
                                        usedBenefitQuantity);

                        // 14. Cập nhật lượt benefit đã được áp dụng.
                        if (benefitConsumption != null && amount.discountedQuantity() > 0) {

                                benefitConsumptionService.consume(
                                                benefitConsumption,
                                                amount.discountedQuantity());
                        }

                        // 15. Tạo usage mới - CHECK-IN.
                        savedUsage = activityVisitUsageRepository.save(
                                        buildUsage(bookingPassenger, request, amount, now));
                }

                // 16. Liên kết command với usage và đánh dấu hoàn thành.
                command.setActivityVisitUsageId(savedUsage.getId());
                command.setStatus(PosCommand.CommandStatus.COMPLETED);

                posCommandRepository.save(command);

                return activityVisitUsageMapper.toResponse(savedUsage);
        }

        private String generatePayloadHash(ActivityVisitUsageRequest request) {

                String nfcCardUid = request.nfcCardUid();
                String visitTourId = request.visitTourId().toString();

                // Length-prefix giống Product.
                String payload = nfcCardUid.length() + ":" + nfcCardUid
                                + visitTourId.length() + ":" + visitTourId;

                try {
                        MessageDigest digest = MessageDigest.getInstance("SHA-256");

                        byte[] hash = digest.digest(
                                        payload.getBytes(StandardCharsets.UTF_8));

                        return HexFormat.of().formatHex(hash);

                } catch (NoSuchAlgorithmException exception) {
                        throw new IllegalStateException(
                                        "Không thể tạo mã kiểm tra giao dịch.",
                                        exception);
                }
        }

        @Override
        @Transactional(readOnly = true)
        public List<ActivityVisitUsageResponse> getByBookingPassengerId(
                        Long bookingPassengerId) {

                return activityVisitUsageRepository
                                .findAllByBookingPassengerIdOrderByUsedAtDesc(bookingPassengerId)
                                .stream()
                                .map(activityVisitUsageMapper::toResponse)
                                .toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<ActivityVisitUsageResponse> getByUserId(UUID userId) {

                return activityVisitUsageRepository
                                .findAllByBookingPassenger_Booking_CreatedByUserIdOrderByUsedAtDesc(
                                                userId)
                                .stream()
                                .map(activityVisitUsageMapper::toResponse)
                                .toList();
        }

        private ActivityVisitUsage buildUsage(
                        BookingPassenger bookingPassenger,
                        ActivityVisitUsageRequest request,
                        PricingResult amount,
                        LocalDateTime now) {

                ActivityVisitUsage usage = new ActivityVisitUsage();

                usage.setBookingPassenger(bookingPassenger);
                usage.setVisitTourId(request.visitTourId());
                usage.setQuantity(DEFAULT_QUANTITY);
                usage.setUnitPrice(amount.unitPrice());
                usage.setDiscountAmount(amount.discountAmount());
                usage.setFinalAmount(amount.finalAmount());
                usage.setUsedAt(now);
                usage.setEndedAt(null);

                return usage;
        }

        @Override
        @Transactional(readOnly = true)
        public List<ActivityVisitUsageManagementResponse> getManagementUsages() {

                List<ActivityVisitUsage> usages = activityVisitUsageRepository
                                .findAllByOrderByUsedAtDesc();

                if (usages.isEmpty()) {
                        return List.of();
                }

                List<UUID> visitTourIds = usages.stream()
                                .map(ActivityVisitUsage::getVisitTourId)
                                .distinct()
                                .toList();

                List<ActivityVisitUsageManagementInfo> visitInfos = visitTourManagementClient
                                .getVisitTourUsageInfo(visitTourIds);

                Map<UUID, ActivityVisitUsageManagementInfo> visitInfoMap = visitInfos.stream()
                                .collect(Collectors.toMap(
                                                ActivityVisitUsageManagementInfo::visitTourId,
                                                Function.identity(),
                                                (first, second) -> first));

                return usages.stream()
                                .map(usage -> activityVisitUsageManagementMapper.toResponse(
                                                usage,
                                                visitInfoMap.get(usage.getVisitTourId())))
                                .toList();
        }
}
