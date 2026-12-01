package com.pdc.learning.persistence;

import com.pdc.learning.model.Employee;

import java.util.Optional;

/**
 * 员工仓储扩展契约。{@code default} 方法保证现有 CSV 仓储零改造兼容，JDBC DAO 覆写为索引 SQL。
 */
public interface EmployeeRepository extends Repository<Employee> {

    default Optional<Employee> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        String target = username.trim();
        return findFirst(employee -> employee.getUsername().equalsIgnoreCase(target));
    }
}
