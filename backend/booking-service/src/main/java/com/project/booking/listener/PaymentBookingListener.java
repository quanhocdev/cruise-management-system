package com.project.booking.listener;

import com.project.booking.service.passenger.booking.BookingService;
import com.project.common.event.PaymentSuccessEvent;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentBookingListener {

    private final BookingService bookingService;

    public PaymentBookingListener(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @KafkaListener(topics = "payment-success-topic", groupId = "booking-service-group")
    public void handlePaymentSuccess(PaymentSuccessEvent event) {
        System.out.println(">>> [BOOKING LISTENER] Nhận event thanh toán cho Booking ID: " + event.bookingId());

        if ("SUCCESS".equalsIgnoreCase(event.status())) {
            bookingService.processPaymentSuccess(event.bookingId());
        }
    }
}