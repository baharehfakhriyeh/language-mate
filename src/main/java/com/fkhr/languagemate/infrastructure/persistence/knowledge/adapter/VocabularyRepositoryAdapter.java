package com.fkhr.languagemate.infrastructure.persistence.knowledge.adapter;

import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentAnalysisEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.LanguageEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.VocabularyEntity;
import com.fkhr.languagemate.infrastructure.persistence.entity.WordTypeEntity;
import com.fkhr.languagemate.infrastructure.persistence.knowledge.repository.JpaVocabularyRepository;
import com.fkhr.languagemate.knowledge.model.Vocabulary;
import com.fkhr.languagemate.knowledge.repository.VocabularyRepository;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class VocabularyRepositoryAdapter implements VocabularyRepository {

    private final JpaVocabularyRepository vocabularyRepository;
    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;

    public VocabularyRepositoryAdapter(
            JpaVocabularyRepository vocabularyRepository,
            NamedParameterJdbcTemplate jdbcTemplate,
            EntityManager entityManager) {
        this.vocabularyRepository = vocabularyRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Vocabulary> findById(long id) {
        return vocabularyRepository.findById(id).map(this::toModel);
    }

    @Override
    public Optional<Vocabulary> findByLanguageIdAndNormalizedWordAndWordTypeId(
            int languageId,
            String normalizedWord,
            long wordTypeId) {
        return vocabularyRepository
                .findByLanguage_IdAndNormalizedWordAndWordType_Id(languageId, normalizedWord, wordTypeId)
                .map(this::toModel);
    }

    @Override
    public List<Vocabulary> findByFilters(int languageId, Long wordTypeId, Long analysisId, Integer lessonNumber) {
        return findByFilters(languageId, wordTypeId, analysisId, lessonNumber, null, null, false, null);
    }

    @Override
    public List<Vocabulary> findByFilters(int languageId, Long wordTypeId, Long analysisId, Integer lessonNumber,
            Instant createdAtFrom, Instant createdAtBefore, boolean recentFirst, Integer limit) {
        StringBuilder sql = new StringBuilder("SELECT v.id FROM vocabulary v ");
        if (lessonNumber != null) {
            sql.append("JOIN document_analysis a ON a.id = v.analysis_id ");
        }
        sql.append("WHERE v.language_id = :languageId ");
        MapSqlParameterSource parameters = new MapSqlParameterSource("languageId", languageId);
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
        if (createdAtFrom != null) {
            sql.append("AND v.created_at >= :createdAtFrom ");
            parameters.addValue("createdAtFrom", OffsetDateTime.ofInstant(createdAtFrom, ZoneOffset.UTC),
                    Types.TIMESTAMP_WITH_TIMEZONE);
        }
        if (createdAtBefore != null) {
            sql.append("AND v.created_at < :createdAtBefore ");
            parameters.addValue("createdAtBefore", OffsetDateTime.ofInstant(createdAtBefore, ZoneOffset.UTC),
                    Types.TIMESTAMP_WITH_TIMEZONE);
        }
        sql.append(recentFirst ? "ORDER BY v.created_at DESC, v.id DESC" : "ORDER BY v.id ASC");
        if (limit != null) {
            sql.append(" LIMIT :limit");
            parameters.addValue("limit", limit, Types.INTEGER);
        }
        List<Long> ids = jdbcTemplate.query(sql.toString(), parameters, (row, rowNumber) -> row.getLong("id"));
        return loadInOrder(ids);
    }

    @Override
    @Transactional
    public Vocabulary save(Vocabulary vocabulary) {
        VocabularyEntity entity = new VocabularyEntity(
                vocabulary.id(),
                entityManager.getReference(LanguageEntity.class, vocabulary.languageId()),
                entityManager.getReference(WordTypeEntity.class, vocabulary.wordTypeId()),
                vocabulary.analysisId() == null
                        ? null
                        : entityManager.getReference(DocumentAnalysisEntity.class, vocabulary.analysisId()),
                vocabulary.word(),
                vocabulary.normalizedWord(),
                vocabulary.article(),
                vocabulary.pluralForm(),
                vocabulary.translations(),
                vocabulary.examples(),
                vocabulary.createdAt(),
                Instant.now());
        return toModel(vocabularyRepository.save(entity));
    }

    @Override
    @Transactional
    public void deleteById(long id) {
        vocabularyRepository.deleteById(id);
    }

    private List<Vocabulary> loadInOrder(List<Long> ids) {
        Map<Long, VocabularyEntity> entitiesById = new LinkedHashMap<>();
        vocabularyRepository.findAllById(ids).forEach(entity -> entitiesById.put(entity.getId(), entity));
        return ids.stream().map(entitiesById::get).filter(entity -> entity != null).map(this::toModel).toList();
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
