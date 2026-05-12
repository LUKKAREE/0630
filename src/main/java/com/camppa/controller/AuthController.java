package com.camppa.controller;
import com.camppa.dto.LoginRequest;
import com.camppa.entity.User;
import com.camppa.entity.UserRole;
import com.camppa.service.UserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController @RequestMapping("/api")
public class AuthController {
    private final UserService userService;
    public AuthController(UserService userService) { this.userService = userService; }

    @PostMapping("/register")
    public String register(@RequestBody User user) {
        user.setId(null);
        user.setRole(UserRole.USER);
        user.setPoints(0);
        if (user.getMembershipLevel() == null || user.getMembershipLevel().isBlank()) {
            user.setMembershipLevel("Silver");
        }
        userService.register(user);
        return "สมัครสมาชิกสำเร็จ!";
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest request) {
        return userService.authenticate(request.getUsername(), request.getPassword())
            .map(user -> ResponseEntity.ok(Map.<String, Object>of(
                "token", userService.createSession(user),
                "user", publicUser(user),
                "message", "เข้าสู่ระบบสำเร็จ"
            )))
            .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.<String, Object>of(
                "message", "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง"
            )));
    }

    @PostMapping("/auth/validate")
    public ResponseEntity<Map<String, Object>> validate(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return userService.validateToken(authorization)
            .map(user -> ResponseEntity.ok(Map.<String, Object>of(
                "valid", true,
                "user", publicUser(user),
                "username", user.getUsername(),
                "role", user.getRole() == null ? "USER" : user.getRole().name()
            )))
            .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.<String, Object>of(
                "valid", false,
                "message", "Session หมดอายุ กรุณาเข้าสู่ระบบใหม่"
            )));
    }

    @GetMapping("/users/{userId}/profile")
    public ResponseEntity<?> getProfile(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("userId") Long userId) {
        return userService.validateToken(authorization)
            .filter(user -> user.getId().equals(userId))
            .map(user -> ResponseEntity.ok(publicUser(user)))
            .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "กรุณาเข้าสู่ระบบก่อนดูข้อมูลส่วนตัว")));
    }

    @PutMapping("/users/{userId}/profile")
    public ResponseEntity<?> updateProfile(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("userId") Long userId,
            @RequestBody Map<String, Object> body) {
        return userService.validateToken(authorization)
            .filter(user -> user.getId().equals(userId))
            .map(user -> {
                if (body.containsKey("fullName")) user.setFullName(text(body.get("fullName")));
                if (body.containsKey("nickname")) user.setNickname(text(body.get("nickname")));
                if (body.containsKey("email")) user.setEmail(text(body.get("email")));
                if (body.containsKey("phone")) user.setPhone(text(body.get("phone")));
                if (body.containsKey("gender")) user.setGender(text(body.get("gender")));
                if (body.containsKey("address")) user.setAddress(text(body.get("address")));
                if (body.containsKey("profileImage")) user.setProfileImage(text(body.get("profileImage")));
                if (body.containsKey("emergencyContactName")) user.setEmergencyContactName(text(body.get("emergencyContactName")));
                if (body.containsKey("emergencyContactRelation")) user.setEmergencyContactRelation(text(body.get("emergencyContactRelation")));
                if (body.containsKey("emergencyContactPhone")) user.setEmergencyContactPhone(text(body.get("emergencyContactPhone")));
                if (body.containsKey("birthday")) {
                    String birthday = text(body.get("birthday"));
                    user.setBirthday(birthday.isBlank() ? null : LocalDate.parse(birthday));
                }
                userService.updateUser(user);
                return ResponseEntity.ok(Map.of(
                    "message", "บันทึกข้อมูลส่วนตัวเรียบร้อยแล้ว",
                    "user", publicUser(user)
                ));
            })
            .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "กรุณาเข้าสู่ระบบก่อนบันทึกข้อมูลส่วนตัว")));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleDuplicateUser() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "ชื่อผู้ใช้นี้ถูกใช้แล้ว"));
    }

    @PutMapping("/users/{userId}/password")
    public ResponseEntity<?> changePassword(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("userId") Long userId,
            @RequestBody Map<String, Object> body) {
        return userService.validateToken(authorization)
            .filter(user -> user.getId().equals(userId))
            .map(user -> {
                String currentPassword = text(body.get("currentPassword"));
                String newPassword = text(body.get("newPassword"));
                if (currentPassword.isBlank()) {
                    return ResponseEntity.badRequest().body((Object) Map.of("message", "กรุณากรอกรหัสผ่านปัจจุบัน"));
                }
                if (newPassword.length() < 8) {
                    return ResponseEntity.badRequest().body((Object) Map.of("message", "รหัสผ่านใหม่ต้องมีอย่างน้อย 8 ตัวอักษร"));
                }
                if (!userService.changePassword(user, currentPassword, newPassword)) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body((Object) Map.of("message", "รหัสผ่านปัจจุบันไม่ถูกต้อง"));
                }
                return ResponseEntity.ok((Object) Map.of("message", "เปลี่ยนรหัสผ่านเรียบร้อยแล้ว"));
            })
            .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "กรุณาเข้าสู่ระบบก่อนเปลี่ยนรหัสผ่าน")));
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private Map<String, Object> publicUser(User user) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", user.getId());
        result.put("username", user.getUsername());
        result.put("fullName", user.getFullName() == null ? "" : user.getFullName());
        result.put("nickname", user.getNickname() == null ? "" : user.getNickname());
        result.put("email", user.getEmail() == null ? "" : user.getEmail());
        result.put("phone", user.getPhone() == null ? "" : user.getPhone());
        result.put("birthday", user.getBirthday() == null ? "" : user.getBirthday());
        result.put("gender", user.getGender() == null ? "" : user.getGender());
        result.put("address", user.getAddress() == null ? "" : user.getAddress());
        result.put("profileImage", user.getProfileImage() == null ? "" : user.getProfileImage());
        result.put("emergencyContactName", user.getEmergencyContactName() == null ? "" : user.getEmergencyContactName());
        result.put("emergencyContactRelation", user.getEmergencyContactRelation() == null ? "" : user.getEmergencyContactRelation());
        result.put("emergencyContactPhone", user.getEmergencyContactPhone() == null ? "" : user.getEmergencyContactPhone());
        result.put("points", user.getPoints() == null ? 0 : user.getPoints());
        result.put("membershipLevel", user.getMembershipLevel() == null ? "Silver" : user.getMembershipLevel());
        result.put("role", user.getRole() == null ? "USER" : user.getRole().name());
        return result;
    }
}
