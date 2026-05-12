package com.camppa.service;

import com.camppa.entity.User;
import com.camppa.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@DisplayName("UserService Tests")
class UserServiceTest {

    private UserService userService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Should encode password when saving user")
    void testSaveUserEncodesPassword() {
        // Arrange
        User user = new User(null, "user1", "plainPassword", "user@test.com", "123456", null, 0, "Silver");
        String encodedPassword = "encodedPassword123";
        
        when(passwordEncoder.encode("plainPassword")).thenReturn(encodedPassword);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        userService.saveUser(user);

        // Assert
        verify(passwordEncoder, times(1)).encode("plainPassword");
        assertEquals(encodedPassword, user.getPassword());
    }

    @Test
    @DisplayName("Should save user to repository after encoding password")
    void testSaveUserSavesToRepository() {
        // Arrange
        User user = new User(null, "user1", "plainPassword", "user@test.com", "123456", null, 0, "Silver");
        String encodedPassword = "encodedPassword123";
        
        when(passwordEncoder.encode(anyString())).thenReturn(encodedPassword);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        userService.saveUser(user);

        // Assert
        verify(userRepository, times(1)).save(user);
    }

    @Test
    @DisplayName("Should return saved user from repository")
    void testSaveUserReturnsRepositoryResult() {
        // Arrange
        User user = new User(null, "user1", "plainPassword", "user@test.com", "123456", null, 0, "Silver");
        User savedUser = new User(1L, "user1", "encodedPassword123", "user@test.com", "123456", null, 0, "Silver");
        
        when(passwordEncoder.encode(anyString())).thenReturn("encodedPassword123");
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        // Act
        User result = userService.saveUser(user);

        // Assert
        assertEquals(1L, result.getId());
        assertEquals("user1", result.getUsername());
        assertNotNull(result.getId());
    }

    @Test
    @DisplayName("Should register user by calling saveUser")
    void testRegisterCallsSaveUser() {
        // Arrange
        User user = new User(null, "user1", "plainPassword", "user@test.com", "123456", null, 0, "Silver");
        String encodedPassword = "encodedPassword123";
        
        when(passwordEncoder.encode(anyString())).thenReturn(encodedPassword);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        User result = userService.register(user);

        // Assert
        verify(passwordEncoder, times(1)).encode("plainPassword");
        verify(userRepository, times(1)).save(user);
        assertNotNull(result);
    }

    @Test
    @DisplayName("Should handle user with empty password")
    void testSaveUserWithEmptyPassword() {
        // Arrange
        User user = new User(null, "user1", "", "user@test.com", "123456", null, 0, "Silver");
        
        when(passwordEncoder.encode("")).thenReturn("encodedEmpty");
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        userService.saveUser(user);

        // Assert
        verify(passwordEncoder, times(1)).encode("");
        verify(userRepository, times(1)).save(user);
    }

    @Test
    @DisplayName("Should preserve user attributes other than password")
    void testSaveUserPreservesUserAttributes() {
        // Arrange
        User user = new User(null, "testuser", "password", "test@example.com", "0123456789", null, 100, "Gold");
        
        when(passwordEncoder.encode("password")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        User result = userService.saveUser(user);

        // Assert
        assertEquals("testuser", result.getUsername());
        assertEquals("test@example.com", result.getEmail());
        assertEquals("0123456789", result.getPhone());
        assertEquals(100, result.getPoints());
        assertEquals("Gold", result.getMembershipLevel());
    }

    @Test
    @DisplayName("Should handle special characters in password")
    void testSaveUserHandlesSpecialCharactersInPassword() {
        // Arrange
        String specialPassword = "p@$$w0rd!#%&*";
        User user = new User(null, "user1", specialPassword, "user@test.com", "123456", null, 0, "Silver");
        
        when(passwordEncoder.encode(specialPassword)).thenReturn("encodedSpecial");
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        userService.saveUser(user);

        // Assert
        verify(passwordEncoder, times(1)).encode(specialPassword);
    }

    @Test
    @DisplayName("Should handle long passwords")
    void testSaveUserHandlesLongPassword() {
        // Arrange
        String longPassword = "a".repeat(100);
        User user = new User(null, "user1", longPassword, "user@test.com", "123456", null, 0, "Silver");
        
        when(passwordEncoder.encode(longPassword)).thenReturn("encodedLong");
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        userService.saveUser(user);

        // Assert
        verify(passwordEncoder, times(1)).encode(longPassword);
        verify(userRepository, times(1)).save(user);
    }

    @Test
    @DisplayName("Register method should return saved user")
    void testRegisterReturnsSavedUser() {
        // Arrange
        User user = new User(null, "user1", "password", "user@test.com", "123456", null, 0, "Silver");
        User savedUser = new User(1L, "user1", "encoded", "user@test.com", "123456", null, 0, "Silver");
        
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        // Act
        User result = userService.register(user);

        // Assert
        assertEquals(1L, result.getId());
        assertEquals("user1", result.getUsername());
    }
}
