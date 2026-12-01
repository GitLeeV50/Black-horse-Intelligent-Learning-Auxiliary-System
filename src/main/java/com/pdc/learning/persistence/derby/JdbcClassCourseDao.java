package com.pdc.learning.persistence.derby;

import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.persistence.ClassCourseRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * 班级教学任务 Derby JDBC DAO。
 */
public class JdbcClassCourseDao extends AbstractJdbcDao<ClassCourse> implements ClassCourseRepository {

    public JdbcClassCourseDao(DerbyDatabaseManager dbManager) {
        super(dbManager, "CLASS_COURSES");
    }

    @Override
    public List<ClassCourse> findByClassId(long classId) {
        return List.copyOf(queryList(
                "SELECT * FROM CLASS_COURSES WHERE class_id = ? ORDER BY id",
                this::mapRow, classId));
    }

    @Override
    public List<ClassCourse> findByTeacherId(long teacherId) {
        return List.copyOf(queryList(
                "SELECT * FROM CLASS_COURSES WHERE teacher_id = ? ORDER BY id",
                this::mapRow, teacherId));
    }

    @Override
    protected String insertSql() {
        return "INSERT INTO CLASS_COURSES (class_id, course_id, teacher_id, created_at) VALUES (?, ?, ?, ?)";
    }

    @Override
    protected String insertWithIdSql() {
        return "INSERT INTO CLASS_COURSES (id, class_id, course_id, teacher_id, created_at) VALUES (?, ?, ?, ?, ?)";
    }

    @Override
    protected String updateSql() {
        return "UPDATE CLASS_COURSES SET class_id = ?, course_id = ?, teacher_id = ?, created_at = ? WHERE id = ?";
    }

    @Override
    protected void bindForInsert(PreparedStatement ps, ClassCourse entity) throws SQLException {
        bindCommonFields(ps, 1, entity);
    }

    @Override
    protected void bindForInsertWithId(PreparedStatement ps, ClassCourse entity) throws SQLException {
        ps.setLong(1, entity.getId());
        bindCommonFields(ps, 2, entity);
    }

    @Override
    protected void bindForUpdate(PreparedStatement ps, ClassCourse entity) throws SQLException {
        int nextIndex = bindCommonFields(ps, 1, entity);
        ps.setLong(nextIndex, entity.getId());
    }

    private int bindCommonFields(PreparedStatement ps, int startIndex, ClassCourse entity) throws SQLException {
        int idx = startIndex;
        ps.setLong(idx++, entity.getClassId());
        ps.setLong(idx++, entity.getCourseId());
        setNullableLong(ps, idx++, entity.getTeacherId());
        ps.setTimestamp(idx++, toSqlTimestamp(entity.getCreatedAt()));
        return idx;
    }

    @Override
    protected ClassCourse mapRow(ResultSet rs) throws SQLException {
        return new ClassCourse(
                rs.getLong("id"),
                rs.getLong("class_id"),
                rs.getLong("course_id"),
                getNullableLong(rs, "teacher_id"),
                fromSqlTimestamp(rs, "created_at"));
    }

    @Override
    protected ClassCourse withId(ClassCourse entity, long id) {
        return new ClassCourse(
                id,
                entity.getClassId(),
                entity.getCourseId(),
                entity.getTeacherId(),
                entity.getCreatedAt());
    }
}
