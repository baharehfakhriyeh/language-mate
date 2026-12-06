package com.fkhr.languagemate.semantic;

/** Indicates that a document-content semantic search could not be completed. */
public class DocumentContentRetrievalException extends RuntimeException {

    public DocumentContentRetrievalException(Throwable cause) {
        super("Document content retrieval failed.", cause);
    }
}
