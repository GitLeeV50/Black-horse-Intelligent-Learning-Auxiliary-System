package com.pdc.learning.persistence.derby;

import com.pdc.learning.model.Department;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 部门 Derby JDBC DAO。
 */
public class JdbcDepartmentDao extends AbstractJdbcDao<Department> {

    public JdbcDepartmentDao(DerbyDatabaseManager dbManager) {
        super(dbManager, "DEPARTMENTS");
    }

    @Override
    protected String insertSql() {
        return "INSERT INTO DEPARTMENTS (name, description) VALUES (?, ?)";
    }

    @Override
    protected String insertWithIdSql() {
        return "INSERT INTO DEPARTMENTS (id, name, description) VALUES (?, ?, ?)";
    }

    @Override
    protected String updateSql() {
        return "UPDATE DEPARTMENTS SET name = ?, description = ? WHERE id = ?";
    }

    @Override
    protected void bindForInsert(PreparedStatement ps, Department entity) throws SQLException {
        ps.setString(1, entity.getName());
        ps.setString(2, entity.getDescription());
    }

    @Override
    protected void bindForInsertWithId(PreparedStatement ps, Department entity) throws SQLException {
        ps.setLong(1, entity.getId());
        ps.setString(2, entity.getName());
        ps.setString(3, entity.getDescription());
    }

    @Override
    protected void bindForUpdate(PreparedStatement ps, Department entity) throws SQLException {
        ps.setString(1, entity.getName());
        ps.setString(2, entity.getDescription());
        ps.setLong(3, entity.getId());
    }

    @Override
    protected Department mapRow(ResultSet rs) throws SQLException {
        return new Department(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("description"));
    }

    @Override
    protected Department withId(Department entity, long id) {
        return new Department(id, entity.getName(), entity.getDescription());
    }
}
