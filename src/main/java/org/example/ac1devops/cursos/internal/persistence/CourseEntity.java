package org.example.ac1devops.cursos.internal.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Curso do catalogo. {@code course_id} e o identificador publico e nao muda. A chave primaria e gerada
 * para que um cadastro repetido viole a restricao unica, em vez de o {@code save} sobrescrever o existente.
 */
@Entity
@Table(name = "courses", uniqueConstraints = @UniqueConstraint(
        name = "uk_courses_course_id", columnNames = "course_id"))
public class CourseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "course_id", nullable = false, length = 50)
    private String courseId;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "xp_reward", nullable = false)
    private int xpReward;

    protected CourseEntity() {
    }

    public CourseEntity(String courseId, String title, int xpReward) {
        this.courseId = courseId;
        this.title = title;
        this.xpReward = xpReward;
    }

    public void update(String newTitle, int newXpReward) {
        this.title = newTitle;
        this.xpReward = newXpReward;
    }

    public String getCourseId() {
        return courseId;
    }

    public String getTitle() {
        return title;
    }

    public int getXpReward() {
        return xpReward;
    }
}
