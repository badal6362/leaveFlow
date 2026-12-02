package com.example.leaveflow.service;

import com.example.leaveflow.entity.Holiday;
import com.example.leaveflow.exception.InvalidLeaveRequestException;
import com.example.leaveflow.repository.HolidayRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class LeaveCalculationService {

    private final HolidayRepository holidayRepository;

    public LeaveCalculationService() {
        this.holidayRepository = null;
    }

    public LeaveCalculationService(@Autowired(required = false) HolidayRepository holidayRepository) {
        this.holidayRepository = holidayRepository;
    }

    /**
     * Calculates requested leave duration in days.
     * Default policy: inclusive calendar days (including weekends and holidays).
     *
     * @param startDate the start date of the leave
     * @param endDate   the end date of the leave
     * @return the number of days inclusive
     * @throws InvalidLeaveRequestException if dates are null or start date is after end date
     */
    public int calculateRequestedDays(LocalDate startDate, LocalDate endDate) {
        return calculateDays(startDate, endDate, false, false);
    }

    /**
     * Calculates requested leave duration, optionally excluding weekend days (Saturday and Sunday).
     *
     * @param startDate       the start date of the leave
     * @param endDate         the end date of the leave
     * @param excludeWeekends whether to exclude Saturdays and Sundays
     * @return the number of qualifying leave days
     */
    public int calculateDays(LocalDate startDate, LocalDate endDate, boolean excludeWeekends) {
        return calculateDays(startDate, endDate, excludeWeekends, false);
    }

    /**
     * Calculates requested leave duration with optional weekend and public holiday exclusion.
     *
     * @param startDate       the start date of the leave
     * @param endDate         the end date of the leave
     * @param excludeWeekends whether to exclude Saturdays and Sundays
     * @param excludeHolidays whether to exclude active configured public holidays
     * @return the number of qualifying leave days
     */
    public int calculateDays(LocalDate startDate, LocalDate endDate, boolean excludeWeekends, boolean excludeHolidays) {
        if (startDate == null || endDate == null) {
            throw new InvalidLeaveRequestException("Start date and end date must not be null.");
        }
        if (startDate.isAfter(endDate)) {
            throw new InvalidLeaveRequestException("Start date cannot be after end date.");
        }

        if (!excludeWeekends && !excludeHolidays) {
            long daysBetween = ChronoUnit.DAYS.between(startDate, endDate);
            return (int) daysBetween + 1;
        }

        Set<LocalDate> holidayDates = Collections.emptySet();
        if (excludeHolidays && holidayRepository != null) {
            List<Holiday> holidays = holidayRepository.findByHolidayDateBetweenAndActiveTrue(startDate, endDate);
            holidayDates = holidays.stream().map(Holiday::getHolidayDate).collect(Collectors.toSet());
        }

        return calculateDaysWithHolidaySet(startDate, endDate, excludeWeekends, holidayDates);
    }

    /**
     * Calculates days excluding weekends and explicit holiday dates (useful for unit testing).
     */
    public int calculateDaysWithHolidaySet(LocalDate startDate, LocalDate endDate, boolean excludeWeekends, Set<LocalDate> holidays) {
        if (startDate == null || endDate == null) {
            throw new InvalidLeaveRequestException("Start date and end date must not be null.");
        }
        if (startDate.isAfter(endDate)) {
            throw new InvalidLeaveRequestException("Start date cannot be after end date.");
        }

        int qualifyingDays = 0;
        LocalDate current = startDate;
        while (!current.isAfter(endDate)) {
            boolean isWeekend = (current.getDayOfWeek() == DayOfWeek.SATURDAY || current.getDayOfWeek() == DayOfWeek.SUNDAY);
            boolean isHoliday = (holidays != null && holidays.contains(current));

            if (excludeWeekends && isWeekend) {
                // skip weekend
            } else if (isHoliday) {
                // skip holiday
            } else {
                qualifyingDays++;
            }
            current = current.plusDays(1);
        }
        return qualifyingDays;
    }

    /**
     * Calculates business/working days strictly excluding Saturdays and Sundays.
     */
    public int calculateWorkingDays(LocalDate startDate, LocalDate endDate) {
        return calculateDays(startDate, endDate, true, true);
    }
}
