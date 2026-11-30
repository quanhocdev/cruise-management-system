package com.project.booking.service.passenger;

import com.project.booking.client.TourClient;
import com.project.booking.client.TourPackageClient;
import com.project.booking.dto.booking.*;
import com.project.booking.dto.passenger.PassengerRequest;
import com.project.booking.exception.AppException;
import com.project.booking.mapper.BookingMapper;
import com.project.booking.model.Booking;
import com.project.booking.model.Passenger;
import com.project.booking.model.BookingPassenger;
import com.project.booking.model.enums.BookingPassengerStatus;
import com.project.booking.model.enums.BookingStatus;
import com.project.booking.repository.BookingRepository;
import com.project.booking.repository.PassengerRepository;
import com.project.booking.repository.BookingPassengerRepository;
import com.project.booking.service.passenger.booking.BookingService;
import com.project.booking.service.redis.TourRedisService;

import com.project.common.dto.UploadResult;
import com.project.common.event.BookingConfirmedEvent;
import com.project.common.event.BookingCreatedEvent;
import com.project.common.service.file.FileStorageService;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class BookingServiceImpl implements BookingService {

        private static final String BOOKING_CREATED_TOPIC = "booking-created-topic";
        private final ExecutorService uploadExecutor = Executors.newFixedThreadPool(4);
        private final BookingRepository bookingRepository;
        private final PassengerRepository passengerRepository;
        private final BookingPassengerRepository bookingPassengerRepository;
        private final BookingMapper bookingMapper;
        private final FileStorageService fileStorageService;
        private final KafkaTemplate<String, Object> kafkaTemplate;
        private final TourRedisService tourRedisService;
        private final TourPackageClient tourPackageClient;
        private final TourClient tourClient;

        public BookingServiceImpl(
                        BookingRepository bookingRepository,
                        PassengerRepository passengerRepository,
                        BookingPassengerRepository bookingPassengerRepository,
                        BookingMapper bookingMapper,
                        FileStorageService fileStorageService,
                        KafkaTemplate<String, Object> kafkaTemplate,
                        TourRedisService tourRedisService,
                        TourPackageClient tourPackageClient,
                        TourClient tourClient) {

                this.bookingRepository = bookingRepository;
                this.passengerRepository = passengerRepository;
                this.bookingPassengerRepository = bookingPassengerRepository;
                this.bookingMapper = bookingMapper;
                this.fileStorageService = fileStorageService;
                this.kafkaTemplate = kafkaTemplate;
                this.tourRedisService = tourRedisService;
                this.tourPackageClient = tourPackageClient;
                this.tourClient = tourClient;
        }

        private long lap(String label, long since) {
                long now = System.nanoTime();
                System.out.println(">>> [TIMING] " + label + ": " + (now - since) / 1_000_000 + " ms");
                return now;
        }

        @Override
        public synchronized BookingResponse create(
                        CreateBookingRequest request,
                        UUID userId,
                        String email) {

                try {
                        System.out.println(">>> [SERVICE] Bắt đầu xử lý create booking theo kho phòng...");

                        long start = System.nanoTime();
                        long t = start;

                        UUID packageId = UUID.fromString(request.getTourPackageId());
                        UUID tourId = UUID.fromString(request.getTourId());

                        int requestedRooms = request.getNumberOfRooms() != null
                                        ? request.getNumberOfRooms()
                                        : 1;

                        int passengerCount = request.getPassengers().size();

                        // 1. Lấy thông tin gói Tour
                        TourPackageClient.BookingPackageInfo packageInfo = tourPackageClient
                                        .getBookingPackageInfo(packageId);
                        t = lap("1. goi tour-package", t);

                        Integer roomCapacity = packageInfo.roomCapacity();
                        BigDecimal packagePrice = packageInfo.price();

                        if (roomCapacity == null || roomCapacity <= 0) {
                                throw new AppException(
                                                "Không thể xác định sức chứa của loại phòng!",
                                                HttpStatus.BAD_REQUEST);
                        }

                        // 2. Lấy thông tin Tour
                        TourClient.TourInfo tourInfo = getTourInfo(tourId);
                        t = lap("2. goi tour-service", t);

                        if (tourInfo == null) {
                                throw new AppException(
                                                "Không thể lấy thông tin Tour!",
                                                HttpStatus.BAD_GATEWAY);
                        }

                        // 3. Kiểm tra sức chứa hành khách
                        int totalAllowedPassengers = roomCapacity * requestedRooms;

                        if (passengerCount > totalAllowedPassengers) {
                                throw new AppException(
                                                String.format(
                                                                "Số lượng hành khách (%d người) vượt quá sức chứa của %d phòng (%d người).",
                                                                passengerCount,
                                                                requestedRooms,
                                                                totalAllowedPassengers),
                                                HttpStatus.BAD_REQUEST);
                        }

                        // 4. Trừ kho phòng đồng thời trên Redis
                        Long redisResult = tourRedisService.reservePackageRooms(
                                        packageId,
                                        requestedRooms);
                        t = lap("3. redis tru phong", t);

                        if (redisResult == null || redisResult == -1) {
                                throw new AppException(
                                                "Kho phòng của gói tour này chưa được khởi tạo hoặc không tồn tại!",
                                                HttpStatus.BAD_REQUEST);
                        }

                        if (redisResult == -2) {
                                throw new AppException(
                                                "Rất tiếc, số lượng phòng trống của gói này không đủ đáp ứng yêu cầu!",
                                                HttpStatus.BAD_REQUEST);
                        }

                        // 5. Tính tổng tiền
                        BigDecimal totalAmount = packagePrice.multiply(
                                        BigDecimal.valueOf(requestedRooms));

                        // 6. Lưu Booking
                        Booking booking = new Booking();

                        booking.setCreatedByUserId(userId);
                        booking.setPrimaryContactEmail(email);
                        booking.setTourId(tourId);
                        booking.setTourPackageId(packageId);
                        booking.setBookingCode(generateBookingCode());
                        booking.setNumberOfRooms(requestedRooms);
                        booking.setNumberPassengers(passengerCount);
                        booking.setPrimaryContactName(request.getPrimaryContactName().trim());
                        booking.setPrimaryContactPhone(request.getPrimaryContactPhone().trim());
                        booking.setTotalAmount(totalAmount);
                        booking.setStatus(BookingStatus.PENDING_PAYMENT);

                        Booking savedBooking = bookingRepository.save(booking);
                        t = lap("4. luu booking", t);

                        System.out.println(
                                        ">>> [SERVICE] Đã lưu xong Booking ID: " + savedBooking.getId());

                        // 7. Lưu danh sách hành

                        List<PassengerRequest> passengerReqs = request.getPassengers();

                        List<CompletableFuture<UploadResult>> uploadFutures = passengerReqs.stream()
                                        .map(p -> (p.getIdCardImage() != null && !p.getIdCardImage().isEmpty())
                                                        ? CompletableFuture.supplyAsync(
                                                                        () -> fileStorageService.saveMultipart(
                                                                                        p.getIdCardImage(),
                                                                                        "passengers"),
                                                                        uploadExecutor)
                                                        : CompletableFuture.<UploadResult>completedFuture(null))
                                        .toList();

                        for (int i = 0; i < passengerReqs.size(); i++) {

                                PassengerRequest pReq = passengerReqs.get(i);

                                Passenger passenger = new Passenger();

                                passenger.setFullName(
                                                pReq.getFullName() != null
                                                                ? pReq.getFullName().trim()
                                                                : null);

                                passenger.setDateOfBirth(pReq.getDateOfBirth());

                                passenger.setGender(
                                                pReq.getGender() != null
                                                                ? pReq.getGender().trim()
                                                                : null);

                                passenger.setPhoneNumber(pReq.getPhoneNumber());
                                passenger.setEmail(pReq.getEmail());
                                passenger.setIdCardType(pReq.getIdCardType());

                                passenger.setIdentificationNumber(
                                                pReq.getIdentificationNumber() != null
                                                                ? pReq.getIdentificationNumber().trim()
                                                                : null);

                                passenger.setDocumentNote(pReq.getDocumentNote());

                                UploadResult uploadResult;
                                try {
                                        uploadResult = uploadFutures.get(i).join();
                                } catch (CompletionException ex) {
                                        throw ex.getCause() instanceof RuntimeException re ? re : ex;
                                }

                                if (uploadResult != null) {
                                        passenger.setIdCardImageUrl(uploadResult.getUrl());
                                        passenger.setIdCardImagePublicId(uploadResult.getPublicId());
                                }

                                Passenger savedPassenger = passengerRepository.save(passenger);

                                BookingPassenger link = new BookingPassenger();

                                link.setBooking(savedBooking);
                                link.setPassenger(savedPassenger);
                                link.setStatus(BookingPassengerStatus.PENDING);

                                bookingPassengerRepository.save(link);
                        }

                        t = lap("5. luu tat ca hanh khach (gom upload)", t);
                        // 8. Bắn Kafka Event
                        BookingCreatedEvent event = new BookingCreatedEvent(
                                        savedBooking.getId(),
                                        userId,
                                        savedBooking.getTourId(),
                                        savedBooking.getTourPackageId(),
                                        passengerCount,
                                        savedBooking.getTotalAmount(),
                                        LocalDateTime.now());

                        kafkaTemplate.send(
                                        BOOKING_CREATED_TOPIC,
                                        savedBooking.getId().toString(),
                                        event);

                        t = lap("6. kafka send", t);

                        System.out.println(
                                        ">>> [KAFKA PRODUCER] Đã bắn event PENDING_PAYMENT cho Booking ID: "
                                                        + savedBooking.getId());

                        // 9. Lấy danh sách hành khách
                        List<BookingPassenger> links = bookingPassengerRepository
                                        .findAllByBooking_IdOrderByIdAsc(savedBooking.getId());

                        // 10. Trả BookingResponse kèm thông tin Tour
                        BookingResponse res = bookingMapper.toResponse(
                                        savedBooking,
                                        links,
                                        tourInfo);
                        t = lap("7. lay hanh khach + mapper", t);
                        lap("TONG create()", start);
                        return res;

                } catch (Exception e) {
                        e.printStackTrace();
                        throw e;
                }
        }

        @Override
        @Transactional(readOnly = true)
        public BookingResponse get(
                        Long id,
                        UUID requesterId,
                        boolean privileged) {

                Booking booking = findBookingById(id);

                if (!privileged
                                && !Objects.equals(booking.getCreatedByUserId(), requesterId)) {

                        throw new AppException(
                                        "You cannot access this booking",
                                        HttpStatus.FORBIDDEN);
                }

                List<BookingPassenger> links = bookingPassengerRepository
                                .findAllByBooking_IdOrderByIdAsc(booking.getId());

                TourClient.TourInfo tourInfo = getTourInfo(booking.getTourId());

                return bookingMapper.toResponse(
                                booking,
                                links,
                                tourInfo);
        }

        @Override
        @Transactional(readOnly = true)
        public List<BookingResponse> getMine(UUID userId) {

                List<Booking> bookings = bookingRepository
                                .findAllByCreatedByUserIdOrderByCreatedAtDesc(userId);

                // Cache TourInfo trong phạm vi request.
                // Những booking cùng Tour chỉ gọi Tour Service một lần.
                Map<UUID, TourClient.TourInfo> tourInfoMap = new HashMap<>();

                return bookings.stream()
                                .map(booking -> {

                                        List<BookingPassenger> links = bookingPassengerRepository
                                                        .findAllByBooking_IdOrderByIdAsc(booking.getId());

                                        TourClient.TourInfo tourInfo = tourInfoMap.computeIfAbsent(
                                                        booking.getTourId(),
                                                        this::getTourInfo);

                                        return bookingMapper.toResponse(
                                                        booking,
                                                        links,
                                                        tourInfo);
                                })
                                .toList();
        }

        @Override
        @Transactional
        public BookingResponse cancel(Long id, UUID userId) {

                Booking booking = findBookingById(id);

                // 1. Kiểm tra quyền sở hữu
                if (!Objects.equals(booking.getCreatedByUserId(), userId)) {
                        throw new AppException(
                                        "You cannot cancel this booking",
                                        HttpStatus.FORBIDDEN);
                }

                // 2. Chỉ hủy booking chưa thanh toán
                if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
                        throw new AppException(
                                        "Only unpaid bookings can be cancelled directly",
                                        HttpStatus.CONFLICT);
                }

                // 3. Trả số phòng đã đặt về Redis
                UUID releaseRequestId = UUID.nameUUIDFromBytes(
                                ("booking-cancel-" + booking.getId())
                                                .getBytes(java.nio.charset.StandardCharsets.UTF_8));

                Long result = tourRedisService.releasePackageRooms(
                                booking.getTourPackageId(),
                                booking.getNumberOfRooms(),
                                releaseRequestId);

                if (result == null || (result != 0L && result != 1L)) {
                        throw new AppException(
                                        "Unable to release booking rooms",
                                        HttpStatus.INTERNAL_SERVER_ERROR);
                }

                // 4. Cập nhật trạng thái booking
                booking.setStatus(BookingStatus.CANCELLED);

                Booking saved = bookingRepository.save(booking);

                // 5. Lấy thông tin hành khách
                List<BookingPassenger> links = bookingPassengerRepository
                                .findAllByBooking_IdOrderByIdAsc(saved.getId());

                // 6. Lấy thông tin tour
                TourClient.TourInfo tourInfo = getTourInfo(saved.getTourId());

                return bookingMapper.toResponse(
                                saved,
                                links,
                                tourInfo);
        }

        @Override
        public int sendDepartureReminders(LocalDate departureDate) {
                return 0;
        }

        private Booking findBookingById(Long id) {
                return bookingRepository.findById(id)
                                .orElseThrow(() -> new AppException(
                                                "Booking not found: " + id,
                                                HttpStatus.NOT_FOUND));
        }

        /**
         * Lấy thông tin Tour từ Tour Service.
         */
        private TourClient.TourInfo getTourInfo(UUID tourId) {

                if (tourId == null) {
                        throw new AppException(
                                        "Booking does not have a valid tour ID",
                                        HttpStatus.BAD_REQUEST);
                }

                TourClient.TourInfo tourInfo = tourClient.getTourInfo(tourId);

                if (tourInfo == null) {
                        throw new AppException(
                                        "Unable to retrieve tour information",
                                        HttpStatus.BAD_GATEWAY);
                }

                return tourInfo;
        }

        private String generateBookingCode() {

                for (int attempt = 0; attempt < 10; attempt++) {

                        String code = "BK-" + UUID.randomUUID()
                                        .toString()
                                        .substring(0, 8)
                                        .toUpperCase();

                        if (!bookingRepository.existsByBookingCode(code)) {
                                return code;
                        }
                }

                throw new AppException(
                                "Cannot generate a unique booking code",
                                HttpStatus.INTERNAL_SERVER_ERROR);
        }

        @Override
        @Transactional
        public void processPaymentSuccess(Long bookingId) {

                Booking booking = bookingRepository.findById(bookingId).orElse(null);

                if (booking == null) {
                        System.out.println(
                                        ">>> [SERVICE] Không tìm thấy Booking ID: " + bookingId);
                        return;
                }

                if (booking.getStatus() == BookingStatus.PENDING_PAYMENT) {

                        booking.setStatus(BookingStatus.CONFIRMED);

                        Booking savedBooking = bookingRepository.save(booking);

                        System.out.println(
                                        ">>> [SERVICE] Đã cập nhật đơn hàng #" + bookingId + " thành CONFIRMED.");

                        BookingConfirmedEvent confirmedEvent = new BookingConfirmedEvent(
                                        savedBooking.getId(),
                                        savedBooking.getCreatedByUserId(),
                                        savedBooking.getPrimaryContactEmail(),
                                        savedBooking.getPrimaryContactName(),
                                        savedBooking.getBookingCode(),
                                        savedBooking.getNumberPassengers(),
                                        savedBooking.getTotalAmount());

                        kafkaTemplate.send(
                                        "booking-confirmed-topic",
                                        savedBooking.getBookingCode(),
                                        confirmedEvent);

                        System.out.println(
                                        ">>> [KAFKA PRODUCER] Đã bắn event BookingConfirmedEvent cho mã: "
                                                        + savedBooking.getBookingCode());

                } else {

                        System.out.println(
                                        ">>> [SERVICE] Đơn hàng #" + bookingId
                                                        + " đã ở trạng thái: " + booking.getStatus());
                }
        }

        @Override
        @Transactional(readOnly = true)
        public List<PassengerBookedTourResponse> getMyBookedTours(UUID userId) {

                // Lấy tất cả booking CONFIRMED của passenger.
                List<Booking> bookings = bookingRepository
                                .findAllByCreatedByUserIdAndStatusOrderByCreatedAtDesc(
                                                userId,
                                                BookingStatus.CONFIRMED);

                if (bookings.isEmpty()) {
                        return List.of();
                }

                // Lấy các tourId duy nhất để tránh gọi Tour Service trùng lặp.
                List<UUID> tourIds = bookings.stream()
                                .map(Booking::getTourId)
                                .filter(Objects::nonNull)
                                .distinct()
                                .toList();

                if (tourIds.isEmpty()) {
                        return List.of();
                }

                // Gọi Tour Service một lần và lập bản đồ TourInfo theo tourId.
                Map<UUID, TourClient.TourInfo> tourInfoMap = new HashMap<>();

                List<TourClient.TourInfo> tourInfos = tourClient.getToursInfo(tourIds);

                if (tourInfos != null) {
                        for (TourClient.TourInfo tourInfo : tourInfos) {
                                if (tourInfo != null && tourInfo.tourId() != null) {
                                        tourInfoMap.putIfAbsent(tourInfo.tourId(), tourInfo);
                                }
                        }
                }

                // Trả về từng booking, không gom theo tourId.
                return bookings.stream()
                                .filter(booking -> booking.getTourId() != null)
                                .map(booking -> {
                                        TourClient.TourInfo tourInfo = tourInfoMap.get(booking.getTourId());

                                        if (tourInfo == null) {
                                                throw new AppException(
                                                                "Unable to retrieve tour information for booking: "
                                                                                + booking.getId(),
                                                                HttpStatus.BAD_GATEWAY);
                                        }

                                        return new PassengerBookedTourResponse(
                                                        booking.getId(),
                                                        tourInfo.tourId(),
                                                        tourInfo.tourCode(),
                                                        tourInfo.tourName(),
                                                        tourInfo.departureDate(),
                                                        tourInfo.endDate(),
                                                        tourInfo.statusTrip());
                                })
                                .toList();
        }

        @Override
        @Transactional(readOnly = true)
        public PassengerTourTrackingResponse getMyBookedTourDetails(
                        UUID userId,
                        UUID tourId) {

                if (userId == null || tourId == null) {
                        throw new AppException(
                                        "Invalid user ID or tour ID",
                                        HttpStatus.BAD_REQUEST);
                }

                // Kiểm tra user có booking đã thanh toán thành công
                // thuộc Tour này hay không.
                boolean hasConfirmedBooking = bookingRepository
                                .existsByCreatedByUserIdAndTourIdAndStatus(
                                                userId,
                                                tourId,
                                                BookingStatus.CONFIRMED);

                if (!hasConfirmedBooking) {
                        throw new AppException(
                                        "You do not have a confirmed booking for this tour",
                                        HttpStatus.FORBIDDEN);
                }

                // Lấy lịch trình và vị trí tàu từ Tour Service.
                PassengerTourTrackingResponse response = tourClient
                                .getTourTrackingDetails(tourId);

                if (response == null) {
                        throw new AppException(
                                        "Unable to retrieve tour tracking details",
                                        HttpStatus.BAD_GATEWAY);
                }

                return response;
        }
}