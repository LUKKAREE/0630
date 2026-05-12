package com.camppa.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.camppa.entity.Booking;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByUserIdOrderByIdDesc(Long userId);
    List<Booking> findByUserIdAndStatusOrderByIdDesc(Long userId, String status);
}
