package org.example.ac1devops.recomendacaorag.internal.domain;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Cursos do cadastro citados pelo titulo nos trechos, na ordem em que aparecem. Com o catalogo inteiro,
 * o modelo pequeno ignorava os trechos e escolhia os primeiros da lista (medido, ADR-009).
 */
final class CitedCourses {

    private CitedCourses() {
    }

    static List<CatalogCourse> in(List<Snippet> snippets, List<CatalogCourse> catalog) {
        String text = normalize(snippets.stream().map(Snippet::text).collect(Collectors.joining("\n")));
        return catalog.stream()
                .map(course -> new Citation(course, position(normalize(course.title()), text)))
                .filter(citation -> citation.position() >= 0)
                .sorted(Comparator.comparingInt(Citation::position))
                .map(Citation::course)
                .toList();
    }

    /** Palavra inteira: o curso "Go" nao e citado por "Google". */
    private static int position(String title, String text) {
        Matcher matcher = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(title) + "(?![a-z0-9])").matcher(text);
        return matcher.find() ? matcher.start() : -1;
    }

    /** O cadastro inicial nao tem acentos, e os documentos tem. */
    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private record Citation(CatalogCourse course, int position) {
    }
}
