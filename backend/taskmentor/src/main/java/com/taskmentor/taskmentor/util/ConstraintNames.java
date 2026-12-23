package com.taskmentor.taskmentor.util;

import org.hibernate.exception.ConstraintViolationException;

public final class ConstraintNames {

    private ConstraintNames() {
    }

    public static String of(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return violation.getConstraintName();
            }
        }
        return "unknown";
    }
}
