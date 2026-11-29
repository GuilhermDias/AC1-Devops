package org.example.ac1devops.treinamentos.internal;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.ac1devops.treinamentos.api.MetricasDTO;
import org.example.ac1devops.treinamentos.api.SolicitacaoTreinamentoDTO;
import org.example.ac1devops.treinamentos.api.StatusTreinamento;
import org.example.ac1devops.treinamentos.api.TreinamentoDTO;
import org.example.ac1devops.treinamentos.api.TreinamentoNotFoundException;
import org.example.ac1devops.treinamentos.api.TreinamentosApi;
import org.example.ac1devops.treinamentos.internal.domain.CicloDoTreinamento;
import org.example.ac1devops.treinamentos.internal.persistence.MensagemOutboxEntity;
import org.example.ac1devops.treinamentos.internal.persistence.MensagemOutboxRepository;
import org.example.ac1devops.treinamentos.internal.persistence.TreinamentoEntity;
import org.example.ac1devops.treinamentos.internal.persistence.TreinamentoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Implementacao de {@link TreinamentosApi} e destino do status do worker. A solicitacao so toca o banco: a
 * resposta nao depende do broker nem do worker (RNF02).
 */
@Service
public class TreinamentoService implements TreinamentosApi {

    private static final Logger log = LoggerFactory.getLogger(TreinamentoService.class);
    static final int AMOSTRAS_PADRAO = 3000;
    static final int SEMENTE_PADRAO = 42;
    static final String PREFIXO_VERSAO = "logreg-sintetico-t";
    private static final int MAX_ERRO = 500;
    private static final SolicitacaoTreinamentoDTO SEM_CORPO = new SolicitacaoTreinamentoDTO(null, null, null);

    private final TreinamentoRepository treinamentos;
    private final MensagemOutboxRepository outbox;
    private final ApplicationEventPublisher eventos;
    private final ObjectMapper json;

    public TreinamentoService(TreinamentoRepository treinamentos, MensagemOutboxRepository outbox,
            ApplicationEventPublisher eventos, ObjectMapper json) {
        this.treinamentos = treinamentos;
        this.outbox = outbox;
        this.eventos = eventos;
        this.json = json;
    }

    /** Solicitacao e mensagem na mesma transacao: ou as duas existem, ou nenhuma (ADR-004). */
    @Override
    @Transactional
    public TreinamentoDTO solicitar(SolicitacaoTreinamentoDTO pedido) {
        SolicitacaoTreinamentoDTO valores = pedido == null ? SEM_CORPO : pedido;
        TreinamentoEntity treinamento = treinamentos.save(new TreinamentoEntity(
                valorOu(valores.amostras(), AMOSTRAS_PADRAO), valorOu(valores.semente(), SEMENTE_PADRAO), agora()));
        treinamento.definirVersao(valorOu(valores.versao(), PREFIXO_VERSAO + treinamento.getId()));

        // So os parametros do treino: nenhum dado de colaborador sai do Core (RNF03).
        Map<String, Object> mensagem = new LinkedHashMap<>();
        mensagem.put("treinamentoId", treinamento.getId());
        mensagem.put("versao", treinamento.getVersao());
        mensagem.put("amostras", treinamento.getAmostras());
        mensagem.put("semente", treinamento.getSemente());
        MensagemOutboxEntity gravada = outbox.save(
                new MensagemOutboxEntity(Filas.SOLICITACOES, json.writeValueAsString(mensagem), agora()));
        eventos.publishEvent(new MensagemGravada(gravada.getId()));
        log.info("Treinamento {} solicitado (versao {})", treinamento.getId(), treinamento.getVersao());
        return toDTO(treinamento);
    }

    @Override
    @Transactional(readOnly = true)
    public TreinamentoDTO consultar(Long id) {
        return treinamentos.findById(id).map(TreinamentoService::toDTO)
                .orElseThrow(() -> new TreinamentoNotFoundException(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TreinamentoDTO> listar() {
        return treinamentos.findTop100ByOrderByIdDesc().stream().map(TreinamentoService::toDTO).toList();
    }

    /**
     * Aplica o status do worker (RF05). Status de treinamento desconhecido, repetido depois do fim ou fora de
     * ordem e ignorado, e a mensagem e confirmada: reenvia-la nao mudaria nada.
     */
    @Transactional
    public void aplicar(AtualizacaoDeStatus atualizacao) {
        TreinamentoEntity treinamento = treinamentos.findById(atualizacao.treinamentoId()).orElse(null);
        if (treinamento == null) {
            log.warn("Status {} de um treinamento inexistente ignorado: {}",
                    atualizacao.status(), atualizacao.treinamentoId());
            return;
        }
        if (!CicloDoTreinamento.aceita(treinamento.getStatus(), atualizacao.status())) {
            log.info("Status {} ignorado: o treinamento {} esta {}",
                    atualizacao.status(), treinamento.getId(), treinamento.getStatus());
            return;
        }
        treinamento.avancar(atualizacao.status(), atualizacao.acuracia(), atualizacao.amostras(),
                truncar(atualizacao.erro()), agora());
        log.info("Treinamento {} passou para {}", treinamento.getId(), atualizacao.status());
    }

    private static <T> T valorOu(T valor, T padrao) {
        return valor == null ? padrao : valor;
    }

    private static String truncar(String erro) {
        return erro == null ? null : erro.substring(0, Math.min(erro.length(), MAX_ERRO));
    }

    /** Microssegundos, a precisao do Postgres: o POST e o GET seguintes devolvem o mesmo instante. */
    private static Instant agora() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static TreinamentoDTO toDTO(TreinamentoEntity entity) {
        MetricasDTO metricas = entity.getStatus() == StatusTreinamento.CONCLUIDO
                ? new MetricasDTO(entity.getAcuracia(), entity.getAmostrasTreinadas())
                : null;
        return new TreinamentoDTO(entity.getId(), entity.getStatus(), entity.getVersao(), entity.getAmostras(),
                entity.getSemente(), metricas, entity.getErro(), entity.getSolicitadoEm(), entity.getIniciadoEm(),
                entity.getFinalizadoEm());
    }
}
