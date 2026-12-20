package com.library.model;

import com.library.exception.OperationNotAllowedException;

/**
 * A physical copy of a {@link Book}. Owns its own state machine so that illegal
 * transitions (e.g. lending a copy that is in transit) can never happen.
 *
 * <pre>
 * AVAILABLE -> BORROWED -> AVAILABLE
 * AVAILABLE -> ON_HOLD  -> BORROWED | AVAILABLE
 * AVAILABLE -> IN_TRANSIT -> AVAILABLE
 * </pre>
 */
public class BookItem {
    private final String barcode;
    private final String isbn;
    private String branchId;
    private BookStatus status = BookStatus.AVAILABLE;
    private String heldForPatronId;
    private String destinationBranchId;

    public BookItem(String barcode, String isbn, String branchId) {
        this.barcode = barcode;
        this.isbn = isbn;
        this.branchId = branchId;
    }

    public String barcode() { return barcode; }
    public String isbn() { return isbn; }
    public String branchId() { return branchId; }
    public BookStatus status() { return status; }
    public String heldForPatronId() { return heldForPatronId; }
    public String destinationBranchId() { return destinationBranchId; }

    public void markBorrowed() {
        require(status == BookStatus.AVAILABLE || status == BookStatus.ON_HOLD, "borrowed");
        status = BookStatus.BORROWED;
        heldForPatronId = null;
    }

    public void markReturned(String atBranchId) {
        require(status == BookStatus.BORROWED, "returned");
        status = BookStatus.AVAILABLE;
        branchId = atBranchId;
    }

    public void placeHold(String patronId) {
        require(status == BookStatus.AVAILABLE, "put on hold");
        status = BookStatus.ON_HOLD;
        heldForPatronId = patronId;
    }

    public void releaseHold() {
        require(status == BookStatus.ON_HOLD, "released from hold");
        status = BookStatus.AVAILABLE;
        heldForPatronId = null;
    }

    public void startTransfer(String toBranchId) {
        require(status == BookStatus.AVAILABLE, "transferred");
        status = BookStatus.IN_TRANSIT;
        destinationBranchId = toBranchId;
    }

    public void completeTransfer() {
        require(status == BookStatus.IN_TRANSIT, "received");
        status = BookStatus.AVAILABLE;
        branchId = destinationBranchId;
        destinationBranchId = null;
    }

    private void require(boolean ok, String action) {
        if (!ok) {
            throw new OperationNotAllowedException(
                    "Copy " + barcode + " cannot be " + action + " while " + status);
        }
    }

    @Override
    public String toString() {
        return "BookItem[" + barcode + ", isbn=" + isbn + ", branch=" + branchId + ", " + status + "]";
    }
}
