package com.camppa.controller;

import com.camppa.dto.ReviewRequest;
import com.camppa.entity.Booking;
import com.camppa.entity.Equipment;
import com.camppa.entity.Review;
import com.camppa.entity.User;
import com.camppa.entity.UserRole;
import com.camppa.repository.BookingRepository;
import com.camppa.repository.EquipmentRepository;
import com.camppa.repository.ReviewRepository;
import com.camppa.repository.UserRepository;
import com.camppa.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;
    private final UserService userService;

    public ReviewController(
            ReviewRepository reviewRepository,
            UserRepository userRepository,
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository,
            UserService userService) {
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<?> getReviews(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "includeHidden", defaultValue = "false") boolean includeHidden) {
        User user = userService.validateToken(authorization).orElse(null);
        if (includeHidden && (user == null || user.getRole() != UserRole.ADMIN)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin permission required"));
        }
        List<Map<String, Object>> result = reviewRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(review -> includeHidden || "VISIBLE".equalsIgnoreCase(review.getStatus()))
                .map(this::toResponse)
                .toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/equipment/{equipmentId}")
    public List<Map<String, Object>> getEquipmentReviews(@PathVariable Long equipmentId) {
        return reviewRepository.findByEquipmentIdAndStatusOrderByCreatedAtDesc(equipmentId, "VISIBLE")
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    public ResponseEntity<?> createReview(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ReviewRequest request) {
        User sessionUser = userService.validateToken(authorization).orElse(null);
        if (sessionUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "กรุณาเข้าสู่ระบบก่อนรีวิว"));
        }
        if (request.getEquipmentId() == null || request.getBookingId() == null || request.getRating() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "กรุณาระบุอุปกรณ์ รายการเช่า และคะแนนดาว"));
        }
        if (request.getRating() < 1 || request.getRating() > 5) {
            return ResponseEntity.badRequest().body(Map.of("message", "คะแนนต้องอยู่ระหว่าง 1-5 ดาว"));
        }

        User user = userRepository.findById(sessionUser.getId()).orElse(null);
        Equipment equipment = equipmentRepository.findById(request.getEquipmentId()).orElse(null);
        Booking booking = bookingRepository.findById(request.getBookingId()).orElse(null);
        if (user == null || equipment == null || booking == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "ไม่พบข้อมูลผู้ใช้ อุปกรณ์ หรือรายการเช่า"));
        }
        if (booking.getUser() == null || !booking.getUser().getId().equals(user.getId())
                || booking.getEquipment() == null || !booking.getEquipment().getId().equals(equipment.getId())
                || (!"COMPLETED".equalsIgnoreCase(booking.getStatus()) && !"RETURNED".equalsIgnoreCase(booking.getStatus()))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "รีวิวได้เฉพาะรายการเช่าที่เสร็จสิ้นจริงของคุณเท่านั้น"));
        }

        Review review = reviewRepository.findFirstByBookingIdOrderByCreatedAtDesc(booking.getId()).orElseGet(Review::new);
        review.setUser(user);
        review.setEquipment(equipment);
        review.setBooking(booking);
        review.setRating(request.getRating());
        review.setComment(request.getComment() == null ? "" : request.getComment().trim());
        Review saved = reviewRepository.save(review);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "บันทึกรีวิวเรียบร้อย",
                "review", toResponse(saved)
        ));
    }

    @PatchMapping("/{id}/visibility")
    public ResponseEntity<?> updateVisibility(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        if (userService.validateToken(authorization).filter(user -> user.getRole() == UserRole.ADMIN).isEmpty()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin permission required"));
        }
        return reviewRepository.findById(id)
                .map(review -> {
                    boolean visible = Boolean.TRUE.equals(body.get("visible"));
                    review.setStatus(visible ? "VISIBLE" : "HIDDEN");
                    Review saved = reviewRepository.save(review);
                    return ResponseEntity.ok(Map.of("message", visible ? "แสดงรีวิวแล้ว" : "ซ่อนรีวิวแล้ว", "review", toResponse(saved)));
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "ไม่พบรีวิว")));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteReview(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        if (userService.validateToken(authorization).filter(user -> user.getRole() == UserRole.ADMIN).isEmpty()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin permission required"));
        }
        if (!reviewRepository.existsById(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "ไม่พบรีวิว"));
        }
        reviewRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "ลบรีวิวเรียบร้อย"));
    }

    private Map<String, Object> toResponse(Review review) {
        Equipment equipment = review.getEquipment();
        User user = review.getUser();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", review.getId());
        response.put("userId", user == null ? 0 : user.getId());
        response.put("username", user == null ? "ลูกค้า CAMP PA" : user.getUsername());
        response.put("equipmentId", equipment == null ? 0 : equipment.getId());
        response.put("equipmentName", equipment == null ? "" : equipment.getName());
        response.put("bookingId", review.getBooking() == null ? 0 : review.getBooking().getId());
        response.put("rating", review.getRating());
        response.put("comment", review.getComment() == null ? "" : review.getComment());
        response.put("status", review.getStatus() == null ? "VISIBLE" : review.getStatus());
        response.put("createdAt", review.getCreatedAt());
        return response;
    }
}
