package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentAnalysisEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.LanguageEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaGrammarRepository;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.knowledge.repository.GrammarRepository;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class GrammarRepositoryAdapter implements GrammarRepository {

    private final JpaGrammarRepository grammarRepository;
    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;

    public GrammarRepositoryAdapter(
            JpaGrammarRepository grammarRepository,
            NamedParameterJdbcTemplate jdbcTemplate,
            EntityManager entityManager) {
        this.grammarRepository = grammarRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Grammar> findById(long id) {
        return grammarRepository.findById(id).map(this::toModel);
    }

    @Override
    public Optional<Grammar> findByLanguageIdAndNormalizedTitle(int languageId, String normalizedTitle) {
        return grammarRepository.findByLanguage_IdAndNormalizedTitle(languageId, normalizedTitle).map(this::toModel);
    }

    @Override
    public List<Grammar> findByFilters(int languageId, Long analysisId, Integer lessonNumber) {
        StringBuilder sql = new StringBuilder("SELECT g.id FROM grammar g ");
        if (lessonNumber != null) {
            sql.append("JOIN document_analysis a ON a.id = g.analysis_id ");
        }
        sql.append("WHERE g.language_id = :languageId ");
        MapSqlParameterSource parameters = new MapSqlParameterSource("languageId", languageId);
        if (analysisId != null) {
            sql.append("AND g.analysis_id = :analysisId ");
            parameters.addValue("analysisId", analysisId, Types.BIGINT);
        }
        if (lessonNumber != null) {
            sql.append("AND a.lesson_numbers && ARRAY[:lessonNumber]::integer[] ");
            parameters.addValue("lessonNumber", lessonNumber, Types.INTEGER);
        }
        sql.append("ORDER BY g.id ASC");
        List<Long> ids = jdbcTemplate.query(sql.toString(), parameters, (row, rowNumber) -> row.getLong("id"));
        Map<Long, GrammarEntity> entitiesById = new LinkedHashMap<>();
        grammarRepository.findAllById(ids).forEach(entity -> entitiesById.put(entity.getId(), entity));
        return ids.stream().map(entitiesById::get).filter(entity -> entity != null).map(this::toModel).toList();
    }

    @Override
    @Transactional
    public Grammar save(Grammar grammar) {
        GrammarEntity entity = new GrammarEntity(
                grammar.id(),
                entityManager.getReference(LanguageEntity.class, grammar.languageId()),
                grammar.analysisId() == null
                        ? null
                        : entityManager.getReference(DocumentAnalysisEntity.class, grammar.analysisId()),
                grammar.title(),
                grammar.normalizedTitle(),
                grammar.explanation(),
                grammar.createdAt(),
                Instant.now());
        return toModel(grammarRepository.save(entity));
    }

    @Override
    @Transactional
    public void deleteById(long id) {
        grammarRepository.deleteById(id);
    }

    private Grammar toModel(GrammarEntity entity) {
        return new Grammar(
                entity.getId(),
                entity.getLanguage().getId(),
                entity.getAnalysis() == null ? null : entity.getAnalysis().getId(),
                entity.getTitle(),
                entity.getNormalizedTitle(),
                entity.getExplanation(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
