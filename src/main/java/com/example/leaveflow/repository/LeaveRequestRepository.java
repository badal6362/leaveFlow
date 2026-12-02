package com.example.leaveflow.repository;

import com.example.leaveflow.entity.LeaveRequest;
import com.example.leaveflow.entity.LeaveRequestStatus;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.User;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long>, JpaSpecificationExecutor<LeaveRequest> {

    List<LeaveRequest> findByEmployeeOrderByCreatedAtDesc(User employee);

    List<LeaveRequest> findByStatusOrderByCreatedAtAsc(LeaveRequestStatus status);

    long countByStatus(LeaveRequestStatus status);

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.employee LEFT JOIN FETCH r.reviewedBy WHERE r.employee.id = :employeeId ORDER BY r.createdAt DESC")
    List<LeaveRequest> findByEmployeeIdWithDetails(@Param("employeeId") Long employeeId);

    @Query(value = "SELECT r FROM LeaveRequest r JOIN FETCH r.employee LEFT JOIN FETCH r.reviewedBy WHERE r.employee.id = :employeeId",
           countQuery = "SELECT COUNT(r) FROM LeaveRequest r WHERE r.employee.id = :employeeId")
    Page<LeaveRequest> findByEmployeeIdPaged(@Param("employeeId") Long employeeId, Pageable pageable);

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.employee LEFT JOIN FETCH r.reviewedBy WHERE r.status = :status ORDER BY r.createdAt ASC")
    List<LeaveRequest> findByStatusWithDetails(@Param("status") LeaveRequestStatus status);

    @Query(value = "SELECT r FROM LeaveRequest r JOIN FETCH r.employee LEFT JOIN FETCH r.reviewedBy WHERE r.status = :status",
           countQuery = "SELECT COUNT(r) FROM LeaveRequest r WHERE r.status = :status")
    Page<LeaveRequest> findByStatusPaged(@Param("status") LeaveRequestStatus status, Pageable pageable);

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.employee LEFT JOIN FETCH r.reviewedBy WHERE r.id = :id")
    Optional<LeaveRequest> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT r FROM LeaveRequest r WHERE r.employee.id = :employeeId " +
           "AND r.status IN :statuses " +
           "AND (r.startDate <= :endDate AND r.endDate >= :startDate)")
    List<LeaveRequest> findOverlappingRequests(
            @Param("employeeId") Long employeeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("statuses") Collection<LeaveRequestStatus> statuses);

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.employee e WHERE r.status = 'APPROVED' " +
           "AND r.startDate <= :monthEnd AND r.endDate >= :monthStart ORDER BY r.startDate ASC")
    List<LeaveRequest> findApprovedRequestsInDateRange(
            @Param("monthStart") LocalDate monthStart,
            @Param("monthEnd") LocalDate monthEnd);

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.employee e WHERE r.status = 'APPROVED' " +
           "AND e.department = :department " +
           "AND r.startDate <= :monthEnd AND r.endDate >= :monthStart ORDER BY r.startDate ASC")
    List<LeaveRequest> findApprovedRequestsInDateRangeByDepartment(
            @Param("department") String department,
            @Param("monthStart") LocalDate monthStart,
            @Param("monthEnd") LocalDate monthEnd);

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.employee e WHERE e.department = :department " +
           "AND r.status = 'APPROVED' " +
           "AND (:excludeId IS NULL OR r.id != :excludeId) " +
           "AND (r.startDate <= :endDate AND r.endDate >= :startDate)")
    List<LeaveRequest> findDepartmentAbsenceConflicts(
            @Param("department") String department,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("excludeId") Long excludeId);

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.employee e LEFT JOIN FETCH r.reviewedBy " +
           "WHERE (e.manager.id = :managerId OR (:department IS NOT NULL AND e.department = :department)) " +
           "AND r.status = :status ORDER BY r.createdAt ASC")
    List<LeaveRequest> findTeamPendingRequests(
            @Param("managerId") Long managerId,
            @Param("department") String department,
            @Param("status") LeaveRequestStatus status);

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.employee e WHERE r.status = 'APPROVED' " +
           "AND :today BETWEEN r.startDate AND r.endDate ORDER BY e.department ASC, e.fullName ASC")
    List<LeaveRequest> findActiveLeavesOnDate(@Param("today") LocalDate today);

    @Query("SELECT r.status, COUNT(r) FROM LeaveRequest r GROUP BY r.status")
    List<Object[]> countRequestsByStatus();

    @Query("SELECT e.department, COUNT(r), COALESCE(SUM(r.daysRequested), 0) FROM LeaveRequest r JOIN r.employee e " +
           "WHERE r.status = 'APPROVED' GROUP BY e.department")
    List<Object[]> sumApprovedDaysByDepartment();

    @Query("SELECT r.leaveType, COUNT(r), COALESCE(SUM(r.daysRequested), 0) FROM LeaveRequest r " +
           "WHERE r.status = 'APPROVED' GROUP BY r.leaveType")
    List<Object[]> sumApprovedDaysByLeaveType();

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.employee e LEFT JOIN FETCH r.reviewedBy ORDER BY r.createdAt DESC")
    List<LeaveRequest> findAllWithDetails();
}
