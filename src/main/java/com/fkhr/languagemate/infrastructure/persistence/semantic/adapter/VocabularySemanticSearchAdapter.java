package com.fkhr.languagemate.infrastructure.persistence.semantic.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaVocabularyRepository;
import com.fkhr.languagemate.infrastructure.persistence.semantic.query.VectorSimilaritySql;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.semantic.repository.VocabularySemanticSearchRepository;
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
public class VocabularySemanticSearchAdapter implements VocabularySemanticSearchRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final JpaVocabularyRepository vocabularyRepository;

    public VocabularySemanticSearchAdapter(
            NamedParameterJdbcTemplate jdbcTemplate,
            JpaVocabularyRepository vocabularyRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.vocabularyRepository = vocabularyRepository;
    }

    @Override
    public List<Vocabulary> findSimilar(
            float[] queryEmbedding,
            int languageId,
            Long wordTypeId,
            Long analysisId,
            Integer lessonNumber,
            int limit) {
        VectorSimilaritySql.validateLimit(limit);
        StringBuilder sql = new StringBuilder(
                "SELECT v.id FROM vocabulary_embedding ve "
                        + "JOIN vocabulary v ON v.id = ve.vocabulary_id ");
        if (lessonNumber != null) {
            sql.append("JOIN document_analysis a ON a.id = v.analysis_id ");
        }
        sql.append("WHERE v.language_id = :languageId ");
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("languageId", languageId)
                .addValue("queryEmbedding", VectorSimilaritySql.toVectorLiteral(queryEmbedding), Types.VARCHAR);
        if (wordTypeId != null) {
            sql.append("AND v.word_type_id = :wordTypeId ");
            parameters.addValue("wordTypeId", wordTypeId, Types.BIGINT);
        }
        if (analysisId != null) {
            sql.append("AND v.analysis_id = :analysisId ");
            parameters.addValue("analysisId", analysisId, Types.BIGINT);
        }
        if (lessonNumber != null) {
            sql.append("AND a.lesson_numbers && ARRAY[:lessonNumber]::integer[] ");
            parameters.addValue("lessonNumber", lessonNumber, Types.INTEGER);
        }
        sql.append(VectorSimilaritySql.orderByCosineDistance("ve.embedding", "v.id"));
        sql.append(" LIMIT :limit");
        parameters.addValue("limit", limit, Types.INTEGER);

        List<Long> ids = jdbcTemplate.query(sql.toString(), parameters, (row, rowNumber) -> row.getLong("id"));
        Map<Long, VocabularyEntity> entitiesById = new LinkedHashMap<>();
        vocabularyRepository.findAllById(ids).forEach(entity -> entitiesById.put(entity.getId(), entity));
        return ids.stream().map(entitiesById::get).filter(entity -> entity != null)
                .map(this::toModel).toList();
    }

    private Vocabulary toModel(VocabularyEntity entity) {
        return new Vocabulary(
                entity.getId(),
                entity.getLanguage().getId(),
                entity.getWordType().getId(),
                entity.getAnalysis() == null ? null : entity.getAnalysis().getId(),
                entity.getWord(),
                entity.getNormalizedWord(),
                entity.getArticle(),
                entity.getPluralForm(),
                entity.getTranslations(),
                entity.getExamples(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
