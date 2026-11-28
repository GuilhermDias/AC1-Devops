package org.example.ac1devops.cursos.internal;

import java.util.List;
import org.example.ac1devops.cursos.api.CourseAlreadyExistsException;
import org.example.ac1devops.cursos.api.CourseCatalogApi;
import org.example.ac1devops.cursos.api.CourseDTO;
import org.example.ac1devops.cursos.api.CourseNotFoundException;
import org.example.ac1devops.cursos.api.CreateCourseRequestDTO;
import org.example.ac1devops.cursos.api.UpdateCourseRequestDTO;
import org.example.ac1devops.cursos.internal.persistence.CourseEntity;
import org.example.ac1devops.cursos.internal.persistence.CourseRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** Implementacao de {@link CourseCatalogApi}. A unicidade do {@code courseId} e garantida pelo banco. */
@Service
public class CourseCatalogService implements CourseCatalogApi {

    private final CourseRepository courses;

    public CourseCatalogService(CourseRepository courses) {
        this.courses = courses;
    }

    @Override
    public CourseDTO create(CreateCourseRequestDTO request) {
        try {
            return toDTO(courses.saveAndFlush(
                    new CourseEntity(request.courseId(), request.title().trim(), request.xpReward().intValueExact())));
        } catch (DataIntegrityViolationException violation) {
            if (courses.existsByCourseId(request.courseId())) {
                throw new CourseAlreadyExistsException(request.courseId(), violation);
            }
            throw violation;
        }
    }

    @Override
    public List<CourseDTO> list() {
        return courses.findAllByOrderByTitleAscCourseIdAsc().stream().map(CourseCatalogService::toDTO).toList();
    }

    @Override
    public CourseDTO get(String courseId) {
        return toDTO(findOrThrow(courseId));
    }

    @Override
    public CourseDTO update(String courseId, UpdateCourseRequestDTO request) {
        CourseEntity course = findOrThrow(courseId);
        course.update(request.title().trim(), request.xpReward().intValueExact());
        return toDTO(courses.saveAndFlush(course));
    }

    private CourseEntity findOrThrow(String courseId) {
        return courses.findByCourseId(courseId).orElseThrow(() -> new CourseNotFoundException(courseId));
    }

    private static CourseDTO toDTO(CourseEntity course) {
        return new CourseDTO(course.getCourseId(), course.getTitle(), course.getXpReward());
    }
}
