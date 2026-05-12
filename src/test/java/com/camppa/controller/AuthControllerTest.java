package com.camppa.controller;

import com.camppa.entity.User;
import com.camppa.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("AuthController Tests")
class AuthControllerTest {

    private AuthController authController;

    @Mock
    private UserService userService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        authController = new AuthController(userService);
    }

    @Test
    @DisplayName("Should register user and return success message")
    void testRegisterReturnsSuccessMessage() {
        // Arrange
        User user = new User(null, "testuser", "password123", "test@example.com", "0123456789", null, 0, "Silver");
        when(userService.register(any(User.class))).thenReturn(user);

        // Act
        String result = authController.register(user);

        // Assert
        assertEquals("สมัครสมาชิกสำเร็จ!", result);
    }

    @Test
    @DisplayName("Should call UserService.register with provided user")
    void testRegisterCallsUserService() {
        // Arrange
        User user = new User(null, "testuser", "password123", "test@example.com", "0123456789", null, 0, "Silver");
        when(userService.register(any(User.class))).thenReturn(user);

        // Act
        authController.register(user);

        // Assert
        verify(userService, times(1)).register(user);
    }

    @Test
    @DisplayName("Should handle user registration with complete user details")
    void testRegisterWithCompleteUserDetails() {
        // Arrange
        User user = new User(null, "testuser", "password", "test@mail.com", "0987654321", null, 0, "Silver");
        User savedUser = new User(1L, "testuser", "encoded", "test@mail.com", "0987654321", null, 0, "Silver");
        when(userService.register(any(User.class))).thenReturn(savedUser);

        // Act
        String result = authController.register(user);

        // Assert
        assertNotNull(result);
        verify(userService, times(1)).register(user);
    }

    @Test
    @DisplayName("Should register user with minimal required fields")
    void testRegisterWithMinimalFields() {
        // Arrange
        User user = new User(null, "user", "pwd", null, null, null, 0, null);
        User savedUser = new User(1L, "user", "encoded", null, null, null, 0, null);
        when(userService.register(any(User.class))).thenReturn(savedUser);

        // Act
        String result = authController.register(user);

        // Assert
        assertEquals("สมัครสมาชิกสำเร็จ!", result);
        verify(userService, times(1)).register(user);
    }

    @Test
    @DisplayName("Should return Thai success message")
    void testRegisterReturnsTaiSuccessMessage() {
        // Arrange
        User user = new User(null, "user", "password", "email@test.com", "123", null, 0, "Silver");
        when(userService.register(any(User.class))).thenReturn(user);

        // Act
        String result = authController.register(user);

        // Assert
        assertTrue(result.contains("สมัครสมาชิก")); // Contains Thai text for "register"
        assertTrue(result.contains("สำเร็จ")); // Contains Thai text for "success"
    }

    @Test
    @DisplayName("Should handle registration multiple times")
    void testRegisterMultipleTimes() {
        // Arrange
        User user1 = new User(null, "user1", "pass1", "user1@test.com", "111", null, 0, "Silver");
        User user2 = new User(null, "user2", "pass2", "user2@test.com", "222", null, 0, "Silver");
        when(userService.register(any(User.class))).thenReturn(user1).thenReturn(user2);

        // Act
        String result1 = authController.register(user1);
        String result2 = authController.register(user2);

        // Assert
        assertEquals("สมัครสมาชิกสำเร็จ!", result1);
        assertEquals("สมัครสมาชิกสำเร็จ!", result2);
        verify(userService, times(2)).register(any(User.class));
    }

    @Test
    @DisplayName("Should handle user with special characters in username")
    void testRegisterWithSpecialCharactersInUsername() {
        // Arrange
        User user = new User(null, "user_2025-01", "password", "test@test.com", "123", null, 0, "Silver");
        when(userService.register(any(User.class))).thenReturn(user);

        // Act
        String result = authController.register(user);

        // Assert
        assertEquals("สมัครสมาชิกสำเร็จ!", result);
    }

    @Test
    @DisplayName("Should handle user with email containing special characters")
    void testRegisterWithSpecialCharactersInEmail() {
        // Arrange
        User user = new User(null, "user", "password", "user+tag@example.co.uk", "123", null, 0, "Silver");
        when(userService.register(any(User.class))).thenReturn(user);

        // Act
        String result = authController.register(user);

        // Assert
        assertEquals("สมัครสมาชิกสำเร็จ!", result);
    }
}
