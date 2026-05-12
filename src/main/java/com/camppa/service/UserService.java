package com.camppa.service;

import com.camppa.entity.User;
import com.camppa.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/*
 * USER SERVICE
 *
 * เชื่อมต่อกับ:
 * AuthController / UserController -> UserService -> UserRepository -> users table
 *
 * หน้าที่หลัก:
 * - สมัครสมาชิกและเข้ารหัส password
 * - login โดยตรวจ username/password
 * - สร้าง session token หลัง login
 * - ตรวจ token จาก Authorization header ก่อนให้เข้าถึงข้อมูลส่วนตัว
 */
@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Map<String, Long> sessions = new ConcurrentHashMap<>();

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User saveUser(User user) {
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        return userRepository.save(user);
    }

    public User register(User user) {
        return saveUser(user);
    }

    public User updateUser(User user) {
        return userRepository.save(user);
    }

    public boolean changePassword(User user, String currentPassword, String newPassword) {
        if (user == null || currentPassword == null || newPassword == null) {
            return false;
        }
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            return false;
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        return true;
    }

    public Optional<User> authenticate(String username, String password) {
        if (username == null || password == null) {
            return Optional.empty();
        }
        return userRepository.findByUsername(username)
            .filter(user -> passwordEncoder.matches(password, user.getPassword()));
    }

    public String createSession(User user) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, user.getId());
        return token;
    }

    public Optional<User> validateToken(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            return Optional.empty();
        }
        String token = authorizationHeader.replaceFirst("(?i)^Bearer\\s+", "").trim();
        Long userId = sessions.get(token);
        if (userId == null) {
            return Optional.empty();
        }
        return userRepository.findById(userId);
    }
}
