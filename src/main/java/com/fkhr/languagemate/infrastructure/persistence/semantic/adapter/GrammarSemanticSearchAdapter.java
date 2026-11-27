package com.fkhr.languagemate.infrastructure.persistence.semantic.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.GrammarEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaGrammarRepository;
import com.fkhr.languagemate.infrastructure.persistence.semantic.query.VectorSimilaritySql;
import com.fkhr.languagemate.knowledge.model.Grammar;
import com.fkhr.languagemate.semantic.repository.GrammarSemanticSearchRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
@Transactional(readOnly = true)
public class GrammarSemanticSearchAdapter implements GrammarSemanticSearchRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final JpaGrammarRepository grammarRepository;

    public GrammarSemanticSearchAdapter(
            NamedParameterJdbcTemplate jdbcTemplate,
            JpaGrammarRepository grammarRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.grammarRepository = grammarRepository;
    }

    @Override
    public List<Grammar> findSimilar(
            float[] queryEmbedding,
            int languageId,
            Long analysisId,
            Integer lessonNumber,
            int limit) {
        VectorSimilaritySql.validateLimit(limit);
        StringBuilder sql = new StringBuilder(
                "SELECT g.id FROM grammar_embedding ge "
                        + "JOIN grammar g ON g.id = ge.grammar_id ");
        if (lessonNumber != null) {
            sql.append("JOIN document_analysis a ON a.id = g.analysis_id ");
        }
        sql.append("WHERE g.language_id = :languageId ");
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("languageId", languageId)
                .addValue("queryEmbedding", VectorSimilaritySql.toVectorLiteral(queryEmbedding), Types.VARCHAR);
        if (analysisId != null) {
            sql.append("AND g.analysis_id = :analysisId ");
            parameters.addValue("analysisId", analysisId, Types.BIGINT);
        }
        if (lessonNumber != null) {
            sql.append("AND a.lesson_numbers && ARRAY[:lessonNumber]::integer[] ");
            parameters.addValue("lessonNumber", lessonNumber, Types.INTEGER);
        }
        sql.append(VectorSimilaritySql.orderByCosineDistance("ge.embedding", "g.id"));
        sql.append(" LIMIT :limit");
        parameters.addValue("limit", limit, Types.INTEGER);

        List<Long> ids = jdbcTemplate.query(sql.toString(), parameters, (row, rowNumber) -> row.getLong("id"));
        Map<Long, GrammarEntity> entitiesById = new LinkedHashMap<>();
        grammarRepository.findAllById(ids).forEach(entity -> entitiesById.put(entity.getId(), entity));
        return ids.stream().map(entitiesById::get).filter(entity -> entity != null)
                .map(this::toModel).toList();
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
