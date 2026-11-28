package org.example.ac1devops.progression.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.ac1devops.progression.api.ColaboradorDTO;
import org.example.ac1devops.progression.api.ColaboradorNotFoundException;
import org.example.ac1devops.progression.api.ColaboradorPageDTO;
import org.example.ac1devops.progression.api.CreateColaboradorRequestDTO;
import org.example.ac1devops.progression.api.EmailAlreadyUsedException;
import org.example.ac1devops.progression.api.Level;
import org.example.ac1devops.progression.api.StudentScoreChangedEvent;
import org.example.ac1devops.progression.internal.persistence.StudentEntity;
import org.example.ac1devops.progression.internal.persistence.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class ColaboradorServiceTest {

    private static final CreateColaboradorRequestDTO REQUEST =
            new CreateColaboradorRequestDTO(" Ana Souza ", "Ana@Empresa.COM", " Dev ", " TI ");

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private ColaboradorService service;

    @BeforeEach
    void setUp() {
        service = new ColaboradorService(studentRepository, eventPublisher);
    }

    @Test
    void deveCriarComDadosNormalizadosEPublicarPontuacao() {
        when(studentRepository.saveAndFlush(any(StudentEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ColaboradorDTO created = service.create(REQUEST);

        assertThat(created).isEqualTo(
                new ColaboradorDTO(null, "Ana Souza", "ana@empresa.com", "Dev", "TI", 0, Level.BRONZE));
        verify(eventPublisher).publishEvent(new StudentScoreChangedEvent(null, 0));
    }

    @Test
    void deveRecusarEmailRepetidoSemPublicarEvento() {
        when(studentRepository.saveAndFlush(any(StudentEntity.class)))
                .thenThrow(new DataIntegrityViolationException("uk_students_email"));

        when(studentRepository.existsByEmail("ana@empresa.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(REQUEST))
                .isInstanceOf(EmailAlreadyUsedException.class)
                .hasMessage("E-mail ja cadastrado: ana@empresa.com");
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void naoDeveConfundirOutraViolacaoComEmailRepetido() {
        DataIntegrityViolationException violation = new DataIntegrityViolationException("outra");
        when(studentRepository.saveAndFlush(any(StudentEntity.class))).thenThrow(violation);

        assertThatThrownBy(() -> service.create(REQUEST)).isSameAs(violation);
    }

    @Test
    void deveConsultarPorId() {
        when(studentRepository.findById(1L))
                .thenReturn(Optional.of(new StudentEntity("Ana", "ana@empresa.com", "Dev", "TI")));

        assertThat(service.get(1L).email()).isEqualTo("ana@empresa.com");
    }

    @Test
    void deveLancarExcecaoQuandoNaoExiste() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(99L)).isInstanceOf(ColaboradorNotFoundException.class);
    }

    @Test
    void deveListarPaginaOrdenadaPorIdIncluindoQuemNaoTemDadosDeCadastro() {
        PageRequest pageable = PageRequest.of(1, 2, Sort.by("id"));
        when(studentRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(new StudentEntity("Aluno antigo")), pageable, 3));

        ColaboradorPageDTO page = service.list(1, 2);

        assertThat(page.items()).containsExactly(
                new ColaboradorDTO(null, "Aluno antigo", null, null, null, 0, Level.BRONZE));
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
    }
}
