package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.knowledge.model.Vocabulary;

import java.time.Instant;
import java.util.List;

/** Vocabulary representation for agent responses with a readable word type. */
public record VocabularyResult(
        Long id,
        String wordType,
        String word,
        String article,
        String pluralForm,
        List<String> translations,
        List<String> examples,
        Instant createdAt) {

    public static VocabularyResult from(Vocabulary vocabulary, String wordType) {
        return new VocabularyResult(vocabulary.id(), wordType, vocabulary.word(), vocabulary.article(),
                vocabulary.pluralForm(), vocabulary.translations(), vocabulary.examples(), vocabulary.createdAt());
    }
}
