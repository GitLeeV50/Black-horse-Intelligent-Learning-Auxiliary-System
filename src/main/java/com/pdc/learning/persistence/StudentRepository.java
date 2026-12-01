package com.pdc.learning.persistence;

import com.pdc.learning.model.Student;

import java.util.Comparator;
import java.util.List;

/**
 * 学生仓储扩展契约。{@code default} 方法保证现有 CSV 仓储零改造兼容，JDBC DAO 覆写为索引 SQL。
 */
public interface StudentRepository extends Repository<Student> {

    default List<Student> findByClassId(long classId) {
        List<Student> result = findAll(student -> student.getClassId() == classId);
        result.sort(Comparator.comparing(Student::getStudentNo));
        return List.copyOf(result);
    }

    default int countByClassId(long classId) {
        return findAll(student -> student.getClassId() == classId).size();
    }
}
