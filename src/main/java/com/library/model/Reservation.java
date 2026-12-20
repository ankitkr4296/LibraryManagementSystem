package com.library.model;

import java.time.Instant;

/** A patron's place in the queue for a title whose copies are all out. */
public class Reservation {
    public enum Status { WAITING, READY, FULFILLED, CANCELLED }

    private final String id;
    private final String patronId;
    private final String isbn;
    private final Instant createdAt;
    private Status status = Status.WAITING;
    private String readyBarcode;
    private String readyBranchId;

    public Reservation(String id, String patronId, String isbn, Instant createdAt) {
        this.id = id;
        this.patronId = patronId;
        this.isbn = isbn;
        this.createdAt = createdAt;
    }

    public void markReady(String barcode, String branchId) {
        status = Status.READY;
        readyBarcode = barcode;
        readyBranchId = branchId;
    }

    public void markFulfilled() { status = Status.FULFILLED; }
    public void markCancelled() { status = Status.CANCELLED; }
    public boolean isActive() { return status == Status.WAITING || status == Status.READY; }

    public String getId() { return id; }
    public String getPatronId() { return patronId; }
    public String getIsbn() { return isbn; }
    public Instant getCreatedAt() { return createdAt; }
    public Status getStatus() { return status; }
    public String getReadyBarcode() { return readyBarcode; }
    public String getReadyBranchId() { return readyBranchId; }

    @Override
    public String toString() {
        return "Reservation[" + id + ", patron=" + patronId + ", isbn=" + isbn + ", " + status + "]";
    }
}
