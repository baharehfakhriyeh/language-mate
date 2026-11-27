package com.fkhr.languagemate.infrastructure.persistence.semantic.adapter;

import com.fkhr.languagemate.document.management.model.DocumentChunk;
import com.fkhr.languagemate.infrastructure.persistence.document.repository.JpaDocumentChunkRepository;
import com.fkhr.languagemate.infrastructure.persistence.entity.DocumentChunkEntity;
import com.fkhr.languagemate.infrastructure.persistence.semantic.query.VectorSimilaritySql;
import com.fkhr.languagemate.semantic.repository.DocumentChunkSemanticSearchRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
@Transactional(readOnly = true)
public class DocumentChunkSemanticSearchAdapter implements DocumentChunkSemanticSearchRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final JpaDocumentChunkRepository chunkRepository;

    public DocumentChunkSemanticSearchAdapter(
            NamedParameterJdbcTemplate jdbcTemplate,
            JpaDocumentChunkRepository chunkRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.chunkRepository = chunkRepository;
    }

    @Override
    public List<DocumentChunk> findSimilar(
            float[] queryEmbedding,
            Long documentId,
            Long analysisId,
            Integer pageNumber,
            List<Integer> lessonNumbers,
            int limit) {
        VectorSimilaritySql.validateLimit(limit);
        StringBuilder sql = new StringBuilder(
                "SELECT c.id FROM document_chunk c "
                        + "JOIN document_analysis a ON a.id = c.analysis_id ");
        sql.append("WHERE 1 = 1 ");
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("queryEmbedding", VectorSimilaritySql.toVectorLiteral(queryEmbedding), Types.VARCHAR);
        if (documentId != null) {
            sql.append("AND a.document_id = :documentId ");
            parameters.addValue("documentId", documentId, Types.BIGINT);
        }
        if (analysisId != null) {
            sql.append("AND c.analysis_id = :analysisId ");
            parameters.addValue("analysisId", analysisId, Types.BIGINT);
        }
        if (pageNumber != null) {
            sql.append("AND c.page_number = :pageNumber ");
            parameters.addValue("pageNumber", pageNumber, Types.INTEGER);
        }
        if (lessonNumbers != null && !lessonNumbers.isEmpty()) {
            String lessonArray = lessonNumbers.stream().map(String::valueOf).collect(Collectors.joining(","));
            sql.append("AND c.lesson_numbers && string_to_array(:lessonNumbers, ',')::integer[] ");
            parameters.addValue("lessonNumbers", lessonArray, Types.VARCHAR);
        }
        sql.append(VectorSimilaritySql.orderByCosineDistance("c.embedding", "c.id"));
        sql.append(" LIMIT :limit");
        parameters.addValue("limit", limit, Types.INTEGER);

        List<Long> ids = jdbcTemplate.query(sql.toString(), parameters, (row, rowNumber) -> row.getLong("id"));
        Map<Long, DocumentChunkEntity> entitiesById = new LinkedHashMap<>();
        chunkRepository.findAllById(ids).forEach(entity -> entitiesById.put(entity.getId(), entity));
        return ids.stream().map(entitiesById::get).filter(entity -> entity != null)
                .map(this::toModel).toList();
    }

    private DocumentChunk toModel(DocumentChunkEntity entity) {
        return new DocumentChunk(
                entity.getId(),
                entity.getAnalysis().getId(),
                entity.getContent(),
                entity.getEmbedding(),
                entity.getEmbeddingModel(),
                entity.getChunkIndex(),
                entity.getPageNumber(),
                entity.getLessonNumbers(),
                entity.getCreatedAt());
    }
}
