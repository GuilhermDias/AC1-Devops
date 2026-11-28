package org.example.ac1devops.cursos.api;

public class CourseAlreadyExistsException extends RuntimeException {

    public CourseAlreadyExistsException(String courseId, Throwable cause) {
        super("Curso ja cadastrado: " + courseId, cause);
    }
}
