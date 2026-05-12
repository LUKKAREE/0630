package com.camppa.controller;

import com.camppa.dto.BookingRequest;
import com.camppa.entity.Booking;
import com.camppa.entity.Equipment;
import com.camppa.entity.Review;
import com.camppa.entity.User;
import com.camppa.entity.UserRole;
import com.camppa.repository.BookingRepository;
import com.camppa.repository.EquipmentRepository;
import com.camppa.repository.ReviewRepository;
import com.camppa.repository.UserRepository;
import com.camppa.service.BookingService;
import com.camppa.service.EquipmentService;
import com.camppa.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
    private static final String PENDING_PAYMENT = "PENDING_PAYMENT";
    private static final String PAYMENT_SUBMITTED = "PAYMENT_SUBMITTED";
    private static final String PAYMENT_APPROVED = "PAYMENT_APPROVED";
    private static final String PAYMENT_REJECTED = "PAYMENT_REJECTED";
    private static final String READY_TO_PICKUP = "READY_TO_PICKUP";
    private static final String RENTING = "RENTING";
    private static final String RETURN_REQUESTED = "RETURN_REQUESTED";
    private static final String RETURNED = "RETURNED";
    private static final String OVERDUE = "OVERDUE";
    private static final String COMPLETED = "COMPLETED";
    private static final String CANCELLED = "CANCELLED";

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final EquipmentRepository equipmentRepository;
    private final BookingService bookingService;
    private final EquipmentService equipmentService;
    private final ReviewRepository reviewRepository;
    private final UserService userService;

    public BookingController(
            BookingRepository bookingRepository,
            UserRepository userRepository,
            EquipmentRepository equipmentRepository,
            BookingService bookingService,
            EquipmentService equipmentService,
            ReviewRepository reviewRepository,
            UserService userService) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.equipmentRepository = equipmentRepository;
        this.bookingService = bookingService;
        this.equipmentService = equipmentService;
        this.reviewRepository = reviewRepository;
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<?> getBookings(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "userId", required = false) Long userId) {
        User sessionUser = userService.validateToken(authorization).orElse(null);
        if (sessionUser == null) return unauthorized();
        if (userId == null && !isStaffOrAdmin(sessionUser)) return forbidden("ไม่มีสิทธิ์ดูรายการจองทั้งหมด");
        if (userId != null && !isStaffOrAdmin(sessionUser) && !sessionUser.getId().equals(userId)) {
            return forbidden("ไม่มีสิทธิ์ดูรายการจองของผู้ใช้นี้");
        }

        List<Booking> bookings = userId == null
                ? bookingRepository.findAll()
                : bookingRepository.findByUserIdOrderByIdDesc(userId);
        return ResponseEntity.ok(bookings.stream().map(this::toResponse).toList());
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getBookingsByUser(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long userId) {
        User sessionUser = userService.validateToken(authorization).orElse(null);
        if (sessionUser == null) return unauthorized();
        if (!isStaffOrAdmin(sessionUser) && !sessionUser.getId().equals(userId)) {
            return forbidden("ไม่มีสิทธิ์ดูรายการจองของผู้ใช้นี้");
        }
        return ResponseEntity.ok(bookingRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::toResponse).toList());
    }

    @PostMapping
    public ResponseEntity<?> createBooking(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody BookingRequest request) {
        if (request.getEquipmentId() == null || request.getStartDate() == null || request.getEndDate() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "กรุณาระบุอุปกรณ์ วันที่รับ และวันที่คืนให้ครบ"));
        }
        User sessionUser = userService.validateToken(authorization).orElse(null);
        if (sessionUser == null) return unauthorized();
        if (request.getUserId() != null && !request.getUserId().equals(sessionUser.getId()) && !isStaffOrAdmin(sessionUser)) {
            return forbidden("ไม่มีสิทธิ์สร้างรายการแทนผู้ใช้นี้");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            return ResponseEntity.badRequest().body(Map.of("message", "วันคืนอุปกรณ์ต้องไม่อยู่ก่อนวันรับ"));
        }

        equipmentService.getAllEquipments();
        User user = userRepository.findById(request.getUserId() == null ? sessionUser.getId() : request.getUserId()).orElse(null);
        Equipment equipment = equipmentRepository.findById(request.getEquipmentId()).orElse(null);
        if (user == null || equipment == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "ไม่พบข้อมูลผู้ใช้หรืออุปกรณ์"));
        }

        int quantity = request.getQuantity() == null || request.getQuantity() < 1 ? 1 : request.getQuantity();
        int currentStock = equipment.getStock() == null ? 0 : equipment.getStock();
        if (quantity > currentStock) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "สินค้าเหลือไม่พอ", "stock", currentStock));
        }

        Booking booking = new Booking();
        booking.setUser(user);
        booking.setEquipment(equipment);
        booking.setStartDate(request.getStartDate());
        booking.setEndDate(request.getEndDate());
        booking.setQuantity(quantity);
        booking.setStatus(PENDING_PAYMENT);

        equipment.setStock(currentStock - quantity);
        equipmentRepository.save(equipment);

        Booking saved = bookingService.createBooking(booking, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "จองสำเร็จ กรุณาแจ้งชำระเงินเพื่อให้พนักงานตรวจสอบ",
                "booking", toResponse(saved),
                "points", user.getPoints() == null ? 0 : user.getPoints(),
                "stock", equipment.getStock()
        ));
    }

    @PatchMapping("/{id}/pay")
    public ResponseEntity<?> submitPayment(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        return bookingRepository.findById(id)
                .map(booking -> {
                    User user = userService.validateToken(authorization).orElse(null);
                    if (!isOwner(user, booking)) return forbidden("ไม่มีสิทธิ์แจ้งชำระเงินรายการนี้");
                    if (isFinalStatus(booking.getStatus()) || RENTING.equalsIgnoreCase(normalizedStatus(booking))) {
                        return conflict("รายการนี้ไม่สามารถแจ้งชำระเงินได้");
                    }
                    booking.setStatus(PAYMENT_SUBMITTED);
                    booking.setPaymentMethod(text(body, "paymentMethod", "QR_CODE"));
                    booking.setBankType(text(body, "bankType", ""));
                    booking.setPaymentReference(text(body, "paymentReference", ""));
                    booking.setPaymentProof(text(body, "paymentProof", ""));
                    booking.setPaymentSubmittedAt(LocalDateTime.now());
                    Booking saved = bookingRepository.save(booking);
                    return ResponseEntity.ok(Map.of(
                            "message", "ส่งข้อมูลชำระเงินแล้ว รอพนักงานตรวจสอบ",
                            "booking", toResponse(saved),
                            "points", user.getPoints() == null ? 0 : user.getPoints()
                    ));
                })
                .orElseGet(() -> notFound("ไม่พบรายการจอง"));
    }

    @PatchMapping("/{id}/approve-payment")
    public ResponseEntity<?> approvePayment(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        return staffTransition(authorization, id, List.of(PAYMENT_SUBMITTED), booking -> {
            boolean firstPayment = booking.getPaidAt() == null;
            booking.setStatus(READY_TO_PICKUP);
            booking.setPaidAt(LocalDateTime.now());
            Booking saved = bookingRepository.save(booking);
            if (firstPayment) bookingService.awardPoints(saved);
            return saved;
        }, "อนุมัติการชำระเงินแล้ว");
    }

    @PatchMapping("/{id}/reject-payment")
    public ResponseEntity<?> rejectPayment(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        return staffTransition(authorization, id, List.of(PAYMENT_SUBMITTED), booking -> {
            booking.setStatus(PAYMENT_REJECTED);
            booking.setPaymentRejectedAt(LocalDateTime.now());
            return bookingRepository.save(booking);
        }, "ปฏิเสธการชำระเงินแล้ว");
    }

    @PatchMapping("/{id}/pickup")
    public ResponseEntity<?> confirmPickup(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        return staffTransition(authorization, id, List.of(READY_TO_PICKUP, PAYMENT_APPROVED), booking -> {
            booking.setStatus(RENTING);
            booking.setPickedUpAt(LocalDateTime.now());
            return bookingRepository.save(booking);
        }, "ยืนยันรับอุปกรณ์แล้ว");
    }

    @PatchMapping("/{id}/return")
    public ResponseEntity<?> returnBooking(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        return bookingRepository.findById(id)
                .map(booking -> {
                    User user = userService.validateToken(authorization).orElse(null);
                    String status = normalizedStatus(booking);
                    if (isOwner(user, booking)) {
                        if (!RENTING.equals(status) && !OVERDUE.equals(status)) return conflict("รายการนี้ยังไม่อยู่ในสถานะกำลังเช่า");
                        booking.setStatus(RETURN_REQUESTED);
                        booking.setReturnRequestedAt(LocalDateTime.now());
                        Booking saved = bookingRepository.save(booking);
                        return ResponseEntity.ok(Map.of("message", "แจ้งคืนอุปกรณ์แล้ว รอพนักงานตรวจสอบ", "booking", toResponse(saved)));
                    }
                    if (!isStaffOrAdmin(user)) return forbidden("ไม่มีสิทธิ์ยืนยันรับคืน");
                    if (!RETURN_REQUESTED.equals(status) && !RENTING.equals(status) && !OVERDUE.equals(status)) {
                        return conflict("รายการนี้ยังไม่พร้อมยืนยันรับคืน");
                    }
                    booking.setStatus(COMPLETED);
                    booking.setReturnedAt(LocalDateTime.now());
                    Equipment equipment = booking.getEquipment();
                    if (equipment != null) {
                        int stock = equipment.getStock() == null ? 0 : equipment.getStock();
                        equipment.setStock(stock + (booking.getQuantity() == null ? 1 : booking.getQuantity()));
                        equipmentRepository.save(equipment);
                    }
                    Booking saved = bookingRepository.save(booking);
                    return ResponseEntity.ok(Map.of("message", "ยืนยันรับคืนและปิดรายการเรียบร้อย", "booking", toResponse(saved)));
                })
                .orElseGet(() -> notFound("ไม่พบรายการจอง"));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<?> cancelBooking(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        return bookingRepository.findById(id)
                .map(booking -> {
                    User user = userService.validateToken(authorization).orElse(null);
                    if (!isOwner(user, booking) && !isStaffOrAdmin(user)) return forbidden("ไม่มีสิทธิ์ยกเลิกรายการนี้");
                    String status = normalizedStatus(booking);
                    if (RENTING.equals(status) || RETURN_REQUESTED.equals(status) || isFinalStatus(status)) {
                        return conflict("รายการนี้ไม่สามารถยกเลิกจากสถานะปัจจุบันได้");
                    }
                    booking.setStatus(CANCELLED);
                    booking.setCancelledAt(LocalDateTime.now());
                    Equipment equipment = booking.getEquipment();
                    if (equipment != null) {
                        int stock = equipment.getStock() == null ? 0 : equipment.getStock();
                        equipment.setStock(stock + (booking.getQuantity() == null ? 1 : booking.getQuantity()));
                        equipmentRepository.save(equipment);
                    }
                    Booking saved = bookingRepository.save(booking);
                    return ResponseEntity.ok(Map.of("message", "ยกเลิกรายการเรียบร้อย", "booking", toResponse(saved)));
                })
                .orElseGet(() -> notFound("ไม่พบรายการจอง"));
    }

    private ResponseEntity<?> staffTransition(String authorization, Long bookingId, List<String> allowed, Function<Booking, Booking> updater, String message) {
        User user = userService.validateToken(authorization).orElse(null);
        if (!isStaffOrAdmin(user)) return forbidden("ต้องเป็น Staff หรือ Admin เท่านั้น");
        return bookingRepository.findById(bookingId)
                .map(booking -> {
                    String status = normalizedStatus(booking);
                    if (!allowed.contains(status)) return conflict("สถานะปัจจุบันไม่รองรับการดำเนินการนี้");
                    Booking saved = updater.apply(booking);
                    return ResponseEntity.ok(Map.of("message", message, "booking", toResponse(saved)));
                })
                .orElseGet(() -> notFound("ไม่พบรายการจอง"));
    }

    private Map<String, Object> toResponse(Booking booking) {
        Equipment equipment = booking.getEquipment();
        User user = booking.getUser();
        long days = 1;
        if (booking.getStartDate() != null && booking.getEndDate() != null) {
            days = ChronoUnit.DAYS.between(booking.getStartDate(), booking.getEndDate());
            if (days <= 0) days = 1;
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", booking.getId());
        response.put("bookingNo", "#BK-" + String.format("%04d", booking.getId() == null ? 0 : booking.getId()));
        response.put("userId", user == null ? 0 : user.getId());
        response.put("username", user == null ? "" : user.getUsername());
        response.put("equipmentId", equipment == null ? 0 : equipment.getId());
        response.put("equipmentName", equipment == null ? "" : equipment.getName());
        response.put("imageUrl", equipment == null || equipment.getImageUrl() == null ? "/icon/TENT.jpg" : equipment.getImageUrl());
        response.put("startDate", booking.getStartDate());
        response.put("endDate", booking.getEndDate());
        response.put("days", days);
        response.put("quantity", booking.getQuantity() == null ? 1 : booking.getQuantity());
        response.put("totalPrice", booking.getTotalPrice() == null ? 0 : booking.getTotalPrice());
        response.put("status", normalizedStatus(booking));
        response.put("statusLabel", statusLabel(booking));
        response.put("statusGroup", statusGroup(booking));
        response.put("paymentMethod", booking.getPaymentMethod() == null ? "" : booking.getPaymentMethod());
        response.put("bankType", booking.getBankType() == null ? "" : booking.getBankType());
        response.put("paymentReference", booking.getPaymentReference() == null ? "" : booking.getPaymentReference());
        response.put("paymentProof", booking.getPaymentProof() == null ? "" : booking.getPaymentProof());
        response.put("paymentSubmittedAt", booking.getPaymentSubmittedAt() == null ? "" : booking.getPaymentSubmittedAt());
        response.put("paidAt", booking.getPaidAt() == null ? "" : booking.getPaidAt());
        response.put("paymentRejectedAt", booking.getPaymentRejectedAt() == null ? "" : booking.getPaymentRejectedAt());
        response.put("pickedUpAt", booking.getPickedUpAt() == null ? "" : booking.getPickedUpAt());
        response.put("returnRequestedAt", booking.getReturnRequestedAt() == null ? "" : booking.getReturnRequestedAt());
        response.put("returnedAt", booking.getReturnedAt() == null ? "" : booking.getReturnedAt());
        response.put("cancelledAt", booking.getCancelledAt() == null ? "" : booking.getCancelledAt());
        response.put("pointsEarned", bookingService.pointsFor(booking));
        Review review = booking.getId() == null ? null : reviewRepository.findFirstByBookingIdOrderByCreatedAtDesc(booking.getId()).orElse(null);
        response.put("reviewId", review == null ? 0 : review.getId());
        response.put("reviewRating", review == null || review.getRating() == null ? 0 : review.getRating());
        response.put("reviewComment", review == null || review.getComment() == null ? "" : review.getComment());
        response.put("createdAt", booking.getCreatedAt() == null ? "" : booking.getCreatedAt());
        return response;
    }

    private String statusGroup(Booking booking) {
        String status = normalizedStatus(booking);
        if (OVERDUE.equals(status)) return OVERDUE;
        if (RENTING.equals(status)) {
            LocalDate end = booking.getEndDate();
            if (end != null && !end.isBefore(LocalDate.now()) && !end.isAfter(LocalDate.now().plusDays(2))) return "DUE_SOON";
            return "ACTIVE";
        }
        if (PAYMENT_SUBMITTED.equals(status)) return PAYMENT_SUBMITTED;
        if (PENDING_PAYMENT.equals(status) || PAYMENT_REJECTED.equals(status) || READY_TO_PICKUP.equals(status)) return status;
        if (RETURN_REQUESTED.equals(status)) return RETURN_REQUESTED;
        return "HISTORY";
    }

    private String statusLabel(Booking booking) {
        return switch (statusGroup(booking)) {
            case OVERDUE -> "เกินกำหนด";
            case "DUE_SOON" -> "ใกล้ครบกำหนด";
            case "ACTIVE" -> "กำลังเช่า";
            case PENDING_PAYMENT -> "รอชำระเงิน";
            case PAYMENT_SUBMITTED -> "รอตรวจสอบชำระเงิน";
            case PAYMENT_REJECTED -> "ชำระเงินไม่ผ่าน";
            case READY_TO_PICKUP -> "พร้อมรับอุปกรณ์";
            case RETURN_REQUESTED -> "รอตรวจรับคืน";
            default -> {
                String status = normalizedStatus(booking);
                if (COMPLETED.equals(status) || RETURNED.equals(status)) yield "เสร็จสิ้น";
                if (CANCELLED.equals(status)) yield "ยกเลิก";
                yield status;
            }
        };
    }

    private String normalizedStatus(Booking booking) {
        String status = booking.getStatus() == null ? PENDING_PAYMENT : booking.getStatus().toUpperCase();
        if ("PAID".equals(status) || "ACTIVE".equals(status)) return RENTING;
        if (RENTING.equals(status) && booking.getEndDate() != null && booking.getEndDate().isBefore(LocalDate.now())) return OVERDUE;
        return status;
    }

    private String text(Map<String, Object> body, String key, String fallback) {
        if (body == null || body.get(key) == null) return fallback;
        return String.valueOf(body.get(key)).trim();
    }

    private boolean isOwner(User user, Booking booking) {
        return user != null && booking != null && booking.getUser() != null && user.getId().equals(booking.getUser().getId());
    }

    private boolean isStaffOrAdmin(User user) {
        return user != null && (user.getRole() == UserRole.STAFF || user.getRole() == UserRole.ADMIN);
    }

    private boolean isFinalStatus(String status) {
        String value = status == null ? "" : status.toUpperCase();
        return COMPLETED.equals(value) || RETURNED.equals(value) || CANCELLED.equals(value);
    }

    private ResponseEntity<Map<String, String>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "กรุณาเข้าสู่ระบบก่อน"));
    }

    private ResponseEntity<Map<String, String>> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }

    private ResponseEntity<Map<String, String>> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message));
    }

    private ResponseEntity<Map<String, String>> notFound(String message) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", message));
    }
}
