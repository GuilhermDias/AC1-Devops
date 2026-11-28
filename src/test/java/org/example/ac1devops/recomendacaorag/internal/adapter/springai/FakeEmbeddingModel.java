package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/** Embeddings deterministicos, com a dimensao do modelo real: uma direcao para "qualidade" e outra para "devops". */
class FakeEmbeddingModel implements EmbeddingModel {

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> embeddings = new ArrayList<>();
        for (String text : request.getInstructions()) {
            embeddings.add(new Embedding(vector(text), embeddings.size()));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        return vector(document.getText());
    }

    private static float[] vector(String text) {
        float[] vector = new float[OllamaStub.DIMENSIONS];
        vector[0] = 0.1f;
        vector[1] = text.contains("qualidade") ? 1 : 0;
        vector[2] = text.contains("devops") ? 1 : 0;
        return vector;
    }
}
