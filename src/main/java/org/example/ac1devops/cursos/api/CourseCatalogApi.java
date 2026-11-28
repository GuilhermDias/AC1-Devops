package org.example.ac1devops.cursos.api;

import java.util.List;

/** Cadastro de cursos (RF01). A conclusao de cursos fica em {@link CursosApi}. */
public interface CourseCatalogApi {

    /**
     * @throws CourseAlreadyExistsException se o {@code courseId} ja estiver em uso
     */
    CourseDTO create(CreateCourseRequestDTO request);

    /** Todos os cursos, ordenados por titulo. */
    List<CourseDTO> list();

    /**
     * @throws CourseNotFoundException se o curso nao existir
     */
    CourseDTO get(String courseId);

    /**
     * Substitui titulo e recompensa. Vale para as proximas conclusoes: o XP ja concedido nao muda.
     *
     * @throws CourseNotFoundException se o curso nao existir
     */
    CourseDTO update(String courseId, UpdateCourseRequestDTO request);
}
