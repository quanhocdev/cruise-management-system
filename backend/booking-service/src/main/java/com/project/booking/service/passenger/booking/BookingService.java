package com.project.booking.service.passenger.booking;

import com.project.booking.dto.booking.CreateBookingRequest;
import com.project.booking.dto.booking.BookingResponse;
import java.util.List;
import java.time.LocalDate;
import java.util.UUID;
import com.project.booking.dto.booking.PassengerBookedTourResponse;
import com.project.booking.dto.booking.PassengerTourTrackingResponse;

public interface BookingService {
    // 1. Tạo đơn đặt tour mới
    BookingResponse create(CreateBookingRequest request, UUID userId, String email);

    // 2. Lấy thông tin chi tiết đơn hàng
    BookingResponse get(Long id, UUID requesterId, boolean privileged);

    // 3. Lấy danh sách đơn hàng cá nhân
    List<BookingResponse> getMine(UUID userId);

    // 4. Hủy đơn hàng:
    // - PENDING_PAYMENT: Hủy trực tiếp.
    // - CONFIRMED: Chuyển sang quy trình hoàn tiền.
    BookingResponse cancel(Long id, UUID userId);

    // 5. Gửi nhắc nhở khởi hành tự động
    int sendDepartureReminders(LocalDate departureDate);

    void processPaymentSuccess(Long bookingId);

    List<PassengerBookedTourResponse> getMyBookedTours(UUID userId);

    PassengerTourTrackingResponse getMyBookedTourDetails(
            UUID userId,
            UUID tourId);
}