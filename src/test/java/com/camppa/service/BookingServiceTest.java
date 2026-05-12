package com.camppa.service;

import com.camppa.entity.Booking;
import com.camppa.entity.Equipment;
import com.camppa.entity.User;
import com.camppa.repository.BookingRepository;
import com.camppa.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("BookingService Tests")
class BookingServiceTest {

    private BookingService bookingService;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        bookingService = new BookingService(bookingRepository, userRepository);
    }

    @Test
    @DisplayName("Should calculate total price correctly for single day booking")
    void testCreateBookingCalculatesTotalPriceForOneDay() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 10);
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", null, 0, "Silver");
        Booking booking = new Booking(null, user, equipment, LocalDate.now(), LocalDate.now(), 1, null);

        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        Booking result = bookingService.createBooking(booking, user);

        // Assert
        assertEquals(100.0, result.getTotalPrice());
        verify(bookingRepository, times(1)).save(any(Booking.class));
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Should calculate total price correctly for multi-day booking")
    void testCreateBookingCalculatesTotalPriceForMultipleDays() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 10);
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", null, 0, "Silver");
        LocalDate startDate = LocalDate.of(2025, 5, 1);
        LocalDate endDate = LocalDate.of(2025, 5, 4); // 3 days
        Booking booking = new Booking(null, user, equipment, startDate, endDate, 1, null);

        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        Booking result = bookingService.createBooking(booking, user);

        // Assert
        assertEquals(300.0, result.getTotalPrice());
    }

    @Test
    @DisplayName("Should calculate total price with quantity multiplier")
    void testCreateBookingCalculatesTotalPriceWithQuantity() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 50);
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", null, 0, "Silver");
        LocalDate date = LocalDate.now();
        Booking booking = new Booking(null, user, equipment, date, date, 3, null); // 3 tents

        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        Booking result = bookingService.createBooking(booking, user);

        // Assert
        assertEquals(300.0, result.getTotalPrice()); // 100 * 1 day * 3 quantity
    }

    @Test
    @DisplayName("Should handle negative or zero day range as 1 day")
    void testCreateBookingHandlesZeroDayRange() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 10);
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", null, 0, "Silver");
        LocalDate date = LocalDate.now();
        Booking booking = new Booking(null, user, equipment, date, date.minusDays(1), 1, null); // End before start

        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        Booking result = bookingService.createBooking(booking, user);

        // Assert
        assertEquals(100.0, result.getTotalPrice()); // Should be 1 day minimum
    }

    @Test
    @DisplayName("Should calculate loyalty points correctly - every 100 baht = 10 points")
    void testCreateBookingCalculatesLoyaltyPoints() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 10);
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", null, 0, "Silver");
        LocalDate date = LocalDate.now();
        Booking booking = new Booking(null, user, equipment, date, date.plusDays(2), 1, null); // 200 baht
        
        user.setPoints(50);
        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        Booking result = bookingService.createBooking(booking, user);

        // Assert
        assertEquals(20, user.getPoints() - 50); // 200/100 * 10 = 20 points
    }

    @Test
    @DisplayName("Should not award points for amount less than 100 baht")
    void testCreateBookingNoPointsForSmallAmount() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 50.0, 10);
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", null, 0, "Silver");
        LocalDate date = LocalDate.now();
        Booking booking = new Booking(null, user, equipment, date, date, 1, null); // 50 baht
        
        int initialPoints = 100;
        user.setPoints(initialPoints);
        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        Booking result = bookingService.createBooking(booking, user);

        // Assert
        assertEquals(initialPoints, user.getPoints()); // No points added
    }

    @Test
    @DisplayName("Should double loyalty points during user's birthday month")
    void testCreateBookingDoublesPointsForBirthdayMonth() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 10);
        LocalDate today = LocalDate.now();
        LocalDate birthday = LocalDate.of(today.getYear(), today.getMonth(), 15); // Same month as today
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", birthday, 0, "Silver");
        Booking booking = new Booking(null, user, equipment, today, today, 2, null); // 200 baht = 20 points normally
        
        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        Booking result = bookingService.createBooking(booking, user);

        // Assert
        assertEquals(40, user.getPoints()); // 20 * 2 = 40 points with birthday bonus
    }

    @Test
    @DisplayName("Should not apply birthday bonus when birthday month differs from current month")
    void testCreateBookingNoBirthdayBonusOutsideMonth() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 10);
        LocalDate today = LocalDate.now();
        LocalDate birthday = LocalDate.of(today.getYear(), today.getMonth().minus(1), 15); // Different month
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", birthday, 0, "Silver");
        Booking booking = new Booking(null, user, equipment, today, today, 2, null); // 200 baht = 20 points
        
        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        Booking result = bookingService.createBooking(booking, user);

        // Assert
        assertEquals(20, user.getPoints()); // No birthday bonus
    }

    @Test
    @DisplayName("Should handle null birthday without throwing exception")
    void testCreateBookingHandlesNullBirthday() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 10);
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", null, 0, "Silver");
        LocalDate date = LocalDate.now();
        Booking booking = new Booking(null, user, equipment, date, date, 2, null);
        
        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act & Assert - should not throw exception
        assertDoesNotThrow(() -> bookingService.createBooking(booking, user));
        assertEquals(20, user.getPoints()); // No birthday bonus
    }

    @Test
    @DisplayName("Should save booking to repository")
    void testCreateBookingSavesBooking() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 10);
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", null, 0, "Silver");
        Booking booking = new Booking(null, user, equipment, LocalDate.now(), LocalDate.now(), 1, null);
        
        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        bookingService.createBooking(booking, user);

        // Assert
        verify(bookingRepository, times(1)).save(booking);
    }

    @Test
    @DisplayName("Should save updated user with new points to repository")
    void testCreateBookingSavesUserWithUpdatedPoints() {
        // Arrange
        Equipment equipment = new Equipment(1L, "Tent", 100.0, 10);
        User user = new User(1L, "user1", "pass", "user@test.com", "123456", null, 50, "Silver");
        Booking booking = new Booking(null, user, equipment, LocalDate.now(), LocalDate.now(), 2, null);
        
        when(bookingRepository.save(any(Booking.class))).thenReturn(booking);
        when(userRepository.save(any(User.class))).thenReturn(user);

        // Act
        bookingService.createBooking(booking, user);

        // Assert
        verify(userRepository, times(1)).save(user);
        assertEquals(70, user.getPoints()); // 50 + 20
    }
}
