package com.pdc.learning.persistence.derby;

import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.enums.ClassStatus;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 班级 Derby JDBC DAO。
 */
public class JdbcSchoolClassDao extends AbstractJdbcDao<SchoolClass> {

    public JdbcSchoolClassDao(DerbyDatabaseManager dbManager) {
        super(dbManager, "SCHOOL_CLASSES");
    }

    @Override
    protected String insertSql() {
        return """
                INSERT INTO SCHOOL_CLASSES (code, name, head_teacher_id, start_date, end_date, capacity, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
    }

    @Override
    protected String insertWithIdSql() {
        return """
                INSERT INTO SCHOOL_CLASSES (id, code, name, head_teacher_id, start_date, end_date, capacity, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
    }

    @Override
    protected String updateSql() {
        return """
                UPDATE SCHOOL_CLASSES
                SET code = ?, name = ?, head_teacher_id = ?, start_date = ?, end_date = ?, capacity = ?, status = ?
                WHERE id = ?
                """;
    }

    @Override
    protected void bindForInsert(PreparedStatement ps, SchoolClass entity) throws SQLException {
        bindCommonFields(ps, 1, entity);
    }

    @Override
    protected void bindForInsertWithId(PreparedStatement ps, SchoolClass entity) throws SQLException {
        ps.setLong(1, entity.getId());
        bindCommonFields(ps, 2, entity);
    }

    @Override
    protected void bindForUpdate(PreparedStatement ps, SchoolClass entity) throws SQLException {
        int nextIndex = bindCommonFields(ps, 1, entity);
        ps.setLong(nextIndex, entity.getId());
    }

    private int bindCommonFields(PreparedStatement ps, int startIndex, SchoolClass entity) throws SQLException {
        int idx = startIndex;
        ps.setString(idx++, entity.getCode());
        ps.setString(idx++, entity.getName());
        setNullableLong(ps, idx++, entity.getHeadTeacherId());
        ps.setDate(idx++, toSqlDate(entity.getStartDate()));
        ps.setDate(idx++, toSqlDate(entity.getEndDate()));
        ps.setInt(idx++, entity.getCapacity());
        ps.setString(idx++, entity.getStatus().name());
        return idx;
    }

    @Override
    protected SchoolClass mapRow(ResultSet rs) throws SQLException {
        return new SchoolClass(
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("name"),
                getNullableLong(rs, "head_teacher_id"),
                fromSqlDate(rs, "start_date"),
                fromSqlDate(rs, "end_date"),
                rs.getInt("capacity"),
                ClassStatus.valueOf(rs.getString("status")));
    }

    @Override
    protected SchoolClass withId(SchoolClass entity, long id) {
        return new SchoolClass(
                id,
                entity.getCode(),
                entity.getName(),
                entity.getHeadTeacherId(),
                entity.getStartDate(),
                entity.getEndDate(),
                entity.getCapacity(),
                entity.getStatus());
    }
}
