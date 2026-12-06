package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.knowledge.GrammarManagement;
import com.fkhr.languagemate.knowledge.VocabularyManagement;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.semantic.SemanticKnowledgeRetrieval;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/** Read-only application use cases for saved vocabulary and grammar. */
@Service
public class KnowledgeApplicationService {

    private final SettingsManagement settingsManagement;
    private final VocabularyManagement vocabularyManagement;
    private final GrammarManagement grammarManagement;
    private final SemanticKnowledgeRetrieval semanticRetrieval;

    public KnowledgeApplicationService(
            SettingsManagement settingsManagement,
            VocabularyManagement vocabularyManagement,
            GrammarManagement grammarManagement,
            SemanticKnowledgeRetrieval semanticRetrieval) {
        this.settingsManagement = Objects.requireNonNull(settingsManagement);
        this.vocabularyManagement = Objects.requireNonNull(vocabularyManagement);
        this.grammarManagement = Objects.requireNonNull(grammarManagement);
        this.semanticRetrieval = Objects.requireNonNull(semanticRetrieval);
    }

    public List<Vocabulary> findVocabulary(Long wordTypeId, Long analysisId, Integer lessonNumber) {
        return findVocabulary(settingsManagement.getActiveLanguageId(), wordTypeId, analysisId, lessonNumber);
    }

    public List<Vocabulary> findVocabulary(
            int languageId, Long wordTypeId, Long analysisId, Integer lessonNumber) {
        return findVocabulary(languageId, wordTypeId, analysisId, lessonNumber, null);
    }

    public List<Vocabulary> findVocabulary(
            int languageId,
            Long wordTypeId,
            Long analysisId,
            Integer lessonNumber,
            Integer maximumResults) {
        if (maximumResults != null && maximumResults < 1) {
            throw new IllegalArgumentException("Maximum vocabulary results must be greater than zero.");
        }
        List<Vocabulary> vocabulary = vocabularyManagement.findByFilters(
                languageId, wordTypeId, analysisId, lessonNumber);
        return maximumResults == null
                ? vocabulary
                : vocabulary.stream().limit(maximumResults).toList();
    }

    public List<Grammar> findGrammar(Long analysisId, Integer lessonNumber) {
        return findGrammar(settingsManagement.getActiveLanguageId(), analysisId, lessonNumber);
    }

    public List<Grammar> findGrammar(int languageId, Long analysisId, Integer lessonNumber) {
        return grammarManagement.findByFilters(languageId, analysisId, lessonNumber);
    }

    public List<Vocabulary> searchVocabulary(
            String query, Long wordTypeId, Long analysisId, Integer lessonNumber, int limit) {
        return searchVocabulary(settingsManagement.getActiveLanguageId(), query,
                wordTypeId, analysisId, lessonNumber, limit);
    }

    public List<Vocabulary> searchVocabulary(
            int languageId, String query, Long wordTypeId, Long analysisId, Integer lessonNumber, int limit) {
        return semanticRetrieval.searchVocabulary(query, languageId, wordTypeId, analysisId, lessonNumber, limit);
    }

    public List<Grammar> searchGrammar(String query, Long analysisId, Integer lessonNumber, int limit) {
        return searchGrammar(settingsManagement.getActiveLanguageId(), query, analysisId, lessonNumber, limit);
    }

    public List<Grammar> searchGrammar(
            int languageId, String query, Long analysisId, Integer lessonNumber, int limit) {
        return semanticRetrieval.searchGrammar(query, languageId, analysisId, lessonNumber, limit);
    }

    public List<DocumentChunk> searchDocumentChunks(
            String query,
            Long documentId,
            Long analysisId,
            Integer pageNumber,
            List<Integer> lessonNumbers,
            int limit) {
        return semanticRetrieval.searchDocumentChunks(
                query, documentId, analysisId, pageNumber, lessonNumbers, limit);
    }
}
