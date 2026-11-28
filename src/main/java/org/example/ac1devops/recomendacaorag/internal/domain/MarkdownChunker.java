package org.example.ac1devops.recomendacaorag.internal.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Divide um documento por secao ({@code ##}), e as secoes longas por paragrafo. Cada trecho repete o
 * titulo do documento e o da secao, para fazer sentido sozinho. O texto antes da primeira secao
 * (avisos e metadados) nao e indexado.
 */
public class MarkdownChunker {

    private final int maxChars;

    public MarkdownChunker(int maxChars) {
        this.maxChars = maxChars;
    }

    public List<Snippet> chunk(InstitutionalDocument document) {
        // A primeira parte e o preambulo, com o titulo na primeira linha.
        String[] parts = document.content().lines().collect(Collectors.joining("\n", "", "\n"))
                .split("(?m)^## ");
        String title = parts[0].lines().findFirst().orElse("").replaceFirst("^# *", "");
        List<Snippet> chunks = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            String[] section = parts[i].split("\n", 2);
            String heading = title + " - " + section[0].strip() + "\n";
            for (String body : splitByParagraph(section[1].strip())) {
                chunks.add(new Snippet(document.name(), heading + body));
            }
        }
        return chunks;
    }

    /** Um paragrafo nunca e cortado ao meio, mesmo que sozinho passe do limite. */
    private List<String> splitByParagraph(String body) {
        List<String> blocks = new ArrayList<>();
        String current = "";
        for (String paragraph : body.split("\n{2,}")) {
            if (current.isEmpty()) {
                current = paragraph;
            } else if (current.length() + paragraph.length() > maxChars) {
                blocks.add(current);
                current = paragraph;
            } else {
                current += "\n\n" + paragraph;
            }
        }
        blocks.add(current);
        blocks.removeIf(String::isBlank);
        return blocks;
    }
}
