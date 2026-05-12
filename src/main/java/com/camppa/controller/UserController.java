package com.camppa.controller;

import com.camppa.entity.User;
import com.camppa.service.ActivityLogService;
import com.camppa.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/*
 * USER PROFILE API
 *
 * เชื่อมต่อกับ:
 * Frontend profile form -> UserController -> UserService -> UserRepository -> users table
 *
 * หน้าที่หลัก:
 * - GET /api/users/me ใช้ดึงข้อมูลโปรไฟล์ของผู้ใช้ที่ login อยู่
 * - PUT /api/users/me ใช้แก้ไขข้อมูลโปรไฟล์
 * - หลังบันทึกสำเร็จจะเรียก ActivityLogService เพื่อเก็บประวัติว่า user แก้ไขโปรไฟล์
 */
@RestController
@RequestMapping("/api/users")
public class UserController {
    private static final Pattern PHONE = Pattern.compile("^[0-9+\\-\\s]{9,20}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserService userService;
    private final ActivityLogService activityLogService;

    public UserController(UserService userService, ActivityLogService activityLogService) {
        this.userService = userService;
        this.activityLogService = activityLogService;
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return userService.validateToken(authorization)
                .map(user -> ResponseEntity.ok((Object) publicProfile(user)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Login required")));
    }

    @PutMapping("/me")
    public ResponseEntity<?> updateMe(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody Map<String, Object> body) {
        var user = userService.validateToken(authorization);
        if (user.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Login required"));
        }
        return updateProfile(user.get(), body);
    }

    private ResponseEntity<?> updateProfile(User user, Map<String, Object> body) {
        String fullName = text(body.get("fullName"));
        String firstName = text(body.get("firstName"));
        String lastName = text(body.get("lastName"));
        if (fullName.isBlank()) {
            fullName = (firstName + " " + lastName).trim();
        }
        String nickname = text(body.get("nickname"));
        String email = text(body.get("email"));
        String phone = text(body.get("phone"));
        String birthday = text(body.get("birthday"));
        String gender = text(body.get("gender"));
        String address = text(body.get("address"));
        String emergencyName = text(body.get("emergencyContactName"));
        String emergencyRelation = text(body.get("emergencyContactRelation"));
        String emergencyPhone = text(body.get("emergencyContactPhone"));

        if (fullName.isBlank()) return bad("กรุณากรอกชื่อ");
        if (nickname.isBlank()) return bad("กรุณากรอกชื่อที่ต้องการให้เรียก");
        if (!email.isBlank() && !EMAIL.matcher(email).matches()) return bad("รูปแบบอีเมลไม่ถูกต้อง");
        if (!phone.isBlank() && !PHONE.matcher(phone).matches()) return bad("รูปแบบเบอร์โทรศัพท์ไม่ถูกต้อง");
        if (!emergencyPhone.isBlank() && !PHONE.matcher(emergencyPhone).matches()) return bad("รูปแบบเบอร์ผู้ติดต่อฉุกเฉินไม่ถูกต้อง");

        LocalDate parsedBirthday = null;
        if (!birthday.isBlank()) {
            try {
                parsedBirthday = LocalDate.parse(birthday);
                if (parsedBirthday.isAfter(LocalDate.now())) return bad("วันเกิดต้องไม่เป็นวันที่ในอนาคต");
            } catch (Exception exception) {
                return bad("รูปแบบวันเกิดไม่ถูกต้อง");
            }
        }

        user.setFullName(fullName);
        user.setNickname(nickname);
        user.setEmail(email);
        user.setPhone(phone);
        user.setBirthday(parsedBirthday);
        user.setGender(gender);
        user.setAddress(address);
        user.setEmergencyContactName(emergencyName);
        user.setEmergencyContactRelation(emergencyRelation);
        user.setEmergencyContactPhone(emergencyPhone);

        User saved = userService.updateUser(user);
        activityLogService.record(saved, "UPDATE_PROFILE", "USER", saved.getId(), "Customer updated profile information");
        return ResponseEntity.ok(Map.of("message", "บันทึกข้อมูลเรียบร้อย", "user", publicProfile(saved)));
    }

    private ResponseEntity<Map<String, String>> bad(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private String text(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private Map<String, Object> publicProfile(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("username", user.getUsername());
        String fullName = user.getFullName() == null ? "" : user.getFullName();
        String[] nameParts = fullName.split("\\s+", 2);
        map.put("fullName", fullName);
        map.put("firstName", nameParts.length > 0 ? nameParts[0] : "");
        map.put("lastName", nameParts.length > 1 ? nameParts[1] : "");
        map.put("nickname", user.getNickname() == null ? "" : user.getNickname());
        map.put("email", user.getEmail() == null ? "" : user.getEmail());
        map.put("phone", user.getPhone() == null ? "" : user.getPhone());
        map.put("birthday", user.getBirthday() == null ? "" : user.getBirthday().toString());
        map.put("gender", user.getGender() == null ? "" : user.getGender());
        map.put("address", user.getAddress() == null ? "" : user.getAddress());
        map.put("emergencyContactName", user.getEmergencyContactName() == null ? "" : user.getEmergencyContactName());
        map.put("emergencyContactRelation", user.getEmergencyContactRelation() == null ? "" : user.getEmergencyContactRelation());
        map.put("emergencyContactPhone", user.getEmergencyContactPhone() == null ? "" : user.getEmergencyContactPhone());
        map.put("points", user.getPoints() == null ? 0 : user.getPoints());
        map.put("membershipLevel", user.getMembershipLevel() == null ? "Silver" : user.getMembershipLevel());
        return map;
    }
}
