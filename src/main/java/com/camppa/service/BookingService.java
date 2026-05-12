package com.camppa.service;

import com.camppa.entity.Booking;
import com.camppa.entity.User;
import com.camppa.repository.BookingRepository;
import com.camppa.repository.UserRepository;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/*
 * BOOKING SERVICE
 *
 * เชื่อมต่อกับ:
 * BookingController -> BookingService -> BookingRepository / UserRepository
 *
 * หน้าที่หลัก:
 * - คำนวณจำนวนวันเช่าและราคารวม
 * - บันทึก booking ลงฐานข้อมูล
 * - คำนวณคะแนนสะสมจากยอดจอง
 * - เพิ่มคะแนนให้ผู้ใช้หลังยืนยันชำระเงิน
 */
@Service
public class BookingService {
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    public BookingService(BookingRepository bookingRepository, UserRepository userRepository) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
    }

    public Booking createBooking(Booking booking, User user) {
        if (booking.getQuantity() == null || booking.getQuantity() < 1) {
            booking.setQuantity(1);
        }

        long days = ChronoUnit.DAYS.between(booking.getStartDate(), booking.getEndDate());
        if (days <= 0) days = 1;

        double total = booking.getEquipment().getPricePerDay() * days * booking.getQuantity();
        booking.setTotalPrice(total);

        if (booking.getStatus() == null || booking.getStatus().isBlank()) {
            booking.setStatus("PENDING_PAYMENT");
        }
        if (booking.getCreatedAt() == null) {
            booking.setCreatedAt(LocalDateTime.now());
        }

        return bookingRepository.save(booking);
    }

    public int pointsFor(Booking booking) {
        User user = booking.getUser();
        double total = booking.getTotalPrice() == null ? 0 : booking.getTotalPrice();
        int basePoints = (int) (total / 100) * 10;
        if (user != null && user.getBirthday() != null &&
            user.getBirthday().getMonth() == LocalDate.now().getMonth()) {
            basePoints *= 2;
        }
        return basePoints;
    }

    public void awardPoints(Booking booking) {
        User user = booking.getUser();
        if (user == null) return;
        user.setPoints((user.getPoints() == null ? 0 : user.getPoints()) + pointsFor(booking));
        userRepository.save(user);
    }
}
