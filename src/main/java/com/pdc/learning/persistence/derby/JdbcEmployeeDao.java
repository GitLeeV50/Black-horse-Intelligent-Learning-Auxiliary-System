package com.pdc.learning.persistence.derby;

import com.pdc.learning.model.Employee;
import com.pdc.learning.model.enums.EmployeeStatus;
import com.pdc.learning.model.enums.Gender;
import com.pdc.learning.model.enums.Role;
import com.pdc.learning.persistence.EmployeeRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * 员工（教师/管理员）Derby JDBC DAO。
 */
public class JdbcEmployeeDao extends AbstractJdbcDao<Employee> implements EmployeeRepository {

    public JdbcEmployeeDao(DerbyDatabaseManager dbManager) {
        super(dbManager, "EMPLOYEES");
    }

    @Override
    public Optional<Employee> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return queryOne("SELECT * FROM EMPLOYEES WHERE LOWER(username) = LOWER(?)",
                this::mapRow, username.trim());
    }

    @Override
    protected String insertSql() {
        return """
                INSERT INTO EMPLOYEES (username, password_hash, password_salt, name, gender,
                    phone, email, department_id, role, status, hire_date)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
    }

    @Override
    protected String insertWithIdSql() {
        return """
                INSERT INTO EMPLOYEES (id, username, password_hash, password_salt, name, gender,
                    phone, email, department_id, role, status, hire_date)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
    }

    @Override
    protected String updateSql() {
        return """
                UPDATE EMPLOYEES
                SET username = ?, password_hash = ?, password_salt = ?, name = ?, gender = ?,
                    phone = ?, email = ?, department_id = ?, role = ?, status = ?, hire_date = ?
                WHERE id = ?
                """;
    }

    @Override
    protected void bindForInsert(PreparedStatement ps, Employee entity) throws SQLException {
        bindCommonFields(ps, 1, entity);
    }

    @Override
    protected void bindForInsertWithId(PreparedStatement ps, Employee entity) throws SQLException {
        ps.setLong(1, entity.getId());
        bindCommonFields(ps, 2, entity);
    }

    @Override
    protected void bindForUpdate(PreparedStatement ps, Employee entity) throws SQLException {
        int nextIndex = bindCommonFields(ps, 1, entity);
        ps.setLong(nextIndex, entity.getId());
    }

    private int bindCommonFields(PreparedStatement ps, int startIndex, Employee entity) throws SQLException {
        int idx = startIndex;
        ps.setString(idx++, entity.getUsername());
        ps.setString(idx++, entity.getPasswordHash());
        ps.setString(idx++, entity.getPasswordSalt());
        ps.setString(idx++, entity.getName());
        ps.setString(idx++, entity.getGender().name());
        ps.setString(idx++, entity.getPhone());
        ps.setString(idx++, entity.getEmail());
        ps.setLong(idx++, entity.getDepartmentId());
        ps.setString(idx++, entity.getRole().name());
        ps.setString(idx++, entity.getStatus().name());
        ps.setDate(idx++, toSqlDate(entity.getHireDate()));
        return idx;
    }

    @Override
    protected Employee mapRow(ResultSet rs) throws SQLException {
        Employee employee = new Employee(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("name"),
                Gender.valueOf(rs.getString("gender")),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getLong("department_id"),
                Role.valueOf(rs.getString("role")),
                EmployeeStatus.valueOf(rs.getString("status")),
                fromSqlDate(rs, "hire_date"));
        employee.updatePassword(rs.getString("password_salt"), rs.getString("password_hash"));
        return employee;
    }

    @Override
    protected Employee withId(Employee entity, long id) {
        Employee copy = new Employee(
                id,
                entity.getUsername(),
                entity.getName(),
                entity.getGender(),
                entity.getPhone(),
                entity.getEmail(),
                entity.getDepartmentId(),
                entity.getRole(),
                entity.getStatus(),
                entity.getHireDate());
        copy.updatePassword(entity.getPasswordSalt(), entity.getPasswordHash());
        return copy;
    }
}
