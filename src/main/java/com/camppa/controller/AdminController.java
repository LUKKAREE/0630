package com.camppa.controller;

import com.camppa.entity.Booking;
import com.camppa.entity.Equipment;
import com.camppa.entity.Permission;
import com.camppa.entity.User;
import com.camppa.entity.UserRole;
import com.camppa.repository.BookingRepository;
import com.camppa.repository.EquipmentRepository;
import com.camppa.repository.UserRepository;
import com.camppa.service.AuthorizationService;
import com.camppa.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final BookingRepository bookingRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final AuthorizationService authorizationService;

    public AdminController(
            BookingRepository bookingRepository,
            EquipmentRepository equipmentRepository,
            UserRepository userRepository,
            UserService userService,
            AuthorizationService authorizationService) {
        this.bookingRepository = bookingRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.userService = userService;
        this.authorizationService = authorizationService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<?> dashboard(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (require(authorization, Permission.VIEW_OPERATIONS).isEmpty()) return forbidden("Operation permission required");

        LocalDate today = LocalDate.now();
        List<Booking> bookings = bookingRepository.findAll();
        long todayBookings = bookings.stream()
                .filter(booking -> !isCancelled(booking))
                .count();
        long sendToday = bookings.stream()
                .filter(booking -> today.equals(booking.getStartDate()) && isReadyToPickup(booking))
                .count();
        long returnToday = bookings.stream()
                .filter(booking -> today.equals(booking.getEndDate()) && isActive(booking))
                .count();
        long overdue = bookings.stream()
                .filter(booking -> booking.getEndDate() != null && booking.getEndDate().isBefore(today) && isActive(booking))
                .count();

        return ResponseEntity.ok(Map.of(
                "todayBookings", todayBookings,
                "sendToday", sendToday,
                "returnToday", returnToday,
                "overdue", overdue
        ));
    }

    @GetMapping("/queue/today")
    public ResponseEntity<?> queueToday(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (require(authorization, Permission.MANAGE_BOOKINGS).isEmpty()) return forbidden("Booking permission required");
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> result = bookingRepository.findAll().stream()
                .filter(booking -> today.equals(booking.getStartDate()) || today.equals(booking.getEndDate()))
                .sorted(Comparator.comparing(Booking::getStartDate, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::toBookingMap)
                .toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/queue/upcoming")
    public ResponseEntity<?> queueUpcoming(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (require(authorization, Permission.MANAGE_BOOKINGS).isEmpty()) return forbidden("Booking permission required");
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        List<Map<String, Object>> result = bookingRepository.findAll().stream()
                .filter(booking -> booking.getStartDate() != null && !booking.getStartDate().isBefore(tomorrow) && isOperational(booking))
                .sorted(Comparator.comparing(Booking::getStartDate))
                .map(this::toBookingMap)
                .toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/queue/overdue")
    public ResponseEntity<?> queueOverdue(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (require(authorization, Permission.MANAGE_BOOKINGS).isEmpty()) return forbidden("Booking permission required");
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> result = bookingRepository.findAll().stream()
                .filter(booking -> booking.getEndDate() != null && booking.getEndDate().isBefore(today) && isActive(booking))
                .sorted(Comparator.comparing(Booking::getEndDate))
                .map(this::toBookingMap)
                .toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/stock")
    public ResponseEntity<?> stock(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (require(authorization, Permission.VIEW_OPERATIONS).isEmpty()) return forbidden("Operation permission required");
        return ResponseEntity.ok(equipmentRepository.findAll());
    }

    @PostMapping("/stock")
    public ResponseEntity<?> addStock(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody Equipment equipment) {
        if (require(authorization, Permission.MANAGE_INVENTORY).isEmpty()) return forbidden("Inventory admin permission required");
        sanitizeEquipment(equipment);
        return ResponseEntity.status(HttpStatus.CREATED).body(equipmentRepository.save(equipment));
    }

    @PutMapping("/stock/{id}")
    public ResponseEntity<?> updateStock(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id,
            @RequestBody Equipment update) {
        if (require(authorization, Permission.MANAGE_INVENTORY).isEmpty()) return forbidden("Inventory admin permission required");
        return equipmentRepository.findById(id)
                .map(existing -> {
                    if (update.getName() != null) existing.setName(update.getName());
                    if (update.getCategory() != null) existing.setCategory(update.getCategory());
                    if (update.getPricePerDay() != null) existing.setPricePerDay(Math.max(0, update.getPricePerDay()));
                    if (update.getStock() != null) existing.setStock(Math.max(0, update.getStock()));
                    if (update.getImageUrl() != null) existing.setImageUrl(update.getImageUrl());
                    if (update.getDescription() != null) existing.setDescription(update.getDescription());
                    if (update.getFeatured() != null) existing.setFeatured(update.getFeatured());
                    return ResponseEntity.ok((Object) equipmentRepository.save(existing));
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Equipment not found")));
    }

    @PostMapping("/stock/images")
    public ResponseEntity<?> uploadStockImage(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam("file") MultipartFile file) {
        if (require(authorization, Permission.MANAGE_INVENTORY).isEmpty()) return forbidden("Inventory admin permission required");
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Image file is required"));
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        if (!contentType.startsWith("image/")) {
            return ResponseEntity.badRequest().body(Map.of("message", "Only image files are allowed"));
        }
        try {
            String extension = extensionFor(file.getOriginalFilename(), contentType);
            String filename = UUID.randomUUID() + extension;
            Path uploadDir = Path.of("uploads", "products").toAbsolutePath().normalize();
            Files.createDirectories(uploadDir);
            Path destination = uploadDir.resolve(filename).normalize();
            file.transferTo(destination);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("imageUrl", "/uploads/products/" + filename));
        } catch (IOException exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "Cannot save image file"));
        }
    }

    @DeleteMapping("/stock/{id}")
    public ResponseEntity<?> deleteStock(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        if (require(authorization, Permission.MANAGE_INVENTORY).isEmpty()) return forbidden("Inventory admin permission required");
        if (!equipmentRepository.existsById(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Equipment not found"));
        }
        equipmentRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Deleted"));
    }

    @GetMapping("/customers")
    public ResponseEntity<?> customers(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (require(authorization, Permission.VIEW_CUSTOMERS).isEmpty()) return forbidden("Customer permission required");
        List<Map<String, Object>> result = userRepository.findAll().stream()
                .map(this::toCustomerMap)
                .toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/customers/{userId}/bookings")
    public ResponseEntity<?> customerBookings(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long userId) {
        if (require(authorization, Permission.VIEW_CUSTOMERS).isEmpty()) return forbidden("Customer permission required");
        return ResponseEntity.ok(bookingRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::toBookingMap).toList());
    }

    @GetMapping("/revenue/summary")
    public ResponseEntity<?> revenueSummary(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (require(authorization, Permission.VIEW_REPORTS).isEmpty()) return forbidden("Admin report permission required");
        List<Booking> bookings = bookingRepository.findAll();
        LocalDate now = LocalDate.now();
        double totalRevenue = bookings.stream()
                .filter(this::isRevenue)
                .mapToDouble(this::bookingTotal)
                .sum();
        double thisMonth = bookings.stream()
                .filter(booking -> isRevenue(booking) && booking.getStartDate() != null)
                .filter(booking -> booking.getStartDate().getYear() == now.getYear() && booking.getStartDate().getMonth() == now.getMonth())
                .mapToDouble(this::bookingTotal)
                .sum();
        long totalBookings = bookings.stream().filter(this::isRevenue).count();
        long activeBookings = bookings.stream().filter(this::isActive).count();

        return ResponseEntity.ok(Map.of(
                "totalRevenue", totalRevenue,
                "thisMonth", thisMonth,
                "totalBookings", totalBookings,
                "activeBookings", activeBookings
        ));
    }

    @GetMapping("/revenue/monthly")
    public ResponseEntity<?> revenueMonthly(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (require(authorization, Permission.VIEW_REPORTS).isEmpty()) return forbidden("Admin report permission required");
        int year = LocalDate.now().getYear();
        Map<Integer, Double> monthly = new TreeMap<>();
        for (int month = 1; month <= 12; month++) monthly.put(month, 0.0);

        bookingRepository.findAll().stream()
                .filter(booking -> isRevenue(booking) && booking.getStartDate() != null && booking.getStartDate().getYear() == year)
                .forEach(booking -> monthly.merge(booking.getStartDate().getMonthValue(), bookingTotal(booking), Double::sum));

        List<Map<String, Object>> result = monthly.entrySet().stream()
                .map(entry -> Map.<String, Object>of("month", entry.getKey(), "revenue", entry.getValue()))
                .toList();
        return ResponseEntity.ok(result);
    }

    @PostMapping("/bookings")
    public ResponseEntity<?> createBooking(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody Map<String, Object> body) {
        if (require(authorization, Permission.MANAGE_BOOKINGS).isEmpty()) return forbidden("Booking permission required");
        try {
            Long userId = Long.valueOf(String.valueOf(body.get("userId")));
            Long equipmentId = Long.valueOf(String.valueOf(body.get("equipmentId")));
            int quantity = body.get("quantity") == null ? 1 : Integer.parseInt(String.valueOf(body.get("quantity")));
            LocalDate startDate = LocalDate.parse(String.valueOf(body.get("startDate")));
            LocalDate endDate = LocalDate.parse(String.valueOf(body.get("endDate")));

            if (quantity < 1) return ResponseEntity.badRequest().body(Map.of("message", "Quantity must be at least 1"));
            if (endDate.isBefore(startDate)) return ResponseEntity.badRequest().body(Map.of("message", "End date must not be before start date"));

            User user = userRepository.findById(userId).orElseThrow();
            Equipment equipment = equipmentRepository.findById(equipmentId).orElseThrow();
            int stock = equipment.getStock() == null ? 0 : equipment.getStock();
            if (quantity > stock) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Not enough stock", "stock", stock));
            }

            Booking booking = new Booking();
            booking.setUser(user);
            booking.setEquipment(equipment);
            booking.setStartDate(startDate);
            booking.setEndDate(endDate);
            booking.setQuantity(quantity);
            booking.setTotalPrice(priceFor(equipment, quantity, startDate, endDate));
            booking.setStatus("PENDING_PAYMENT");

            equipment.setStock(stock - quantity);
            equipmentRepository.save(equipment);
            Booking saved = bookingRepository.save(booking);
            return ResponseEntity.status(HttpStatus.CREATED).body(toBookingMap(saved));
        } catch (Exception exception) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid booking request"));
        }
    }

    @GetMapping("/notifications")
    public ResponseEntity<?> notifications(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (require(authorization, Permission.VIEW_OPERATIONS).isEmpty()) return forbidden("Operation permission required");
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> result = new ArrayList<>();

        bookingRepository.findAll().stream()
                .filter(booking -> booking.getEndDate() != null && booking.getEndDate().isBefore(today) && isActive(booking))
                .forEach(booking -> result.add(Map.of(
                        "type", "overdue",
                        "message", "Overdue return: " + displayName(booking.getUser()) + " - " + equipmentName(booking.getEquipment()),
                        "date", booking.getEndDate().toString()
                )));
        equipmentRepository.findAll().stream()
                .filter(equipment -> equipment.getStock() != null && equipment.getStock() <= 2)
                .forEach(equipment -> result.add(Map.of(
                        "type", "lowstock",
                        "message", "Low stock: " + equipment.getName() + " has " + equipment.getStock() + " left",
                        "date", today.toString()
                )));

        return ResponseEntity.ok(result);
    }

    @PatchMapping("/users/{userId}/role")
    public ResponseEntity<?> updateRole(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long userId,
            @RequestBody Map<String, String> body) {
        if (require(authorization, Permission.MANAGE_USERS).isEmpty()) return forbidden("Admin user permission required");
        return userRepository.findById(userId)
                .map(user -> {
                    try {
                        user.setRole(UserRole.valueOf(body.getOrDefault("role", "USER").toUpperCase()));
                        userRepository.save(user);
                        return ResponseEntity.ok((Object) toCustomerMap(user));
                    } catch (IllegalArgumentException exception) {
                        return ResponseEntity.badRequest().body((Object) Map.of("message", "Invalid role"));
                    }
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "User not found")));
    }

    private Optional<User> require(String authorization, Permission permission) {
        return authorizationService.require(authorization, permission);
    }

    private ResponseEntity<Map<String, String>> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }

    private void sanitizeEquipment(Equipment equipment) {
        if (equipment.getPricePerDay() == null || equipment.getPricePerDay() < 0) equipment.setPricePerDay(0.0);
        if (equipment.getStock() == null || equipment.getStock() < 0) equipment.setStock(0);
        equipment.setImageUrl(equipment.getImageUrl());
        if (equipment.getFeatured() == null) equipment.setFeatured(false);
    }

    private String extensionFor(String originalFilename, String contentType) {
        String name = originalFilename == null ? "" : originalFilename.toLowerCase();
        int dot = name.lastIndexOf('.');
        if (dot >= 0) {
            String ext = name.substring(dot);
            if (ext.matches("\\.(png|jpe?g|gif|webp)")) return ext;
        }
        if (contentType.contains("png")) return ".png";
        if (contentType.contains("gif")) return ".gif";
        if (contentType.contains("webp")) return ".webp";
        return ".jpg";
    }

    private boolean isActive(Booking booking) {
        String status = normalizedStatus(booking);
        return "RENTING".equals(status) || "OVERDUE".equals(status);
    }

    private boolean isOperational(Booking booking) {
        String status = normalizedStatus(booking);
        return "PAYMENT_SUBMITTED".equals(status)
                || "READY_TO_PICKUP".equals(status)
                || "RENTING".equals(status)
                || "OVERDUE".equals(status)
                || "RETURN_REQUESTED".equals(status);
    }

    private boolean isReadyToPickup(Booking booking) {
        return "READY_TO_PICKUP".equals(normalizedStatus(booking));
    }

    private boolean isRevenue(Booking booking) {
        String status = normalizedStatus(booking);
        return "READY_TO_PICKUP".equals(status)
                || "RENTING".equals(status)
                || "OVERDUE".equals(status)
                || "RETURN_REQUESTED".equals(status)
                || "COMPLETED".equals(status)
                || "RETURNED".equals(status);
    }

    private boolean isCancelled(Booking booking) {
        return "CANCELLED".equals(normalizedStatus(booking));
    }

    private String normalizedStatus(Booking booking) {
        String status = booking == null || booking.getStatus() == null ? "PENDING_PAYMENT" : booking.getStatus().toUpperCase();
        if ("PAID".equals(status) || "ACTIVE".equals(status)) return "RENTING";
        if ("RENTING".equals(status) && booking.getEndDate() != null && booking.getEndDate().isBefore(LocalDate.now())) return "OVERDUE";
        return status;
    }

    private double bookingTotal(Booking booking) {
        return booking.getTotalPrice() == null ? 0.0 : booking.getTotalPrice();
    }

    private double priceFor(Equipment equipment, int quantity, LocalDate startDate, LocalDate endDate) {
        long days = ChronoUnit.DAYS.between(startDate, endDate);
        if (days < 1) days = 1;
        double price = equipment.getPricePerDay() == null ? 0.0 : equipment.getPricePerDay();
        return price * quantity * days;
    }

    private Map<String, Object> toCustomerMap(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("username", user.getUsername());
        map.put("fullName", user.getFullName() == null ? "" : user.getFullName());
        map.put("nickname", user.getNickname() == null ? "" : user.getNickname());
        map.put("email", user.getEmail() == null ? "" : user.getEmail());
        map.put("phone", user.getPhone() == null ? "" : user.getPhone());
        map.put("address", user.getAddress() == null ? "" : user.getAddress());
        map.put("profileImage", user.getProfileImage() == null ? "" : user.getProfileImage());
        map.put("points", user.getPoints() == null ? 0 : user.getPoints());
        map.put("membershipLevel", user.getMembershipLevel() == null ? "Silver" : user.getMembershipLevel());
        map.put("role", user.getRole() == null ? UserRole.USER.name() : user.getRole().name());
        return map;
    }

    private Map<String, Object> toBookingMap(Booking booking) {
        Equipment equipment = booking.getEquipment();
        User user = booking.getUser();
        long days = 1;
        if (booking.getStartDate() != null && booking.getEndDate() != null) {
            days = ChronoUnit.DAYS.between(booking.getStartDate(), booking.getEndDate());
            if (days < 1) days = 1;
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", booking.getId());
        map.put("bookingNo", "#BK-" + String.format("%04d", booking.getId() == null ? 0 : booking.getId()));
        map.put("userId", user == null ? 0 : user.getId());
        map.put("username", displayName(user));
        map.put("equipmentId", equipment == null ? 0 : equipment.getId());
        map.put("equipmentName", equipmentName(equipment));
        map.put("imageUrl", equipment == null || equipment.getImageUrl() == null ? "/icon/TENT.jpg" : equipment.getImageUrl());
        map.put("startDate", booking.getStartDate());
        map.put("endDate", booking.getEndDate());
        map.put("days", days);
        map.put("quantity", booking.getQuantity() == null ? 1 : booking.getQuantity());
        map.put("totalPrice", bookingTotal(booking));
        map.put("status", normalizedStatus(booking));
        map.put("statusGroup", statusGroup(booking));
        map.put("paymentMethod", booking.getPaymentMethod() == null ? "" : booking.getPaymentMethod());
        map.put("bankType", booking.getBankType() == null ? "" : booking.getBankType());
        map.put("paymentReference", booking.getPaymentReference() == null ? "" : booking.getPaymentReference());
        map.put("paymentProof", booking.getPaymentProof() == null ? "" : booking.getPaymentProof());
        map.put("paymentSubmittedAt", booking.getPaymentSubmittedAt() == null ? "" : booking.getPaymentSubmittedAt());
        map.put("paidAt", booking.getPaidAt() == null ? "" : booking.getPaidAt());
        map.put("paymentRejectedAt", booking.getPaymentRejectedAt() == null ? "" : booking.getPaymentRejectedAt());
        map.put("pickedUpAt", booking.getPickedUpAt() == null ? "" : booking.getPickedUpAt());
        map.put("returnRequestedAt", booking.getReturnRequestedAt() == null ? "" : booking.getReturnRequestedAt());
        map.put("returnedAt", booking.getReturnedAt() == null ? "" : booking.getReturnedAt());
        map.put("cancelledAt", booking.getCancelledAt() == null ? "" : booking.getCancelledAt());
        map.put("createdAt", booking.getCreatedAt() == null ? "" : booking.getCreatedAt());
        map.put("overdue", booking.getEndDate() != null && booking.getEndDate().isBefore(LocalDate.now()) && isActive(booking));
        return map;
    }

    private String statusGroup(Booking booking) {
        String status = normalizedStatus(booking);
        if ("RENTING".equals(status)) {
            LocalDate end = booking.getEndDate();
            if (end != null && !end.isBefore(LocalDate.now()) && !end.isAfter(LocalDate.now().plusDays(2))) return "DUE_SOON";
            return "ACTIVE";
        }
        return status;
    }

    private String displayName(User user) {
        return user == null || user.getUsername() == null ? "" : user.getUsername();
    }

    private String equipmentName(Equipment equipment) {
        return equipment == null || equipment.getName() == null ? "" : equipment.getName();
    }
}
