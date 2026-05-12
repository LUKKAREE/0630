package com.camppa.config;
import com.camppa.entity.User;
import com.camppa.entity.UserRole;
import com.camppa.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements CommandLineRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        ensureAccount("admin", "admin123", "admin@camppa.local", "0000000000", UserRole.ADMIN);
        ensureAccount("staff", "staff123", "staff@camppa.local", "0000000001", UserRole.STAFF);
    }

    private void ensureAccount(String username, String password, String email, String phone, UserRole role) {
        User user = userRepository.findByUsername(username).orElseGet(User::new);
        if (user.getId() == null) {
            user.setUsername(username);
            user.setPassword(passwordEncoder.encode(password));
            user.setEmail(email);
            user.setPhone(phone);
            user.setPoints(0);
            user.setMembershipLevel("Silver");
        }
        user.setRole(role);
        userRepository.save(user);
    }
}
