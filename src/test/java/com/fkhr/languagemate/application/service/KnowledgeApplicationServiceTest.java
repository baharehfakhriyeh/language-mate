package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.knowledge.GrammarManagement;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.VocabularyManagement;
import com.fkhr.languagemate.semantic.SemanticKnowledgeRetrieval;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assertions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class KnowledgeApplicationServiceTest {

    @Test
    void givenFilters_whenFindingKnowledge_thenUsesActiveLanguageAndExistingManagement() {
        SettingsManagement settings = mock(SettingsManagement.class);
        VocabularyManagement vocabulary = mock(VocabularyManagement.class);
        GrammarManagement grammar = mock(GrammarManagement.class);
        SemanticKnowledgeRetrieval semantic = mock(SemanticKnowledgeRetrieval.class);
        when(settings.getActiveLanguageId()).thenReturn(2);
        when(vocabulary.findByFilters(2, 7L, 9L, 3)).thenReturn(List.of());
        when(grammar.findByFilters(2, 9L, 3)).thenReturn(List.of());
        KnowledgeApplicationService service = new KnowledgeApplicationService(settings, vocabulary, grammar, semantic);

        assertThat(service.findVocabulary(7L, 9L, 3)).isEmpty();
        assertThat(service.findGrammar(9L, 3)).isEmpty();

        verify(vocabulary).findByFilters(2, 7L, 9L, 3);
        verify(grammar).findByFilters(2, 9L, 3);
        verifyNoInteractions(semantic);
    }

    @Test
    void givenSemanticQueries_whenSearching_thenUsesActiveLanguageAndExistingRetrieval() {
        SettingsManagement settings = mock(SettingsManagement.class);
        VocabularyManagement vocabulary = mock(VocabularyManagement.class);
        GrammarManagement grammar = mock(GrammarManagement.class);
        SemanticKnowledgeRetrieval semantic = mock(SemanticKnowledgeRetrieval.class);
        when(settings.getActiveLanguageId()).thenReturn(1);
        when(semantic.searchVocabulary("reisen", 1, 4L, null, 2, 5)).thenReturn(List.of());
        when(semantic.searchGrammar("past tense", 1, null, 2, 5)).thenReturn(List.of());
        KnowledgeApplicationService service = new KnowledgeApplicationService(settings, vocabulary, grammar, semantic);

        assertThat(service.searchVocabulary("reisen", 4L, null, 2, 5)).isEmpty();
        assertThat(service.searchGrammar("past tense", null, 2, 5)).isEmpty();

        verify(semantic).searchVocabulary("reisen", 1, 4L, null, 2, 5);
        verify(semantic).searchGrammar("past tense", 1, null, 2, 5);
        verifyNoInteractions(vocabulary, grammar);
    }

    @Test
    void givenDocumentQueryAndFilters_whenSearchingContent_thenDelegatesToSemanticRetrieval() {
        SettingsManagement settings = mock(SettingsManagement.class);
        VocabularyManagement vocabulary = mock(VocabularyManagement.class);
        GrammarManagement grammar = mock(GrammarManagement.class);
        SemanticKnowledgeRetrieval semantic = mock(SemanticKnowledgeRetrieval.class);
        List<Integer> lessons = List.of(2, 3);
        List<DocumentChunk> expected = List.of(new DocumentChunk(
                8L, 5L, "passage", new float[0], "test", 0, 4, lessons, null));
        when(semantic.searchDocumentChunks("past tense", 9L, 5L, 4, lessons, 6)).thenReturn(expected);
        KnowledgeApplicationService service = new KnowledgeApplicationService(settings, vocabulary, grammar, semantic);

        assertThat(service.searchDocumentChunks("past tense", 9L, 5L, 4, lessons, 6)).isSameAs(expected);

        verify(semantic).searchDocumentChunks("past tense", 9L, 5L, 4, lessons, 6);
        verifyNoInteractions(settings, vocabulary, grammar);
    }

    @Test
    void givenVocabularyScopeAndMaximumResults_whenFindingVocabulary_thenAppliesLimitAfterRelationalFilters() {
        SettingsManagement settings = mock(SettingsManagement.class);
        VocabularyManagement vocabulary = mock(VocabularyManagement.class);
        GrammarManagement grammar = mock(GrammarManagement.class);
        SemanticKnowledgeRetrieval semantic = mock(SemanticKnowledgeRetrieval.class);
        List<Vocabulary> matches = List.of(
                savedVocabulary(1L, "lernen"), savedVocabulary(2L, "sprechen"), savedVocabulary(3L, "reisen"));
        when(vocabulary.findByFilters(1, 4L, 8L, 2)).thenReturn(matches);
        KnowledgeApplicationService service = new KnowledgeApplicationService(settings, vocabulary, grammar, semantic);

        List<Vocabulary> result = service.findVocabulary(1, 4L, 8L, 2, 2);

        assertThat(result).containsExactly(matches.get(0), matches.get(1));
        verify(vocabulary).findByFilters(1, 4L, 8L, 2);
        verifyNoInteractions(settings, grammar, semantic);
    }

    @Test
    void givenNonPositiveVocabularyLimit_whenFindingVocabulary_thenRejectsBeforeRetrieval() {
        VocabularyManagement vocabulary = mock(VocabularyManagement.class);
        KnowledgeApplicationService service = new KnowledgeApplicationService(
                mock(SettingsManagement.class), vocabulary, mock(GrammarManagement.class),
                mock(SemanticKnowledgeRetrieval.class));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.findVocabulary(1, null, null, null, 0));

        verifyNoInteractions(vocabulary);
    }

    private Vocabulary savedVocabulary(long id, String word) {
        return new Vocabulary(id, 1, 1L, 8L, word, word, null, null,
                List.of("translation"), List.of(), null, null);
    }
}
