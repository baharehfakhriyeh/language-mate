package com.fkhr.languagemate.semantic;

import com.fkhr.languagemate.integration.ai.AiEmbedding;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.semantic.repository.GrammarSemanticSearchRepository;
import com.fkhr.languagemate.semantic.repository.DocumentChunkSemanticSearchRepository;
import com.fkhr.languagemate.semantic.repository.VocabularySemanticSearchRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SemanticKnowledgeRetrieval {

    private final AiEmbedding aiEmbedding;
    private final VocabularySemanticSearchRepository vocabularySearchRepository;
    private final GrammarSemanticSearchRepository grammarSearchRepository;
    private final DocumentChunkSemanticSearchRepository documentChunkSearchRepository;

    public SemanticKnowledgeRetrieval(
            AiEmbedding aiEmbedding,
            VocabularySemanticSearchRepository vocabularySearchRepository,
            GrammarSemanticSearchRepository grammarSearchRepository,
            DocumentChunkSemanticSearchRepository documentChunkSearchRepository) {
        this.aiEmbedding = aiEmbedding;
        this.vocabularySearchRepository = vocabularySearchRepository;
        this.grammarSearchRepository = grammarSearchRepository;
        this.documentChunkSearchRepository = documentChunkSearchRepository;
    }

    public List<Vocabulary> searchVocabulary(
            String query,
            int languageId,
            Long wordTypeId,
            Long analysisId,
            Integer lessonNumber,
            int limit) {
        return vocabularySearchRepository.findSimilar(
                aiEmbedding.embed(validateQuery(query)), languageId, wordTypeId, analysisId, lessonNumber, limit);
    }

    public List<Grammar> searchGrammar(
            String query,
            int languageId,
            Long analysisId,
            Integer lessonNumber,
            int limit) {
        return grammarSearchRepository.findSimilar(
                aiEmbedding.embed(validateQuery(query)), languageId, analysisId, lessonNumber, limit);
    }

    public List<DocumentChunk> searchDocumentChunks(
            String query,
            Long documentId,
            Long analysisId,
            Integer pageNumber,
            List<Integer> lessonNumbers,
            int limit) {
        validatePositiveFilter(documentId, "document ID");
        validatePositiveFilter(analysisId, "analysis ID");
        if (pageNumber != null && pageNumber < 1) {
            throw new IllegalArgumentException("Page number must be greater than zero.");
        }
        if (lessonNumbers != null && lessonNumbers.stream().anyMatch(
                lessonNumber -> lessonNumber == null || lessonNumber < 1)) {
            throw new IllegalArgumentException("Lesson numbers must be greater than zero.");
        }
        if (limit <= 0) {
            throw new IllegalArgumentException("Search limit must be greater than zero.");
        }
        String validQuery = validateQuery(query);
        try {
            return documentChunkSearchRepository.findSimilar(
                    aiEmbedding.embed(validQuery), documentId, analysisId, pageNumber, lessonNumbers, limit);
        } catch (RuntimeException retrievalFailure) {
            throw new DocumentContentRetrievalException(retrievalFailure);
        }
    }

    private void validatePositiveFilter(Long value, String name) {
        if (value != null && value < 1) {
            throw new IllegalArgumentException(name + " must be greater than zero.");
        }
    }

    private String validateQuery(String query) {
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Semantic search query must not be blank.");
        }
        return query;
    }
}
