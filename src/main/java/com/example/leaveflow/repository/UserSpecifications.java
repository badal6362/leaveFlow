package com.example.leaveflow.repository;

import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> withFilters(String keyword, String department, Role role, Boolean active) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (keyword != null && !keyword.trim().isEmpty()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                Predicate nameMatch = cb.like(cb.lower(root.get("fullName")), pattern);
                Predicate emailMatch = cb.like(cb.lower(root.get("email")), pattern);
                Predicate codeMatch = cb.like(cb.lower(root.get("employeeCode")), pattern);
                predicates.add(cb.or(nameMatch, emailMatch, codeMatch));
            }

            if (department != null && !department.trim().isEmpty() && !department.equalsIgnoreCase("ALL")) {
                predicates.add(cb.equal(root.get("department"), department.trim()));
            }

            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }

            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
