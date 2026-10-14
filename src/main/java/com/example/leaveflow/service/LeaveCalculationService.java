package com.example.leaveflow.service;

import com.example.leaveflow.exception.InvalidLeaveRequestException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

@Service
public class LeaveCalculationService {

    /**
     * Calculates requested leave duration in days.
     * Version 1 counts inclusive calendar days (including weekends and holidays).
     *
     * @param startDate the start date of the leave
     * @param endDate   the end date of the leave
     * @return the number of days inclusive
     * @throws InvalidLeaveRequestException if dates are null or start date is after end date
     */
    public int calculateRequestedDays(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new InvalidLeaveRequestException("Start date and end date must not be null.");
        }
        if (startDate.isAfter(endDate)) {
            throw new InvalidLeaveRequestException("Start date cannot be after end date.");
        }
        long daysBetween = ChronoUnit.DAYS.between(startDate, endDate);
        return (int) daysBetween + 1;
    }
}
