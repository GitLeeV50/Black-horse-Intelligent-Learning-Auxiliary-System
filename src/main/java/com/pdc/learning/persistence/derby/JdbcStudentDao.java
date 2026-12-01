package com.pdc.learning.persistence.derby;

import com.pdc.learning.model.Student;
import com.pdc.learning.model.enums.Gender;
import com.pdc.learning.model.enums.StudentStatus;
import com.pdc.learning.persistence.StudentRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * 学生学籍 Derby JDBC DAO。
 */
public class JdbcStudentDao extends AbstractJdbcDao<Student> implements StudentRepository {

    public JdbcStudentDao(DerbyDatabaseManager dbManager) {
        super(dbManager, "STUDENTS");
    }

    @Override
    public List<Student> findByClassId(long classId) {
        return List.copyOf(queryList(
                "SELECT * FROM STUDENTS WHERE class_id = ? ORDER BY student_no",
                this::mapRow, classId));
    }

    @Override
    public int countByClassId(long classId) {
        return queryInt("SELECT COUNT(*) FROM STUDENTS WHERE class_id = ?", classId);
    }

    @Override
    protected String insertSql() {
        return """
                INSERT INTO STUDENTS (student_no, name, gender, phone, class_id, enrollment_date, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
    }

    @Override
    protected String insertWithIdSql() {
        return """
                INSERT INTO STUDENTS (id, student_no, name, gender, phone, class_id, enrollment_date, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
    }

    @Override
    protected String updateSql() {
        return """
                UPDATE STUDENTS
                SET student_no = ?, name = ?, gender = ?, phone = ?, class_id = ?, enrollment_date = ?, status = ?
                WHERE id = ?
                """;
    }

    @Override
    protected void bindForInsert(PreparedStatement ps, Student entity) throws SQLException {
        bindCommonFields(ps, 1, entity);
    }

    @Override
    protected void bindForInsertWithId(PreparedStatement ps, Student entity) throws SQLException {
        ps.setLong(1, entity.getId());
        bindCommonFields(ps, 2, entity);
    }

    @Override
    protected void bindForUpdate(PreparedStatement ps, Student entity) throws SQLException {
        int nextIndex = bindCommonFields(ps, 1, entity);
        ps.setLong(nextIndex, entity.getId());
    }

    private int bindCommonFields(PreparedStatement ps, int startIndex, Student entity) throws SQLException {
        int idx = startIndex;
        ps.setString(idx++, entity.getStudentNo());
        ps.setString(idx++, entity.getName());
        ps.setString(idx++, entity.getGender().name());
        ps.setString(idx++, entity.getPhone());
        ps.setLong(idx++, entity.getClassId());
        ps.setDate(idx++, toSqlDate(entity.getEnrollmentDate()));
        ps.setString(idx++, entity.getStatus().name());
        return idx;
    }

    @Override
    protected Student mapRow(ResultSet rs) throws SQLException {
        return new Student(
                rs.getLong("id"),
                rs.getString("student_no"),
                rs.getString("name"),
                Gender.valueOf(rs.getString("gender")),
                rs.getString("phone"),
                rs.getLong("class_id"),
                fromSqlDate(rs, "enrollment_date"),
                StudentStatus.valueOf(rs.getString("status")));
    }

    @Override
    protected Student withId(Student entity, long id) {
        return new Student(
                id,
                entity.getStudentNo(),
                entity.getName(),
                entity.getGender(),
                entity.getPhone(),
                entity.getClassId(),
                entity.getEnrollmentDate(),
                entity.getStatus());
    }
}
