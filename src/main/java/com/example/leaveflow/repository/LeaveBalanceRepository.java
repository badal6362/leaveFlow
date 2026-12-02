package com.example.leaveflow.repository;

import com.example.leaveflow.entity.LeaveBalance;
import com.example.leaveflow.entity.LeaveType;
import com.example.leaveflow.entity.User;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

    List<LeaveBalance> findByUser(User user);

    List<LeaveBalance> findByUserId(Long userId);

    Optional<LeaveBalance> findByUserAndLeaveType(User user, LeaveType leaveType);

    Optional<LeaveBalance> findByUserIdAndLeaveType(Long userId, LeaveType leaveType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT lb FROM LeaveBalance lb WHERE lb.user.id = :userId AND lb.leaveType = :leaveType")
    Optional<LeaveBalance> findWithLockByUserIdAndLeaveType(@Param("userId") Long userId,
                                                           @Param("leaveType") LeaveType leaveType);

    @Query("SELECT lb FROM LeaveBalance lb JOIN FETCH lb.user u ORDER BY u.department ASC, u.fullName ASC, lb.leaveType ASC")
    List<LeaveBalance> findAllWithUser();
}
