package org.example.ac1devops.recomendacaorag.internal.adapter.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;
import org.example.ac1devops.recomendacaorag.internal.domain.InstitutionalDocument;
import org.example.ac1devops.recomendacaorag.internal.domain.MarkdownChunker;
import org.example.ac1devops.recomendacaorag.internal.domain.RagUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

class ClasspathDocumentSourceTest {

    /** Confere tambem o empacotamento pelo Maven e se todo documento rende trechos. */
    @Test
    void deveLerOsDocumentosEmpacotados() {
        List<InstitutionalDocument> documents =
                new ClasspathDocumentSource(new PathMatchingResourcePatternResolver()).load();

        assertThat(documents).extracting(InstitutionalDocument::name).containsExactlyInAnyOrder(
                "catalogo-de-trilhas.md", "descricao-dos-cursos.md", "plano-de-carreira.md",
                "politica-de-capacitacao.md");
        assertThat(documents).allSatisfy(
                document -> assertThat(new MarkdownChunker(800).chunk(document)).isNotEmpty());
    }

    @Test
    void deveFicarIndisponivelSeALeituraFalhar() throws IOException {
        ResourcePatternResolver resources = mock(ResourcePatternResolver.class);
        when(resources.getResources(anyString())).thenThrow(new IOException("disco"));

        assertThatThrownBy(() -> new ClasspathDocumentSource(resources).load())
                .isInstanceOf(RagUnavailableException.class);
    }
}
