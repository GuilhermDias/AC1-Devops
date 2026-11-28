package org.example.ac1devops.recomendacaorag.internal.domain;

import java.util.List;

public record RagRecommendation(
        List<CatalogCourse> courses, String justification, List<Snippet> sources, boolean degraded) {
}
