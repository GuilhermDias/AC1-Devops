package org.example.ac1devops.treinamentos.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.example.ac1devops.treinamentos.internal.persistence.MensagemOutboxEntity;
import org.example.ac1devops.treinamentos.internal.persistence.MensagemOutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;

/** ADR-004 aplicado ao broker: so marca como publicada depois do confirm, e nunca desiste da mensagem. */
class TreinamentoOutboxRelayTest {

    private static final String PAYLOAD = "{\"treinamentoId\":7}";

    private final TreinamentoOutboxProperties properties = new TreinamentoOutboxProperties(
            Duration.ofSeconds(5), Duration.ofSeconds(60), Duration.ofSeconds(60), Duration.ofSeconds(5));
    private MensagemOutboxRepository outbox;
    private PublicadorDeMensagens publicador;
    private TreinamentoOutboxRelay relay;

    @BeforeEach
    void setUp() {
        outbox = mock(MensagemOutboxRepository.class);
        publicador = mock(PublicadorDeMensagens.class);
        relay = new TreinamentoOutboxRelay(outbox, publicador, properties);
        when(outbox.claim(eq(7L), any(), any())).thenReturn(1);
        when(outbox.findById(7L)).thenReturn(Optional.of(
                new MensagemOutboxEntity(Filas.SOLICITACOES, PAYLOAD, Instant.now())));
    }

    @Test
    void publicaEMarcaComoPublicadaDepoisDoConfirm() {
        relay.aoGravar(new MensagemGravada(7L));

        verify(publicador).publicar(Filas.SOLICITACOES, PAYLOAD, "treinamento-outbox-7");
        verify(outbox).markPublished(7L);
        verify(outbox, never()).markFailed(anyLong(), any(), anyString());
    }

    @Test
    void brokerForaDoArAdiaAMensagemSemMarcarComoPublicada() {
        doThrow(new IllegalStateException("Connection refused")).when(publicador).publicar(any(), any(), any());
        Instant antes = Instant.now();

        relay.aoGravar(new MensagemGravada(7L));

        ArgumentCaptor<Instant> proxima = ArgumentCaptor.forClass(Instant.class);
        verify(outbox).markFailed(eq(7L), proxima.capture(), eq("Connection refused"));
        assertThat(proxima.getValue()).isAfterOrEqualTo(antes.plusSeconds(5));
        verify(outbox, never()).markPublished(anyLong());
    }

    @Test
    void erroLongoOuSemMensagemCabeNaColuna() {
        doThrow(new IllegalStateException("x".repeat(300))).when(publicador).publicar(any(), any(), any());
        relay.aoGravar(new MensagemGravada(7L));
        verify(outbox).markFailed(eq(7L), any(), eq("x".repeat(255)));

        doThrow(new IllegalStateException()).when(publicador).publicar(any(), any(), any());
        relay.aoGravar(new MensagemGravada(7L));
        verify(outbox).markFailed(eq(7L), any(), eq("null"));
    }

    @Test
    void mensagemReservadaPorOutraThreadNaoEPublicada() {
        when(outbox.claim(eq(7L), any(), any())).thenReturn(0);

        relay.aoGravar(new MensagemGravada(7L));

        verifyNoInteractions(publicador);
        verify(outbox, never()).findById(any());
    }

    @Test
    void varreduraTentaCadaMensagemVencida() {
        when(outbox.findDueIds(any(), any(Pageable.class))).thenReturn(List.of(7L, 8L));

        relay.varrer();

        verify(outbox).claim(eq(8L), any(), any());
        verify(publicador).publicar(Filas.SOLICITACOES, PAYLOAD, "treinamento-outbox-7");
    }

    @ParameterizedTest(name = "{0} falhas: espera {1} s")
    @CsvSource({"0, 5", "1, 5", "2, 10", "3, 20", "4, 40", "5, 60", "100, 60"})
    void esperaDobraAteOTeto(int tentativas, long segundos) {
        assertThat(properties.espera(tentativas)).isEqualTo(Duration.ofSeconds(segundos));
    }
}
