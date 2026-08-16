package com.rikkei.hr.etl.exception;

/**
 * Thrown when an LLM-extracted {@link com.rikkei.hr.etl.CandidateExtraction} fails the
 * business validation rules in {@code CandidateETLService} and must not be persisted.
 * Unchecked on purpose: it is always thrown before any transaction is opened, so there is
 * nothing for it to roll back — it simply aborts the pipeline.
 */
public class InvalidCandidateDataException extends RuntimeException {

    public InvalidCandidateDataException(String message) {
        super(message);
    }

}
