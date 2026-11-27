package com.fkhr.languagemate.infrastructure.persistence.semantic.query;

import java.util.StringJoiner;

/** Shared pgvector SQL fragments and input validation for semantic searches. */
public final class VectorSimilaritySql {

    public static final int EMBEDDING_DIMENSIONS = 3072;

    private static final String COSINE_DISTANCE_OPERATOR = "<=>";

    private VectorSimilaritySql() {
    }

    public static String orderByCosineDistance(String vectorColumn, String tieBreakerColumn) {
        return " ORDER BY " + vectorColumn + " " + COSINE_DISTANCE_OPERATOR
                + " CAST(:queryEmbedding AS vector) ASC, " + tieBreakerColumn + " ASC";
    }

    public static String toVectorLiteral(float[] embedding) {
        if (embedding == null || embedding.length != EMBEDDING_DIMENSIONS) {
            throw new IllegalArgumentException("Query embedding must contain exactly "
                    + EMBEDDING_DIMENSIONS + " dimensions.");
        }

        StringJoiner values = new StringJoiner(",", "[", "]");
        for (float value : embedding) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException("Query embedding values must be finite numbers.");
            }
            values.add(Float.toString(value));
        }
        return values.toString();
    }

    public static void validateLimit(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("Search limit must be greater than zero.");
        }
    }
}
