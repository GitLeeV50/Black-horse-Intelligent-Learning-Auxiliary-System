package com.pdc.learning.persistence;

import com.pdc.learning.model.ClassCourse;

import java.util.List;
import java.util.Objects;

/**
 * 班级教学任务仓储扩展契约。{@code default} 方法保证现有 CSV 仓储兼容，JDBC DAO 覆写为索引 SQL。
 */
public interface ClassCourseRepository extends Repository<ClassCourse> {

    default List<ClassCourse> findByClassId(long classId) {
        return List.copyOf(findAll(classCourse -> classCourse.getClassId() == classId));
    }

    default List<ClassCourse> findByTeacherId(long teacherId) {
        return List.copyOf(findAll(classCourse -> Objects.equals(classCourse.getTeacherId(), teacherId)));
    }
}
