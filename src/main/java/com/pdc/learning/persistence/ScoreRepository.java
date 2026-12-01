package com.pdc.learning.persistence;

import com.pdc.learning.model.Score;

import java.util.List;

/**
 * 成绩仓储扩展契约。{@code default} 方法保证现有 CSV 仓储兼容，JDBC DAO 覆写为专项 SQL。
 */
public interface ScoreRepository extends Repository<Score> {

    default List<Score> findByStudentId(long studentId) {
        return List.copyOf(findAll(score -> score.getStudentId() == studentId));
    }

    default List<Score> findByClassCourseId(long classCourseId) {
        return List.copyOf(findAll(score -> score.getClassCourseId() == classCourseId));
    }

    default void deleteByStudentId(long studentId) {
        for (Score score : findByStudentId(studentId)) {
            delete(score.getId());
        }
    }
}
