package org.example.ac1devops.recomendacaorag.internal.adapter.document;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.example.ac1devops.recomendacaorag.internal.domain.DocumentSourcePort;
import org.example.ac1devops.recomendacaorag.internal.domain.InstitutionalDocument;
import org.example.ac1devops.recomendacaorag.internal.domain.RagUnavailableException;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

/** Documentos de {@code docs/institucionais}, empacotados no jar pelo build. */
@Component
public class ClasspathDocumentSource implements DocumentSourcePort {

    private static final String LOCATION = "classpath*:institucionais/*.md";

    private final ResourcePatternResolver resources;

    public ClasspathDocumentSource(ResourcePatternResolver resources) {
        this.resources = resources;
    }

    @Override
    public List<InstitutionalDocument> load() {
        try {
            List<InstitutionalDocument> documents = new ArrayList<>();
            for (Resource resource : resources.getResources(LOCATION)) {
                documents.add(new InstitutionalDocument(
                        resource.getFilename(), resource.getContentAsString(StandardCharsets.UTF_8)));
            }
            return documents;
        } catch (IOException failure) {
            throw new RagUnavailableException(failure);
        }
    }
}
