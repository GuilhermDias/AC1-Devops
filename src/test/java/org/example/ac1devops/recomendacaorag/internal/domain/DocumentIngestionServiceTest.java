package org.example.ac1devops.recomendacaorag.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DocumentIngestionServiceTest {

    private static List<Snippet> chunk(int maxChars, String content) {
        return new MarkdownChunker(maxChars).chunk(new InstitutionalDocument("doc.md", content));
    }

    @Test
    void deveDividirPorSecaoRepetindoTituloEIgnorandoOPreambulo() {
        assertThat(chunk(800, "# Titulo\r\n\r\n> Aviso\r\n\r\n## Um\r\n\r\nTexto um.\r\n\r\n## Dois\r\nTexto dois."))
                .containsExactly(
                        new Snippet("doc.md", "Titulo - Um\nTexto um."),
                        new Snippet("doc.md", "Titulo - Dois\nTexto dois."));
    }

    @Test
    void deveDividirSecaoLongaPorParagrafoSemCortarParagrafo() {
        assertThat(chunk(12, "# T\n## S\naaaa\n\nbbbb\n\ncccccccccccccccccc\n\ndd"))
                .extracting(Snippet::text)
                .containsExactly("T - S\naaaa\n\nbbbb", "T - S\ncccccccccccccccccc", "T - S\ndd");
    }

    @Test
    void deveIgnorarSecaoVaziaEDocumentoSemSecao() {
        assertThat(chunk(800, "# T\n## Vazia\n")).isEmpty();
        assertThat(chunk(800, "texto solto")).isEmpty();
        assertThat(chunk(800, "## S\nTexto")).extracting(Snippet::text).containsExactly(" - S\nTexto");
    }

    @Test
    void deveSubstituirOIndicePelosTrechosLidos() {
        List<Snippet> index = new ArrayList<>();
        DocumentIngestionService service = new DocumentIngestionService(
                () -> List.of(new InstitutionalDocument("a.md", "# A\n## 1\nx\n## 2\ny"),
                        new InstitutionalDocument("b.md", "# B\n## 1\nz")),
                new MarkdownChunker(800), index::addAll);

        assertThat(service.ingest()).isEqualTo(new IngestionResult(2, 3));
        assertThat(index).extracting(Snippet::document).containsExactly("a.md", "a.md", "b.md");
    }

    @Test
    void naoDeveApagarOIndiceSemDocumentos() {
        DocumentIngestionService service = new DocumentIngestionService(List::of, new MarkdownChunker(800),
                snippets -> {
                    throw new AssertionError("o indice nao devia ser tocado");
                });

        assertThatThrownBy(service::ingest).isInstanceOf(RagUnavailableException.class);
    }
}
