package org.example.ac1devops.progression.internal;

import org.example.ac1devops.progression.api.ColaboradorDTO;
import org.example.ac1devops.progression.api.ColaboradorNotFoundException;
import org.example.ac1devops.progression.api.ColaboradorPageDTO;
import org.example.ac1devops.progression.api.ColaboradoresApi;
import org.example.ac1devops.progression.api.CreateColaboradorRequestDTO;
import org.example.ac1devops.progression.api.EmailAlreadyUsedException;
import org.example.ac1devops.progression.api.StudentScoreChangedEvent;
import org.example.ac1devops.progression.internal.domain.Student;
import org.example.ac1devops.progression.internal.persistence.StudentEntity;
import org.example.ac1devops.progression.internal.persistence.StudentRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Implementacao de {@link ColaboradoresApi} sobre o mesmo modelo dos alunos. Quem garante o e-mail
 * unico e a restricao do banco, que vale tambem entre requisicoes simultaneas.
 */
@Service
public class ColaboradorService implements ColaboradoresApi {

    private final StudentRepository studentRepository;
    private final ApplicationEventPublisher eventPublisher;

    public ColaboradorService(StudentRepository studentRepository, ApplicationEventPublisher eventPublisher) {
        this.studentRepository = studentRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public ColaboradorDTO create(CreateColaboradorRequestDTO request) {
        Student student = Student.colaborador(request.name(), request.email(), request.cargo(), request.area());
        ColaboradorDTO created = toDTO(save(student));
        // Como na criacao por /students: o cache do ranking precisa saber do novo registro.
        eventPublisher.publishEvent(new StudentScoreChangedEvent(created.id(), created.xpTotal()));
        return created;
    }

    private StudentEntity save(Student student) {
        try {
            return studentRepository.saveAndFlush(new StudentEntity(
                    student.getName(), student.getEmail(), student.getCargo(), student.getArea()));
        } catch (DataIntegrityViolationException violation) {
            if (studentRepository.existsByEmail(student.getEmail())) {
                throw new EmailAlreadyUsedException(student.getEmail(), violation);
            }
            throw violation;
        }
    }

    @Override
    public ColaboradorDTO get(Long id) {
        return studentRepository.findById(id)
                .map(ColaboradorService::toDTO)
                .orElseThrow(() -> new ColaboradorNotFoundException(id));
    }

    @Override
    public ColaboradorPageDTO list(int page, int size) {
        Page<StudentEntity> result = studentRepository.findAll(PageRequest.of(page, size, Sort.by("id")));
        return new ColaboradorPageDTO(result.stream().map(ColaboradorService::toDTO).toList(),
                page, size, result.getTotalElements(), result.getTotalPages());
    }

    private static ColaboradorDTO toDTO(StudentEntity entity) {
        return new ColaboradorDTO(entity.getId(), entity.getName(), entity.getEmail(), entity.getCargo(),
                entity.getArea(), entity.getXpTotal(), entity.getLevel());
    }
}
