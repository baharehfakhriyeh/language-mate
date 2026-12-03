package com.fkhr.languagemate.application.workflow.documentanalysis;

import com.fkhr.languagemate.document.processing.PreparedDocumentChunk;

import java.util.List;

/** In-memory, validated analysis data with vectors ready for a later approval workflow. */
public record PreparedDocumentAnalysis(
        int languageId,
        List<PreparedVocabulary> vocabulary,
        List<PreparedGrammar> grammar,
        List<EmbeddedDocumentChunk> chunks) {

    public PreparedDocumentAnalysis {
        vocabulary = List.copyOf(vocabulary);
        grammar = List.copyOf(grammar);
        chunks = List.copyOf(chunks);
    }

    public record PreparedVocabulary(
            String word,
            String wordType,
            String article,
            String pluralForm,
            List<String> translations,
            List<String> examples,
            float[] embedding,
            String embeddingModel) {

        public PreparedVocabulary {
            translations = List.copyOf(translations);
            examples = List.copyOf(examples);
            embedding = embedding.clone();
        }

        @Override
        public float[] embedding() {
            return embedding.clone();
        }
    }

    public record PreparedGrammar(
            String title,
            String explanation,
            float[] embedding,
            String embeddingModel) {

        public PreparedGrammar {
            embedding = embedding.clone();
        }

        @Override
        public float[] embedding() {
            return embedding.clone();
        }
    }

    public record EmbeddedDocumentChunk(PreparedDocumentChunk source, float[] embedding, String embeddingModel) {

        public EmbeddedDocumentChunk {
            embedding = embedding.clone();
        }

        @Override
        public float[] embedding() {
            return embedding.clone();
        }
    }
}
