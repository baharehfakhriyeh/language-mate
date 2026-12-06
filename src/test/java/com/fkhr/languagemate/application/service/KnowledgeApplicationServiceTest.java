package com.fkhr.languagemate.application.service;

import com.fkhr.languagemate.application.settings.SettingsManagement;
import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.knowledge.GrammarManagement;
import com.fkhr.languagemate.knowledge.VocabularyManagement;
import com.fkhr.languagemate.semantic.SemanticKnowledgeRetrieval;
import org.junit.jupiter.api.Test;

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
}
