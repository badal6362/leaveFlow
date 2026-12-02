package com.example.leaveflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.leaveflow.entity.Holiday;
import com.example.leaveflow.repository.HolidayRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class HolidayServiceTest {

    @Mock
    private HolidayRepository holidayRepository;

    private HolidayService holidayService;

    @BeforeEach
    void setUp() {
        holidayService = new HolidayService(holidayRepository);
    }

    @Test
    @DisplayName("Should create holiday when date does not clash")
    void testCreateHolidaySuccess() {
        LocalDate date = LocalDate.of(2026, 8, 15);
        when(holidayRepository.existsByHolidayDate(date)).thenReturn(false);
        when(holidayRepository.save(any(Holiday.class))).thenAnswer(i -> {
            Holiday h = i.getArgument(0);
            h.setId(1L);
            return h;
        });

        Holiday result = holidayService.createHoliday("Independence Day", date, "National Holiday", false);
        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("Independence Day", result.getName());
        assertEquals(date, result.getHolidayDate());
        assertTrue(result.isActive());
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when creating duplicate holiday date")
    void testCreateHolidayDuplicateDateThrowsException() {
        LocalDate date = LocalDate.of(2026, 12, 25);
        when(holidayRepository.existsByHolidayDate(date)).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> holidayService.createHoliday("Christmas", date, "Festive", false));

        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    @DisplayName("Should update holiday fields successfully")
    void testUpdateHolidaySuccess() {
        LocalDate originalDate = LocalDate.of(2026, 5, 1);
        Holiday existing = new Holiday("May Day", originalDate, "Original", false, true);
        existing.setId(5L);

        when(holidayRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(holidayRepository.save(any(Holiday.class))).thenAnswer(i -> i.getArgument(0));

        Holiday updated = holidayService.updateHoliday(5L, "International Workers Day", originalDate, "Updated", false, true);
        assertEquals("International Workers Day", updated.getName());
        assertEquals("Updated", updated.getDescription());
    }

    @Test
    @DisplayName("Should check isHoliday accurately based on active status")
    void testIsHoliday() {
        LocalDate date = LocalDate.of(2026, 1, 1);
        Holiday activeHol = new Holiday("New Year", date, "Desc", false, true);
        when(holidayRepository.findByHolidayDate(date)).thenReturn(Optional.of(activeHol));

        assertTrue(holidayService.isHoliday(date));

        LocalDate nonHoliday = LocalDate.of(2026, 1, 2);
        when(holidayRepository.findByHolidayDate(nonHoliday)).thenReturn(Optional.empty());
        assertFalse(holidayService.isHoliday(nonHoliday));
    }

    @Test
    @DisplayName("Should delete holiday by ID")
    void testDeleteHoliday() {
        Holiday h = new Holiday("Old Holiday", LocalDate.of(2026, 3, 1), "Desc", false, true);
        h.setId(10L);
        when(holidayRepository.findById(10L)).thenReturn(Optional.of(h));

        holidayService.deleteHoliday(10L);
        verify(holidayRepository).delete(h);
    }
}
