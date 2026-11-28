package org.example.ac1devops.cursos.internal.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<CourseEntity, Long> {

    Optional<CourseEntity> findByCourseId(String courseId);

    boolean existsByCourseId(String courseId);

    List<CourseEntity> findAllByOrderByTitleAscCourseIdAsc();
}
