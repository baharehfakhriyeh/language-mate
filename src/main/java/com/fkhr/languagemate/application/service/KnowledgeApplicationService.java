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
import java.time.Instant;
import java.util.ArrayList;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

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

    public List<VocabularyResult> findVocabulary(int languageId, String wordTypeName, Long analysisId,
            Integer lessonNumber, String startDate, String endDate, String timezone, Integer maximumResults) {
        if (maximumResults != null && maximumResults < 1) {
            throw new IllegalArgumentException("Maximum vocabulary results must be greater than zero.");
        }
        if ((startDate == null) != (endDate == null) && endDate == null) {
            endDate = startDate;
        }
        if (startDate == null && endDate != null) {
            startDate = endDate;
        }
        ZoneId zone;
        try {
            if (timezone == null || timezone.isBlank()) {
                zone = ZoneId.of("UTC");
            } else {
                if (!ZoneId.getAvailableZoneIds().contains(timezone)) {
                    throw new IllegalArgumentException("Timezone must be a valid IANA timezone.");
                }
                zone = ZoneId.of(timezone);
            }
        } catch (java.time.DateTimeException invalidZone) {
            throw new IllegalArgumentException("Timezone must be a valid IANA timezone.", invalidZone);
        }
        Instant from = toStartInstant(startDate, zone);
        Instant before = toExclusiveEndInstant(endDate, zone);
        if (from != null && before.isBefore(from)) {
            throw new IllegalArgumentException("Vocabulary date range end must not be before its start.");
        }
        Long wordTypeId = wordTypeName == null || wordTypeName.isBlank()
                ? null : vocabularyManagement.resolveWordTypeId(wordTypeName);
        boolean recentFirst = maximumResults != null && startDate == null;
        List<Vocabulary> matches = vocabularyManagement.findByFilters(languageId, wordTypeId, analysisId,
                lessonNumber, from, before, recentFirst, maximumResults);
        List<VocabularyResult> results = new ArrayList<>(matches.size());
        for (Vocabulary match : matches) {
            results.add(VocabularyResult.from(match, vocabularyManagement.resolveWordTypeName(match.wordTypeId())));
        }
        return List.copyOf(results);
    }

    private Instant toStartInstant(String date, ZoneId zone) {
        try {
            return date == null ? null : parseDate(date).atStartOfDay(zone).toInstant();
        } catch (java.time.DateTimeException invalidDate) {
            throw new IllegalArgumentException("Dates must use ISO YYYY-MM-DD format.", invalidDate);
        }
    }

    private Instant toExclusiveEndInstant(String date, ZoneId zone) {
        try {
            return date == null ? null : parseDate(date).plusDays(1).atStartOfDay(zone).toInstant();
        } catch (java.time.DateTimeException invalidDate) {
            throw new IllegalArgumentException("Dates must use ISO YYYY-MM-DD format.", invalidDate);
        }
    }

    private LocalDate parseDate(String value) {
        String normalized = value.trim();
        try {
            return LocalDate.parse(normalized);
        } catch (DateTimeParseException ignored) {
            for (DateTimeFormatter formatter : List.of(
                    DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT),
                    DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT),
                    DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT))) {
                try {
                    return LocalDate.parse(normalized, formatter);
                } catch (DateTimeParseException ignoredFormat) {
                    // Try the next explicitly supported day-first format.
                }
            }
            throw new IllegalArgumentException("Dates must use ISO YYYY-MM-DD or a supported day-first date format.");
        }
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
