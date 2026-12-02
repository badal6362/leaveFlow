package com.example.leaveflow.repository;

import com.example.leaveflow.entity.Role;
import com.example.leaveflow.entity.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByEmployeeCode(String employeeCode);

    boolean existsByEmployeeCode(String employeeCode);

    List<User> findByRole(Role role);

    List<User> findByRoleAndActiveTrue(Role role);

    List<User> findByManager(User manager);

    List<User> findByManagerId(Long managerId);

    List<User> findByDepartment(String department);

    List<User> findByDepartmentAndActiveTrue(String department);

    @Query("SELECT DISTINCT u.department FROM User u WHERE u.department IS NOT NULL AND u.department != '' ORDER BY u.department ASC")
    List<String> findDistinctDepartments();

    long countByActiveTrue();

    long countByRole(Role role);
}
