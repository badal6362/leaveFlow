package com.example.leaveflow.service;

import com.example.leaveflow.exception.InvalidLeaveRequestException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

@Service
public class LeaveCalculationService {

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
        return calculateDays(startDate, endDate, false);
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
        if (startDate == null || endDate == null) {
            throw new InvalidLeaveRequestException("Start date and end date must not be null.");
        }
        if (startDate.isAfter(endDate)) {
            throw new InvalidLeaveRequestException("Start date cannot be after end date.");
        }

        if (!excludeWeekends) {
            long daysBetween = ChronoUnit.DAYS.between(startDate, endDate);
            return (int) daysBetween + 1;
        }

        int workingDays = 0;
        LocalDate current = startDate;
        while (!current.isAfter(endDate)) {
            DayOfWeek dow = current.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                workingDays++;
            }
            current = current.plusDays(1);
        }
        return workingDays;
    }

    /**
     * Calculates business/working days strictly excluding Saturdays and Sundays.
     */
    public int calculateWorkingDays(LocalDate startDate, LocalDate endDate) {
        return calculateDays(startDate, endDate, true);
    }
}
