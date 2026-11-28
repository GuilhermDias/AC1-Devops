package org.example.ac1devops.recomendacaorag.internal.domain;

import java.util.List;

/** Resposta do modelo, ainda sem conferencia contra o cadastro. */
public record LlmAnswer(List<String> courseIds, String justification) {
}
