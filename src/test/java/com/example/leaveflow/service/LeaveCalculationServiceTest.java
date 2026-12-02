package com.example.leaveflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.leaveflow.exception.InvalidLeaveRequestException;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LeaveCalculationServiceTest {

    private LeaveCalculationService calculationService;

    @BeforeEach
    void setUp() {
        calculationService = new LeaveCalculationService();
    }

    @Test
    @DisplayName("Should return 1 day when start date and end date are the same")
    void testSameDayCalculation() {
        LocalDate date = LocalDate.of(2026, 11, 2);
        int days = calculationService.calculateRequestedDays(date, date);
        assertEquals(1, days);
    }

    @Test
    @DisplayName("Should calculate inclusive calendar days correctly for multi-day period")
    void testMultiDayCalculation() {
        LocalDate start = LocalDate.of(2026, 11, 2); // Monday
        LocalDate end = LocalDate.of(2026, 11, 6);   // Friday
        int days = calculationService.calculateRequestedDays(start, end);
        assertEquals(5, days);
    }

    @Test
    @DisplayName("Should count weekends under version 1 calendar days policy")
    void testWeekendIncludedCalculation() {
        LocalDate start = LocalDate.of(2026, 11, 6); // Friday
        LocalDate end = LocalDate.of(2026, 11, 9);   // Monday
        int days = calculationService.calculateRequestedDays(start, end);
        assertEquals(4, days); // Friday, Saturday, Sunday, Monday = 4 days
    }

    @Test
    @DisplayName("Should throw InvalidLeaveRequestException when start date is after end date")
    void testStartDateAfterEndDateThrowsException() {
        LocalDate start = LocalDate.of(2026, 11, 10);
        LocalDate end = LocalDate.of(2026, 11, 5);

        InvalidLeaveRequestException exception = assertThrows(
                InvalidLeaveRequestException.class,
                () -> calculationService.calculateRequestedDays(start, end)
        );
        assertEquals("Start date cannot be after end date.", exception.getMessage());
    }

    @Test
    @DisplayName("Should throw InvalidLeaveRequestException when any date is null")
    void testNullDatesThrowException() {
        LocalDate start = LocalDate.of(2026, 11, 1);

        assertThrows(InvalidLeaveRequestException.class,
                () -> calculationService.calculateRequestedDays(null, start));

        assertThrows(InvalidLeaveRequestException.class,
                () -> calculationService.calculateRequestedDays(start, null));
    }

    @Test
    @DisplayName("Should correctly calculate working days excluding Saturdays and Sundays")
    void testWorkingDaysExcludesWeekends() {
        LocalDate friday = LocalDate.of(2026, 11, 6);
        LocalDate monday = LocalDate.of(2026, 11, 9);
        int workingDays = calculationService.calculateWorkingDays(friday, monday);
        assertEquals(2, workingDays); // Friday and Monday only
    }

    @Test
    @DisplayName("Should return zero working days if span consists entirely of a weekend")
    void testWeekendOnlySpan() {
        LocalDate saturday = LocalDate.of(2026, 11, 7);
        LocalDate sunday = LocalDate.of(2026, 11, 8);
        int workingDays = calculationService.calculateWorkingDays(saturday, sunday);
        assertEquals(0, workingDays);
    }

    @Test
    @DisplayName("Should exclude public holidays from working days calculation")
    void testCalculateDaysWithHolidayExclusion() {
        LocalDate monday = LocalDate.of(2026, 11, 2);
        LocalDate friday = LocalDate.of(2026, 11, 6);
        // Wednesday Nov 4 is a public holiday
        LocalDate holiday = LocalDate.of(2026, 11, 4);
        java.util.Set<LocalDate> holidays = java.util.Collections.singleton(holiday);

        int qualifyingDays = calculationService.calculateDaysWithHolidaySet(monday, friday, true, holidays);
        // Mon, Tue, Thu, Fri = 4 days (Wednesday excluded as holiday)
        assertEquals(4, qualifyingDays);
    }

    @Test
    @DisplayName("Should not double-deduct holiday that falls on Saturday or Sunday")
    void testHolidayFallingOnWeekendNotDoubleCounted() {
        LocalDate friday = LocalDate.of(2026, 11, 6);
        LocalDate monday = LocalDate.of(2026, 11, 9);
        // Saturday Nov 7 is also listed as holiday
        LocalDate satHoliday = LocalDate.of(2026, 11, 7);
        java.util.Set<LocalDate> holidays = java.util.Collections.singleton(satHoliday);

        int qualifyingDays = calculationService.calculateDaysWithHolidaySet(friday, monday, true, holidays);
        // Friday and Monday = 2 days
        assertEquals(2, qualifyingDays);
    }
}
