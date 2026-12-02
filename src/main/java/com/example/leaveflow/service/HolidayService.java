package com.example.leaveflow.service;

import com.example.leaveflow.entity.Holiday;
import com.example.leaveflow.exception.ResourceNotFoundException;
import com.example.leaveflow.repository.HolidayRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HolidayService {

    private final HolidayRepository holidayRepository;

    public HolidayService(HolidayRepository holidayRepository) {
        this.holidayRepository = holidayRepository;
    }

    @Transactional(readOnly = true)
    public List<Holiday> getAllHolidays() {
        return holidayRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Holiday> getActiveHolidays() {
        return holidayRepository.findByActiveTrueOrderByHolidayDateAsc();
    }

    @Transactional(readOnly = true)
    public List<Holiday> getUpcomingHolidays() {
        return holidayRepository.findByActiveTrueAndHolidayDateGreaterThanEqualOrderByHolidayDateAsc(LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<Holiday> getHolidaysInYear(int year) {
        LocalDate start = LocalDate.of(year, 1, 1);
        LocalDate end = LocalDate.of(year, 12, 31);
        return holidayRepository.findHolidaysInYear(start, end);
    }

    @Transactional(readOnly = true)
    public Holiday getHolidayById(Long id) {
        return holidayRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday not found with ID: " + id));
    }

    @Transactional
    public Holiday createHoliday(String name, LocalDate holidayDate, String description, boolean optionalHoliday) {
        if (holidayRepository.existsByHolidayDate(holidayDate)) {
            throw new IllegalArgumentException("A holiday already exists on date: " + holidayDate);
        }
        Holiday holiday = new Holiday(name, holidayDate, description, optionalHoliday, true);
        return holidayRepository.save(holiday);
    }

    @Transactional
    public Holiday updateHoliday(Long id, String name, LocalDate holidayDate, String description,
                                 boolean optionalHoliday, boolean active) {
        Holiday holiday = getHolidayById(id);
        if (!holiday.getHolidayDate().equals(holidayDate) && holidayRepository.existsByHolidayDate(holidayDate)) {
            throw new IllegalArgumentException("Another holiday already exists on date: " + holidayDate);
        }
        holiday.setName(name);
        holiday.setHolidayDate(holidayDate);
        holiday.setDescription(description);
        holiday.setOptionalHoliday(optionalHoliday);
        holiday.setActive(active);
        return holidayRepository.save(holiday);
    }

    @Transactional
    public void deleteHoliday(Long id) {
        Holiday holiday = getHolidayById(id);
        holidayRepository.delete(holiday);
    }

    @Transactional(readOnly = true)
    public boolean isHoliday(LocalDate date) {
        return holidayRepository.findByHolidayDate(date).map(Holiday::isActive).orElse(false);
    }
}
