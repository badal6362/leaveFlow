package com.example.leaveflow.repository;

import com.example.leaveflow.dto.LeaveRequestSearchCriteria;
import com.example.leaveflow.entity.LeaveRequest;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class LeaveRequestSpecifications {

    private LeaveRequestSpecifications() {
    }

    public static Specification<LeaveRequest> withCriteria(LeaveRequestSearchCriteria criteria, Long employeeIdScope) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Employee Scope (if specified, e.g. for non-managers or scoped view)
            if (employeeIdScope != null) {
                predicates.add(cb.equal(root.get("employee").get("id"), employeeIdScope));
            }

            if (criteria == null) {
                return cb.and(predicates.toArray(new Predicate[0]));
            }

            // 2. Employee search (by name or email fragment)
            if (criteria.getEmployeeQuery() != null && !criteria.getEmployeeQuery().isBlank()) {
                String pattern = "%" + criteria.getEmployeeQuery().trim().toLowerCase() + "%";
                Predicate nameMatch = cb.like(cb.lower(root.get("employee").get("fullName")), pattern);
                Predicate emailMatch = cb.like(cb.lower(root.get("employee").get("email")), pattern);
                predicates.add(cb.or(nameMatch, emailMatch));
            }

            // 3. Status filter
            if (criteria.getStatus() != null) {
                predicates.add(cb.equal(root.get("status"), criteria.getStatus()));
            }

            // 4. Leave Type filter
            if (criteria.getLeaveType() != null) {
                predicates.add(cb.equal(root.get("leaveType"), criteria.getLeaveType()));
            }

            // 5. Date Range filter (overlapping with search range)
            if (criteria.getStartDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("endDate"), criteria.getStartDate()));
            }
            if (criteria.getEndDate() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("startDate"), criteria.getEndDate()));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
