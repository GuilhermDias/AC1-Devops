package org.example.ac1devops.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import java.util.List;
import org.springframework.data.repository.Repository;
import org.springframework.web.bind.annotation.RestController;

/**
 * Regras do Monolito Modular (ADR-001) verificadas a cada build. Cada modulo de
 * {@link #MODULES} e um pacote {@code org.example.ac1devops.<modulo>} com {@code api/} publica e
 * {@code internal/} privada; o restante do sistema so enxerga a {@code api/} de cada modulo.
 * Um modulo novo so precisa ser acrescentado a {@link #MODULES} (e as camadas, em
 * {@link #camadasRespeitadas}).
 */
@AnalyzeClasses(packages = "org.example.ac1devops", importOptions = ImportOption.DoNotIncludeTests.class)
class ModularArchitectureTest {

    private static final String ROOT = "org.example.ac1devops";

    static final List<String> MODULES = List.of(
            "progression", "ranking", "conquistas", "recomendacao", "cursos", "notificacoes", "iot",
            "recomendacaorag", "competencias", "treinamentos");

    private static String module(String name) {
        return ROOT + "." + name + "..";
    }

    private static String api(String name) {
        return ROOT + "." + name + ".api..";
    }

    private static String internal(String name) {
        return ROOT + "." + name + ".internal..";
    }

    @ArchTest
    static void ninguemForaDoModuloAcessaInternal(JavaClasses classes) {
        for (String name : MODULES) {
            noClasses()
                    .that().resideOutsideOfPackage(module(name))
                    .should().dependOnClassesThat().resideInAPackage(internal(name))
                    .because("o restante do sistema deve usar apenas a API publica do modulo " + name)
                    .check(classes);
        }
    }

    @ArchTest
    static void apiDoModuloNaoDependeDeInternal(JavaClasses classes) {
        for (String name : MODULES) {
            noClasses()
                    .that().resideInAPackage(api(name))
                    .should().dependOnClassesThat().resideInAPackage(ROOT + "..internal..")
                    .because("o contrato publico de " + name + " nao pode vazar detalhes de implementacao")
                    .check(classes);
        }
    }

    @ArchTest
    static void todoCodigoPertenceAUmModuloOuAoWebConfig(JavaClasses classes) {
        String[] allowed = new String[MODULES.size() + 3];
        allowed[0] = ROOT;
        allowed[1] = ROOT + ".web..";
        allowed[2] = ROOT + ".config..";
        for (int i = 0; i < MODULES.size(); i++) {
            allowed[i + 3] = module(MODULES.get(i));
        }
        classes()
                .should().resideInAnyPackage(allowed)
                .because("nao pode sobrar pacote legado por camada tecnica (service, repository, entity, dto...)")
                .check(classes);
    }

    @ArchTest
    static final ArchRule camadasRespeitadas = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Web").definedBy(ROOT + ".web..")
            .layer("ProgressionApi").definedBy(api("progression"))
            .layer("ProgressionInternal").definedBy(internal("progression"))
            .layer("RankingApi").definedBy(api("ranking"))
            .layer("RankingInternal").definedBy(internal("ranking"))
            .layer("ConquistasApi").definedBy(api("conquistas"))
            .layer("ConquistasInternal").definedBy(internal("conquistas"))
            .layer("RecomendacaoApi").definedBy(api("recomendacao"))
            .layer("RecomendacaoInternal").definedBy(internal("recomendacao"))
            .layer("CursosApi").definedBy(api("cursos"))
            .layer("CursosInternal").definedBy(internal("cursos"))
            .layer("NotificacoesApi").definedBy(api("notificacoes"))
            .layer("NotificacoesInternal").definedBy(internal("notificacoes"))
            .layer("IotApi").definedBy(api("iot"))
            .layer("IotInternal").definedBy(internal("iot"))
            .layer("RecomendacaoRagApi").definedBy(api("recomendacaorag"))
            .layer("RecomendacaoRagInternal").definedBy(internal("recomendacaorag"))
            .layer("CompetenciasApi").definedBy(api("competencias"))
            .layer("CompetenciasInternal").definedBy(internal("competencias"))
            .layer("TreinamentosApi").definedBy(api("treinamentos"))
            .layer("TreinamentosInternal").definedBy(internal("treinamentos"))
            .layer("Config").definedBy(ROOT + ".config..")
            .whereLayer("Web").mayNotBeAccessedByAnyLayer()
            .whereLayer("Config").mayNotBeAccessedByAnyLayer()
            .whereLayer("ProgressionInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("RankingInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("ConquistasInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("RecomendacaoInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("CursosInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("NotificacoesInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("IotInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("RecomendacaoRagInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("CompetenciasInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("TreinamentosInternal").mayNotBeAccessedByAnyLayer()
            .whereLayer("ProgressionApi").mayOnlyBeAccessedByLayers(
                    "Web", "ProgressionInternal", "RankingApi", "RankingInternal", "ConquistasInternal",
                    "RecomendacaoInternal", "CursosApi", "CursosInternal", "NotificacoesInternal",
                    "IotInternal", "RecomendacaoRagInternal", "CompetenciasInternal")
            .whereLayer("RankingApi").mayOnlyBeAccessedByLayers("Web", "RankingInternal")
            .whereLayer("ConquistasApi").mayOnlyBeAccessedByLayers("Web", "ConquistasInternal")
            .whereLayer("RecomendacaoApi").mayOnlyBeAccessedByLayers(
                    "Web", "RecomendacaoInternal", "RecomendacaoRagInternal")
            .whereLayer("CursosApi").mayOnlyBeAccessedByLayers(
                    "Web", "CursosInternal", "NotificacoesInternal", "IotInternal", "RecomendacaoRagInternal")
            .whereLayer("NotificacoesApi").mayOnlyBeAccessedByLayers("Web", "NotificacoesInternal")
            .whereLayer("IotApi").mayOnlyBeAccessedByLayers("Web", "IotInternal")
            .whereLayer("RecomendacaoRagApi").mayOnlyBeAccessedByLayers("Web", "RecomendacaoRagInternal")
            .whereLayer("CompetenciasApi").mayOnlyBeAccessedByLayers("Web", "CompetenciasInternal")
            .whereLayer("TreinamentosApi").mayOnlyBeAccessedByLayers("Web", "TreinamentosInternal");

    @ArchTest
    static final ArchRule progressionNaoConheceOutrosModulos = noClasses()
            .that().resideInAPackage(module("progression"))
            .should().dependOnClassesThat().resideInAnyPackage(
                    module("ranking"), module("conquistas"), module("recomendacao"),
                    module("cursos"), module("notificacoes"), module("iot"), module("recomendacaorag"),
                    module("competencias"), module("treinamentos"))
            .because("os outros modulos dependem de progression (pela api e por eventos), nunca o contrario");

    @ArchTest
    static final ArchRule dominioSemFrameworkNemAdapters = noClasses()
            .that().resideInAPackage(ROOT + "..internal.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta.persistence..", "org.hibernate..", "io.micrometer..",
                    ROOT + "..persistence..", ROOT + "..adapter..")
            .because("as regras de negocio sao POJOs puros, independentes de Spring, de JPA, de metricas e dos adapters");

    /** Inversao de dependencia do ADR-002: os adapters conhecem a porta, nunca o contrario. */
    @ArchTest
    static void nadaDependeDosAdapters(JavaClasses classes) {
        for (String name : List.of(
                "conquistas", "recomendacao", "notificacoes", "iot", "recomendacaorag", "competencias",
                "treinamentos")) {
            noClasses()
                    .that().resideOutsideOfPackage(internal(name) + "adapter..")
                    .should().dependOnClassesThat().resideInAPackage(internal(name) + "adapter..")
                    .because("o acesso aos adapters e sempre pela porta, resolvida pelo Spring")
                    .check(classes);
        }
    }

    /** ADR-003: o fluxo essencial nao pode depender de IA, nem indiretamente pelo codigo. */
    @ArchTest
    static final ArchRule fluxoEssencialNaoConheceRecomendacao = noClasses()
            .that().resideInAnyPackage(module("ranking"), module("conquistas"), module("cursos"))
            .should().dependOnClassesThat().resideInAnyPackage(module("recomendacao"), module("recomendacaorag"))
            .because("a indisponibilidade do servico de IA nao pode alcancar o fluxo essencial");

    /**
     * RF02 e ADR-003: a queda do servico de ML nao pode alcancar cadastro, XP, ranking e cursos. Os modulos
     * de recomendacao ficam de fora: ja sao degradaveis e podem usar o nivel de competencia (RF03).
     */
    @ArchTest
    static final ArchRule fluxoEssencialNaoConheceCompetencias = noClasses()
            .that().resideInAnyPackage(module("progression"), module("ranking"), module("conquistas"),
                    module("cursos"), module("notificacoes"), module("iot"))
            .should().dependOnClassesThat().resideInAPackage(module("competencias"))
            .because("a classificacao por ML e opcional para o fluxo essencial");

    /** RF02: trocar o protocolo ou o servico de ML so mexe no adapter. */
    @ArchTest
    static final ArchRule soOAdapterDeCompetenciasFalaHttp = noClasses()
            .that().resideInAPackage(module("competencias"))
            .and().resideOutsideOfPackage(internal("competencias") + "adapter.http..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "java.net.http..", "org.springframework.web.client..", "org.springframework.http..",
                    "io.github.resilience4j..")
            .because("o restante do modulo conhece so a ClassificacaoPort");

    /**
     * RF05, RNF02 e ADR-011: o retreino e assincrono e opcional. Nem o fluxo essencial nem a classificacao (RF02)
     * dependem dele, entao o broker ou o worker fora do ar nao os alcanca.
     */
    @ArchTest
    static final ArchRule ninguemDependeDeTreinamentos = noClasses()
            .that().resideInAnyPackage(module("progression"), module("ranking"), module("conquistas"),
                    module("cursos"), module("notificacoes"), module("iot"), module("competencias"),
                    module("recomendacao"), module("recomendacaorag"))
            .should().dependOnClassesThat().resideInAPackage(module("treinamentos"))
            .because("so o web usa a API de treinamentos");

    /** ADR-011: so o adapter amqp de treinamentos conhece o RabbitMQ; trocar o broker nao afeta o restante. */
    @ArchTest
    static final ArchRule soOAdapterDeTreinamentosConheceAmqp = noClasses()
            .that().resideOutsideOfPackage(internal("treinamentos") + "adapter.amqp..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.amqp..", "com.rabbitmq..")
            .because("a outbox e o servico conhecem so a porta PublicadorDeMensagens");

    /** ADR-004: quem conclui o curso nao conhece os consumidores do evento. */
    @ArchTest
    static final ArchRule cursosNaoConheceNotificacoes = noClasses()
            .that().resideInAPackage(module("cursos"))
            .should().dependOnClassesThat().resideInAPackage(module("notificacoes"))
            .because("a conclusao do curso nao pode depender do consumidor do evento");

    /** ADR-005: o Core nao conhece dispositivos nem o broker: so o modulo iot fala MQTT. */
    @ArchTest
    static final ArchRule soOAdapterDeIotConheceMqtt = noClasses()
            .that().resideOutsideOfPackage(internal("iot") + "adapter.mqtt..")
            .should().dependOnClassesThat().resideInAPackage("org.eclipse.paho..")
            .because("trocar o protocolo dos dispositivos nao pode afetar o restante do Core");

    /** ADR-009: o Spring AI e detalhe dos adapters de RAG. */
    @ArchTest
    static final ArchRule soOsAdaptersDeRagConhecemSpringAi = noClasses()
            .that().resideOutsideOfPackage(internal("recomendacaorag") + "adapter..")
            .should().dependOnClassesThat().resideInAPackage("org.springframework.ai..")
            .because("trocar a biblioteca, o modelo ou o vector store nao pode afetar a regra de recomendacao");

    /** ADR-009: quem define as portas e o dominio. */
    @ArchTest
    static final ArchRule portasDeRagFicamNoDominio = classes()
            .that().resideInAPackage(module("recomendacaorag")).and().haveSimpleNameEndingWith("Port")
            .should().beInterfaces().andShould().resideInAPackage(internal("recomendacaorag") + "domain..")
            .because("os adapters implementam as portas do dominio, nunca o contrario");

    /** ADR-009: a recomendacao por RAG usa a lista de populares da outra, que nao pode depender dela. */
    @ArchTest
    static final ArchRule recomendacaoNaoConheceRag = noClasses()
            .that().resideInAPackage(module("recomendacao"))
            .should().dependOnClassesThat().resideInAPackage(module("recomendacaorag"))
            .because("o modo degradado nao pode depender do RAG");

    /** ADR-004: o consumidor so conhece o evento publicado, nao a outbox nem a transacao de conclusao. */
    @ArchTest
    static final ArchRule notificacoesSoConheceAApiDeCursos = noClasses()
            .that().resideInAPackage(module("notificacoes"))
            .should().dependOnClassesThat().resideInAPackage(internal("cursos"))
            .because("o consumidor recebe apenas CursoConcluidoEvent");

    /** RF01: o cadastro em banco e detalhe do modulo, e os outros so o alcancam pela api. */
    @ArchTest
    static final ArchRule entidadesFicamNaPersistenciaDoModulo = classes()
            .that().areAnnotatedWith(Entity.class)
            .should().resideInAPackage(ROOT + ".*.internal..persistence..")
            .because("o modelo de banco e privado do modulo");

    @ArchTest
    static final ArchRule repositoriosFicamNaPersistenciaDoModulo = classes()
            .that().areAssignableTo(Repository.class)
            .should().resideInAPackage(ROOT + ".*.internal..persistence..")
            .because("o acesso ao banco e privado do modulo");

    /** RF01: os contratos expostos nao carregam detalhe de banco nem de HTTP. */
    @ArchTest
    static final ArchRule apiDosModulosSemBancoNemHttp = noClasses()
            .that().resideInAPackage(ROOT + ".*.api..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "jakarta.persistence..", "org.hibernate..", "org.springframework.data.jpa..",
                    "org.springframework.web..", "org.springframework.http..")
            .because("a api publica e consumida por outros modulos, e nao so pelo HTTP");

    /** RF01: regra de negocio nao conhece o formato das requisicoes. */
    @ArchTest
    static final ArchRule dominioSemValidacaoNemSwagger = noClasses()
            .that().resideInAPackage(ROOT + "..internal.domain..")
            .should().dependOnClassesThat().resideInAnyPackage("jakarta.validation..", "io.swagger..")
            .because("Bean Validation e Swagger descrevem a entrada HTTP, nao o dominio");

    /** RF01: o web fala com os cadastros pelas fachadas, sem acesso direto a dados. */
    @ArchTest
    static final ArchRule webNaoAcessaBanco = noClasses()
            .that().resideInAPackage(ROOT + ".web..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "jakarta.persistence..", "org.hibernate..", "org.springframework.data.jpa..")
            .because("o acesso a dados pertence aos modulos");

    @ArchTest
    static final ArchRule controllersFicamNaCamadaWeb = classes()
            .that().areAnnotatedWith(RestController.class)
            .should().resideInAPackage(ROOT + ".web..");

    @ArchTest
    static final ArchRule semCiclosEntrePacotes = slices()
            .matching(ROOT + ".(**)")
            .should().beFreeOfCycles();
}
