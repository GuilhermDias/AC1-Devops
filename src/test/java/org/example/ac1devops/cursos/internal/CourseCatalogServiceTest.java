package org.example.ac1devops.cursos.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.example.ac1devops.cursos.api.CourseAlreadyExistsException;
import org.example.ac1devops.cursos.api.CourseDTO;
import org.example.ac1devops.cursos.api.CourseNotFoundException;
import org.example.ac1devops.cursos.api.CreateCourseRequestDTO;
import org.example.ac1devops.cursos.api.UpdateCourseRequestDTO;
import org.example.ac1devops.cursos.internal.persistence.CourseEntity;
import org.example.ac1devops.cursos.internal.persistence.CourseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class CourseCatalogServiceTest {

    @Mock
    private CourseRepository courses;

    private CourseCatalogService service;

    @BeforeEach
    void setUp() {
        service = new CourseCatalogService(courses);
    }

    @Test
    void deveCriarCurso() {
        when(courses.saveAndFlush(any(CourseEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.create(new CreateCourseRequestDTO("k8s", " Kubernetes ", BigDecimal.valueOf(150))))
                .isEqualTo(new CourseDTO("k8s", "Kubernetes", 150));
    }

    @Test
    void deveRecusarCursoRepetido() {
        when(courses.saveAndFlush(any(CourseEntity.class)))
                .thenThrow(new DataIntegrityViolationException("uk_courses_course_id"));

        when(courses.existsByCourseId("ci-cd")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateCourseRequestDTO("ci-cd", "CI/CD", BigDecimal.valueOf(150))))
                .isInstanceOf(CourseAlreadyExistsException.class)
                .hasMessage("Curso ja cadastrado: ci-cd");
    }

    @Test
    void naoDeveConfundirOutraViolacaoComCursoRepetido() {
        DataIntegrityViolationException violation = new DataIntegrityViolationException("outra");
        when(courses.saveAndFlush(any(CourseEntity.class))).thenThrow(violation);

        assertThatThrownBy(() -> service.create(new CreateCourseRequestDTO("ci-cd", "CI/CD", BigDecimal.valueOf(150))))
                .isSameAs(violation);
    }

    @Test
    void deveListarCursos() {
        when(courses.findAllByOrderByTitleAscCourseIdAsc()).thenReturn(List.of(new CourseEntity("k8s", "Kubernetes", 150)));

        assertThat(service.list()).containsExactly(new CourseDTO("k8s", "Kubernetes", 150));
    }

    @Test
    void deveConsultarCurso() {
        when(courses.findByCourseId("k8s")).thenReturn(Optional.of(new CourseEntity("k8s", "Kubernetes", 150)));

        assertThat(service.get("k8s")).isEqualTo(new CourseDTO("k8s", "Kubernetes", 150));
    }

    @Test
    void deveAtualizarTituloERecompensa() {
        when(courses.findByCourseId("k8s")).thenReturn(Optional.of(new CourseEntity("k8s", "Kubernetes", 150)));
        when(courses.saveAndFlush(any(CourseEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.update("k8s", new UpdateCourseRequestDTO(" Kubernetes II ", BigDecimal.valueOf(200))))
                .isEqualTo(new CourseDTO("k8s", "Kubernetes II", 200));
    }

    @Test
    void deveLancarExcecaoQuandoCursoNaoExiste() {
        when(courses.findByCourseId("x")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get("x")).isInstanceOf(CourseNotFoundException.class);
        assertThatThrownBy(() -> service.update("x", new UpdateCourseRequestDTO("X", BigDecimal.valueOf(1))))
                .isInstanceOf(CourseNotFoundException.class);
        verify(courses, never()).saveAndFlush(any());
    }
}
