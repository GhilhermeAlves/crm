package com.becommerce.crm.sales.pipeline.domain.exception;

/** Outra pessoa mudou a oportunidade antes. */
public class PipelineConflictException extends RuntimeException {

    public PipelineConflictException(String message) {
        super(message);
    }
}
