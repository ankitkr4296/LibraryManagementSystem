package com.library.model;

public enum BookStatus {
    AVAILABLE,
    BORROWED,
    /** On the hold shelf for the patron at the head of a reservation queue. */
    ON_HOLD,
    /** Being moved between branches. */
    IN_TRANSIT
}
