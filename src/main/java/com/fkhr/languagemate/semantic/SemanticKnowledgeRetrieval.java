package com.fkhr.languagemate.semantic;

import com.fkhr.languagemate.integration.ai.AiEmbedding;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.semantic.repository.GrammarSemanticSearchRepository;
import com.fkhr.languagemate.semantic.repository.VocabularySemanticSearchRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SemanticKnowledgeRetrieval {

    private final AiEmbedding aiEmbedding;
    private final VocabularySemanticSearchRepository vocabularySearchRepository;
    private final GrammarSemanticSearchRepository grammarSearchRepository;

    public SemanticKnowledgeRetrieval(
            AiEmbedding aiEmbedding,
            VocabularySemanticSearchRepository vocabularySearchRepository,
            GrammarSemanticSearchRepository grammarSearchRepository) {
        this.aiEmbedding = aiEmbedding;
        this.vocabularySearchRepository = vocabularySearchRepository;
        this.grammarSearchRepository = grammarSearchRepository;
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

    private String validateQuery(String query) {
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Semantic search query must not be blank.");
        }
        return query;
    }
}
