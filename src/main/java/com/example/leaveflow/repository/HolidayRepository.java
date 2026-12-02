package com.example.leaveflow.repository;

import com.example.leaveflow.entity.Holiday;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface HolidayRepository extends JpaRepository<Holiday, Long> {

    List<Holiday> findByActiveTrueOrderByHolidayDateAsc();

    List<Holiday> findByHolidayDateBetweenAndActiveTrue(LocalDate startDate, LocalDate endDate);

    Optional<Holiday> findByHolidayDate(LocalDate holidayDate);

    boolean existsByHolidayDate(LocalDate holidayDate);

    List<Holiday> findByActiveTrueAndHolidayDateGreaterThanEqualOrderByHolidayDateAsc(LocalDate fromDate);

    @Query("SELECT h FROM Holiday h WHERE h.holidayDate >= :startDate AND h.holidayDate <= :endDate ORDER BY h.holidayDate ASC")
    List<Holiday> findHolidaysInYear(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);
}
