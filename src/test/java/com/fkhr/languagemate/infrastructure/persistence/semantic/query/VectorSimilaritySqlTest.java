package com.fkhr.languagemate.infrastructure.persistence.semantic.query;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VectorSimilaritySqlTest {

    @Test
    void ordersByCosineDistanceAscendingAndThenUsesStableTieBreaker() {
        assertEquals(" ORDER BY embedding <=> CAST(:queryEmbedding AS vector) ASC, id ASC",
                VectorSimilaritySql.orderByCosineDistance("embedding", "id"));
    }

    @Test
    void serializesAValidated3072DimensionalVector() {
        float[] vector = new float[VectorSimilaritySql.EMBEDDING_DIMENSIONS];
        vector[0] = 1.0f;
        vector[3071] = -0.25f;

        String literal = VectorSimilaritySql.toVectorLiteral(vector);

        assertEquals(3072, literal.substring(1, literal.length() - 1).split(",").length);
        assertEquals("[1.0,0.0", literal.substring(0, 8));
        assertEquals("-0.25]", literal.substring(literal.length() - 6));
    }

    @Test
    void rejectsIncorrectVectorDimensionsNonFiniteValuesAndNonPositiveLimits() {
        assertThrows(IllegalArgumentException.class, () -> VectorSimilaritySql.toVectorLiteral(new float[2]));
        float[] invalidVector = new float[3072];
        invalidVector[8] = Float.POSITIVE_INFINITY;
        assertThrows(IllegalArgumentException.class, () -> VectorSimilaritySql.toVectorLiteral(invalidVector));
        assertThrows(IllegalArgumentException.class, () -> VectorSimilaritySql.validateLimit(0));
    }
}
