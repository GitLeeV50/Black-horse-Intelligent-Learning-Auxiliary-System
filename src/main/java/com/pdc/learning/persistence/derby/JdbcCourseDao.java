package com.pdc.learning.persistence.derby;

import com.pdc.learning.model.Course;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 课程目录 Derby JDBC DAO。
 */
public class JdbcCourseDao extends AbstractJdbcDao<Course> {

    public JdbcCourseDao(DerbyDatabaseManager dbManager) {
        super(dbManager, "COURSES");
    }

    @Override
    protected String insertSql() {
        return "INSERT INTO COURSES (code, name, description) VALUES (?, ?, ?)";
    }

    @Override
    protected String insertWithIdSql() {
        return "INSERT INTO COURSES (id, code, name, description) VALUES (?, ?, ?, ?)";
    }

    @Override
    protected String updateSql() {
        return "UPDATE COURSES SET code = ?, name = ?, description = ? WHERE id = ?";
    }

    @Override
    protected void bindForInsert(PreparedStatement ps, Course entity) throws SQLException {
        ps.setString(1, entity.getCode());
        ps.setString(2, entity.getName());
        ps.setString(3, entity.getDescription());
    }

    @Override
    protected void bindForInsertWithId(PreparedStatement ps, Course entity) throws SQLException {
        ps.setLong(1, entity.getId());
        ps.setString(2, entity.getCode());
        ps.setString(3, entity.getName());
        ps.setString(4, entity.getDescription());
    }

    @Override
    protected void bindForUpdate(PreparedStatement ps, Course entity) throws SQLException {
        ps.setString(1, entity.getCode());
        ps.setString(2, entity.getName());
        ps.setString(3, entity.getDescription());
        ps.setLong(4, entity.getId());
    }

    @Override
    protected Course mapRow(ResultSet rs) throws SQLException {
        return new Course(
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("description"));
    }

    @Override
    protected Course withId(Course entity, long id) {
        return new Course(id, entity.getCode(), entity.getName(), entity.getDescription());
    }
}
