
package com.project.booking.service.convenience.service;

import com.project.booking.client.ServiceTourClient;
import com.project.booking.client.ServiceTourClient.ServiceUsageInfo;
import com.project.booking.client.ServiceTourManagementClient;
import com.project.booking.client.ServiceTourManagementClient.ServiceUsageManagementInfo;
import com.project.booking.dto.convenience.service.ServiceUsageManagementResponse;
import com.project.booking.dto.convenience.service.ServiceUsageRequest;
import com.project.booking.dto.convenience.service.ServiceUsageResponse;
import com.project.booking.kafka.ServiceCompletedEventProducer;
import com.project.booking.mapper.usage.ServiceUsageMapper;
import com.project.booking.model.BenefitConsumption;
import com.project.booking.model.Booking;
import com.project.booking.model.BookingPassenger;
import com.project.booking.model.PosCommand;
import com.project.booking.model.ServiceUsage;
import com.project.booking.repository.PosCommandRepository;
import com.project.booking.repository.ServiceUsageRepository;
import com.project.common.event.ServiceCompletedEvent;

import com.project.booking.service.common.benefit.BenefitConsumptionService;
import com.project.booking.service.common.pricing.PricingCalculator;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
public class ServiceUsageServiceImpl implements ServiceUsageService {

        private static final long USAGE_QUANTITY = 1L;
        private static final String OPERATION_SERVICE_USAGE = "SERVICE_USAGE";

        private final ServiceCompletedEventProducer serviceCompletedEventProducer;
        private final ServiceUsageRepository serviceUsageRepository;
        private final PosCommandRepository posCommandRepository;
        private final ServiceUsageMapper serviceUsageMapper;
        private final ServiceTourClient serviceTourClient;
        private final BenefitConsumptionService benefitConsumptionService;
        private final ServiceValidator serviceValidator;
        private final PricingCalculator pricingCalculator;
        private final ServiceTourManagementClient serviceTourManagementClient;

        public ServiceUsageServiceImpl(
                        ServiceCompletedEventProducer serviceCompletedEventProducer,
                        ServiceUsageRepository serviceUsageRepository,
                        PosCommandRepository posCommandRepository,
                        ServiceUsageMapper serviceUsageMapper,
                        ServiceTourClient serviceTourClient,
                        BenefitConsumptionService benefitConsumptionService,
                        ServiceValidator serviceValidator,
                        PricingCalculator pricingCalculator,
                        ServiceTourManagementClient serviceTourManagementClient) {

                this.serviceCompletedEventProducer = serviceCompletedEventProducer;
                this.serviceUsageRepository = serviceUsageRepository;
                this.posCommandRepository = posCommandRepository;
                this.serviceUsageMapper = serviceUsageMapper;
                this.serviceTourClient = serviceTourClient;
                this.benefitConsumptionService = benefitConsumptionService;
                this.serviceValidator = serviceValidator;
                this.pricingCalculator = pricingCalculator;
                this.serviceTourManagementClient = serviceTourManagementClient;
        }

        @Override
        @Transactional
        public ServiceUsageResponse scan(
                        ServiceUsageRequest request,
                        UUID actorId) {

                // 1. Validate thông tin định danh thao tác
                if (actorId == null) {
                        throw new ResponseStatusException(
                                        HttpStatus.UNAUTHORIZED,
                                        "Không xác định được nhân viên thực hiện thao tác.");
                }

                if (request.clientRequestId() == null) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "Client request ID không được để trống.");
                }

                // 2. Tính hash từ dữ liệu nghiệp vụ.
                // Không đưa clientRequestId vào hash.
                String payloadHash = calculatePayloadHash(
                                request.nfcCardUid(),
                                request.serviceTourId());

                // 3. Tạo command nếu clientRequestId chưa tồn tại.
                // Nếu đã tồn tại thì không tạo thêm bản ghi.
                posCommandRepository.insertIfAbsent(
                                UUID.randomUUID(),
                                request.clientRequestId(),
                                actorId,
                                OPERATION_SERVICE_USAGE,
                                payloadHash);

                // 4. Khóa command để xử lý an toàn khi có request đồng thời.
                PosCommand command = posCommandRepository
                                .findByClientRequestIdForUpdate(request.clientRequestId())
                                .orElseThrow(() -> new IllegalStateException(
                                                "Không tìm thấy POS command sau khi khởi tạo."));

                // 5. Kiểm tra command có thuộc đúng nhân viên không.
                if (!command.getActorId().equals(actorId)) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Client request ID đã được sử dụng bởi tài khoản khác.");
                }

                // 6. Kiểm tra đúng loại thao tác.
                if (!OPERATION_SERVICE_USAGE.equals(command.getOperation())) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Client request ID đã được sử dụng cho thao tác khác.");
                }

                // 7. Kiểm tra dữ liệu request có giống lần gửi đầu không.
                if (!command.getPayloadHash().equals(payloadHash)) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Client request ID đã được sử dụng với dữ liệu khác.");
                }

                // 8. Nếu đã hoàn thành thì trả về kết quả cũ.
                // Tuyệt đối không thực hiện CHECK-IN/CHECK-OUT lần nữa.
                if (command.getStatus() == PosCommand.CommandStatus.COMPLETED) {

                        if (command.getServiceUsageId() == null) {
                                throw new IllegalStateException(
                                                "POS command đã hoàn thành nhưng thiếu serviceUsageId.");
                        }

                        ServiceUsage previousUsage = serviceUsageRepository
                                        .findById(command.getServiceUsageId())
                                        .orElseThrow(() -> new IllegalStateException(
                                                        "Không tìm thấy ServiceUsage đã được ghi nhận."));

                        return serviceUsageMapper.toResponse(previousUsage);
                }

                // 9. Khóa BookingPassenger.
                // Giúp tuần tự hóa các lượt quét khác ID của cùng hành khách.
                BookingPassenger bookingPassenger = serviceValidator
                                .validateAndGetPassengerForUpdate(request.nfcCardUid());

                Booking booking = bookingPassenger.getBooking();
                serviceValidator.validateBooking(booking);

                // 10. Lấy thông tin ServiceTour từ Tour Service.
                ServiceUsageInfo serviceInfo = serviceTourClient.getServiceUsageInfo(
                                request.serviceTourId(),
                                booking.getTourPackageId());

                serviceValidator.validateService(booking, serviceInfo);

                LocalDateTime now = LocalDateTime.now();

                // 11. Kiểm tra hành khách có đang sử dụng service không.
                ServiceUsage activeUsage = serviceUsageRepository.findActiveUsage(
                                bookingPassenger.getId(),
                                request.serviceTourId(),
                                now).orElse(null);

                // 12. Đang sử dụng -> CHECK-OUT.
                if (activeUsage != null) {

                        activeUsage.setEndedAt(now);

                        ServiceUsage savedUsage = serviceUsageRepository.save(activeUsage);

                        // Đánh dấu command hoàn thành và lưu kết quả.
                        completeCommand(command, savedUsage.getId());

                        // Chỉ phát event khi thực hiện CHECK-OUT thành công.
                        serviceCompletedEventProducer.sendAfterCommit(
                                        new ServiceCompletedEvent(
                                                        booking.getId(),
                                                        bookingPassenger.getId(),
                                                        booking.getCreatedByUserId(),
                                                        request.serviceTourId(),
                                                        savedUsage.getId(),
                                                        serviceInfo.serviceName(),
                                                        savedUsage.getUsedAt(),
                                                        savedUsage.getEndedAt()));

                        return serviceUsageMapper.toResponse(savedUsage);
                }

                // 13. Chưa sử dụng -> CHECK-IN.
                // Kiểm tra sức chứa và thời hạn.
                serviceValidator.validateCapacity(
                                request.serviceTourId(),
                                serviceInfo.maxPassengers(),
                                now);

                serviceValidator.validateDuration(serviceInfo.durationMinutes());

                LocalDateTime expiresAt = serviceInfo.durationMinutes() == null
                                ? null
                                : now.plusMinutes(serviceInfo.durationMinutes());

                // 14. Lấy thông tin benefit.
                UUID packageBenefitId = serviceInfo.packageBenefitId();

                int benefitQuantity = serviceInfo.benefitQuantity() == null
                                ? 0
                                : Math.max(serviceInfo.benefitQuantity(), 0);

                BenefitConsumption benefitConsumption = null;
                long usedBenefitQuantity = 0;

                // 15. Khóa BenefitConsumption để tránh sử dụng benefit đồng thời.
                if (packageBenefitId != null && benefitQuantity > 0) {

                        benefitConsumption = benefitConsumptionService.getForUpdate(
                                        booking.getId(),
                                        packageBenefitId);

                        usedBenefitQuantity = benefitConsumption.getUsedQuantity() == null
                                        ? 0
                                        : benefitConsumption.getUsedQuantity();
                }

                // 16. Tính giá bằng PricingCalculator dùng chung.
                var pricingResult = pricingCalculator.calculate(
                                serviceInfo.unitPrice(),
                                serviceInfo.discountPercent(),
                                USAGE_QUANTITY,
                                benefitQuantity,
                                usedBenefitQuantity);

                // 17. Cập nhật số lượng benefit đã được áp dụng.
                if (benefitConsumption != null
                                && pricingResult.discountedQuantity() > 0) {

                        benefitConsumptionService.consume(
                                        benefitConsumption,
                                        pricingResult.discountedQuantity());
                }

                // 18. Tạo ServiceUsage với snapshot giá tại thời điểm CHECK-IN.
                ServiceUsage usage = new ServiceUsage();
                usage.setBookingPassenger(bookingPassenger);
                usage.setServiceTourId(request.serviceTourId());
                usage.setUnitPrice(pricingResult.unitPrice());
                usage.setDiscountAmount(pricingResult.discountAmount());
                usage.setFinalAmount(pricingResult.finalAmount());
                usage.setUsedAt(now);
                usage.setExpiresAt(expiresAt);
                usage.setEndedAt(null);

                ServiceUsage savedUsage = serviceUsageRepository.save(usage);

                // 19. Đánh dấu command hoàn thành và lưu kết quả CHECK-IN.
                completeCommand(command, savedUsage.getId());

                return serviceUsageMapper.toResponse(savedUsage);
        }

        /**
         * Lưu kết quả nghiệp vụ vào POS command.
         * Cùng transaction với thao tác tạo/cập nhật ServiceUsage.
         */
        private void completeCommand(PosCommand command, Long serviceUsageId) {

                command.setServiceUsageId(serviceUsageId);
                command.setStatus(PosCommand.CommandStatus.COMPLETED);

                posCommandRepository.save(command);
        }

        /**
         * Hash dữ liệu request bằng SHA-256.
         * Dùng length-prefix để tránh nhập nhằng khi nối các trường.
         */
        private String calculatePayloadHash(
                        String nfcCardUid,
                        UUID serviceTourId) {

                try {
                        MessageDigest digest = MessageDigest.getInstance("SHA-256");

                        updateDigest(digest, nfcCardUid);
                        updateDigest(digest, serviceTourId.toString());

                        return HexFormat.of().formatHex(digest.digest());

                } catch (NoSuchAlgorithmException e) {
                        throw new IllegalStateException(
                                        "Không hỗ trợ thuật toán SHA-256.", e);
                }
        }

        private void updateDigest(MessageDigest digest, String value) {

                byte[] bytes = value.getBytes(StandardCharsets.UTF_8);

                digest.update((byte) (bytes.length >>> 24));
                digest.update((byte) (bytes.length >>> 16));
                digest.update((byte) (bytes.length >>> 8));
                digest.update((byte) bytes.length);
                digest.update(bytes);
        }

        @Override
        @Transactional(readOnly = true)
        public List<ServiceUsageResponse> getByBookingPassengerId(
                        Long bookingPassengerId) {

                return serviceUsageRepository
                                .findAllByBookingPassenger_IdOrderByUsedAtDesc(bookingPassengerId)
                                .stream()
                                .map(serviceUsageMapper::toResponse)
                                .toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<ServiceUsageResponse> getByUserId(UUID userId) {

                return serviceUsageRepository
                                .findAllByBookingPassenger_Booking_CreatedByUserIdOrderByUsedAtDesc(userId)
                                .stream()
                                .map(serviceUsageMapper::toResponse)
                                .toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<ServiceUsageManagementResponse> getManagementUsages() {

                List<ServiceUsage> usages = serviceUsageRepository
                                .findAllByOrderByUsedAtDesc();

                if (usages.isEmpty()) {
                        return List.of();
                }

                List<UUID> serviceTourIds = usages.stream()
                                .map(ServiceUsage::getServiceTourId)
                                .filter(java.util.Objects::nonNull)
                                .distinct()
                                .toList();

                List<ServiceUsageManagementInfo> serviceInfos = serviceTourManagementClient
                                .getServiceUsageInfo(serviceTourIds);

                Map<UUID, ServiceUsageManagementInfo> serviceInfoMap = serviceInfos.stream()
                                .collect(Collectors.toMap(
                                                ServiceUsageManagementInfo::serviceTourId,
                                                Function.identity(),
                                                (first, second) -> first));

                return usages.stream()
                                .map(usage -> serviceUsageMapper.toManagementResponse(
                                                usage,
                                                serviceInfoMap.get(usage.getServiceTourId())))
                                .toList();
        }
}
