package com.project.booking.repository;

import java.util.UUID;

import com.project.booking.model.BookingPassenger;
import com.project.booking.model.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface BookingPassengerRepository extends JpaRepository<BookingPassenger, Long> {

        List<BookingPassenger> findAllByBooking_IdOrderByIdAsc(Long bookingId);

        List<BookingPassenger> findByBooking_CreatedByUserId(UUID userId);

        // Kiểm tra xem hành khách này có đang thuộc bất kỳ đơn hàng CONFIRMED nào không
        boolean existsByPassenger_IdAndBooking_Status(
                        Long passengerId,
                        BookingStatus status);

        // Tìm bản ghi liên kết giữa booking và passenger cụ thể
        Optional<BookingPassenger> findByBooking_IdAndPassenger_Id(
                        Long bookingId,
                        Long passengerId);

        // Tìm hành khách trong booking thông qua NFC card
        Optional<BookingPassenger> findByNfcCardUid(String nfcCardUid);

        List<BookingPassenger> findAllByBooking_Id(Long bookingId);

        /**
         * Tìm và khóa BookingPassenger trong transaction.
         * Dùng để tuần tự hóa các lần scan service của cùng hành khách.
         */
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("""
                        SELECT bp
                        FROM BookingPassenger bp
                        WHERE bp.nfcCardUid = :nfcCardUid
                        """)
        Optional<BookingPassenger> findByNfcCardUidForUpdate(
                        @Param("nfcCardUid") String nfcCardUid);

}
