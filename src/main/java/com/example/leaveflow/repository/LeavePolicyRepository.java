package com.example.leaveflow.repository;

import com.example.leaveflow.entity.LeavePolicy;
import com.example.leaveflow.entity.LeaveType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LeavePolicyRepository extends JpaRepository<LeavePolicy, Long> {

    Optional<LeavePolicy> findByLeaveType(LeaveType leaveType);

    List<LeavePolicy> findByActiveTrue();
}
