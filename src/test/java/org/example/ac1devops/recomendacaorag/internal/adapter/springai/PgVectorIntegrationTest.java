package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Duration;
import java.util.List;
import org.example.ac1devops.recomendacaorag.internal.domain.Snippet;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.DockerClientFactory;

/**
 * pgvector real, com embeddings falsos: testa o que o vector store em memoria nao alcanca (esquema,
 * upsert e exclusao por metadado em SQL). Ignorado se nao houver Docker.
 */
class PgVectorIntegrationTest {

    private static final Snippet QA = new Snippet("trilhas.md", "Trilha de qualidade");
    private static final Snippet DEVOPS = new Snippet("politica.md", "Trilha de devops");
    private static final GenericContainer<?> POSTGRES = new GenericContainer<>("pgvector/pgvector:pg16")
            .withExposedPorts(5432)
            .withEnv("POSTGRES_PASSWORD", "postgres")
            // O Postgres reinicia uma vez depois de inicializar: so a segunda mensagem vale.
            .waitingFor(Wait.forLogMessage(".*ready to accept connections.*", 2));

    @BeforeAll
    static void startPostgres() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker indisponivel");
        POSTGRES.start();
    }

    @AfterAll
    static void stopPostgres() {
        POSTGRES.stop();
    }

    @Test
    void deveGravarBuscarETrocarOsTrechos() throws Exception {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/postgres",
                "postgres", "postgres"));
        PgVectorStore store = PgVectorStore.builder(jdbc, new FakeEmbeddingModel())
                .dimensions(OllamaStub.DIMENSIONS)
                .initializeSchema(true)
                .build();
        store.afterPropertiesSet();
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("vectorStore", store);
        OllamaGuard guard = new OllamaGuard(
                new OllamaProperties(Duration.ofSeconds(1), Duration.ofSeconds(1), 3, Duration.ofSeconds(30)));
        var index = new SpringAiDocumentIndexAdapter(beans.getBeanProvider(VectorStore.class), guard);
        var retriever = new SpringAiRetrieverAdapter(beans.getBeanProvider(VectorStore.class), guard);

        index.replaceAll(List.of(QA, DEVOPS));
        index.replaceAll(List.of(QA, DEVOPS));
        assertThat(retriever.retrieve("qualidade", 10)).containsExactly(QA, DEVOPS);

        index.replaceAll(List.of(DEVOPS));
        assertThat(retriever.retrieve("qualidade", 10)).containsExactly(DEVOPS);
    }
}
