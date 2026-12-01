package com.pdc.learning.persistence.derby;

import com.pdc.learning.model.Score;
import com.pdc.learning.persistence.ScoreRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * 成绩 Derby JDBC DAO。
 */
public class JdbcScoreDao extends AbstractJdbcDao<Score> implements ScoreRepository {

    public JdbcScoreDao(DerbyDatabaseManager dbManager) {
        super(dbManager, "SCORES");
    }

    @Override
    public List<Score> findByStudentId(long studentId) {
        return List.copyOf(queryList(
                "SELECT * FROM SCORES WHERE student_id = ? ORDER BY id",
                this::mapRow, studentId));
    }

    @Override
    public List<Score> findByClassCourseId(long classCourseId) {
        return List.copyOf(queryList(
                "SELECT * FROM SCORES WHERE class_course_id = ? ORDER BY id",
                this::mapRow, classCourseId));
    }

    @Override
    public void deleteByStudentId(long studentId) {
        executeUpdate("DELETE FROM SCORES WHERE student_id = ?", ps -> ps.setLong(1, studentId));
    }

    @Override
    protected String insertSql() {
        return "INSERT INTO SCORES (student_id, class_course_id, score, updated_at) VALUES (?, ?, ?, ?)";
    }

    @Override
    protected String insertWithIdSql() {
        return "INSERT INTO SCORES (id, student_id, class_course_id, score, updated_at) VALUES (?, ?, ?, ?, ?)";
    }

    @Override
    protected String updateSql() {
        return "UPDATE SCORES SET student_id = ?, class_course_id = ?, score = ?, updated_at = ? WHERE id = ?";
    }

    @Override
    protected void bindForInsert(PreparedStatement ps, Score entity) throws SQLException {
        bindCommonFields(ps, 1, entity);
    }

    @Override
    protected void bindForInsertWithId(PreparedStatement ps, Score entity) throws SQLException {
        ps.setLong(1, entity.getId());
        bindCommonFields(ps, 2, entity);
    }

    @Override
    protected void bindForUpdate(PreparedStatement ps, Score entity) throws SQLException {
        int nextIndex = bindCommonFields(ps, 1, entity);
        ps.setLong(nextIndex, entity.getId());
    }

    private int bindCommonFields(PreparedStatement ps, int startIndex, Score entity) throws SQLException {
        int idx = startIndex;
        ps.setLong(idx++, entity.getStudentId());
        ps.setLong(idx++, entity.getClassCourseId());
        ps.setDouble(idx++, entity.getScore());
        ps.setTimestamp(idx++, toSqlTimestamp(entity.getUpdatedAt()));
        return idx;
    }

    @Override
    protected Score mapRow(ResultSet rs) throws SQLException {
        return new Score(
                rs.getLong("id"),
                rs.getLong("student_id"),
                rs.getLong("class_course_id"),
                rs.getDouble("score"),
                fromSqlTimestamp(rs, "updated_at"));
    }

    @Override
    protected Score withId(Score entity, long id) {
        return new Score(
                id,
                entity.getStudentId(),
                entity.getClassCourseId(),
                entity.getScore(),
                entity.getUpdatedAt());
    }
}
