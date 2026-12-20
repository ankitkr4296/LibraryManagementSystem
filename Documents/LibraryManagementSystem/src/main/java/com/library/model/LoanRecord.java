package com.library.model;

import java.time.LocalDate;

/** One checkout of one copy by one patron. Part of the patron's borrowing history. */
public class LoanRecord {
    private final String loanId;
    private final String patronId;
    private final String barcode;
    private final String isbn;
    private final String branchId;
    private final LocalDate checkoutDate;
    private final LocalDate dueDate;
    private LocalDate returnDate;

    public LoanRecord(String loanId, String patronId, String barcode, String isbn,
                      String branchId, LocalDate checkoutDate, LocalDate dueDate) {
        this.loanId = loanId;
        this.patronId = patronId;
        this.barcode = barcode;
        this.isbn = isbn;
        this.branchId = branchId;
        this.checkoutDate = checkoutDate;
        this.dueDate = dueDate;
    }

    public void markReturned(LocalDate date) { this.returnDate = date; }
    public boolean isActive() { return returnDate == null; }
    public boolean isOverdue(LocalDate today) { return isActive() && today.isAfter(dueDate); }

    public String getLoanId() { return loanId; }
    public String getPatronId() { return patronId; }
    public String getBarcode() { return barcode; }
    public String getIsbn() { return isbn; }
    public String getBranchId() { return branchId; }
    public LocalDate getCheckoutDate() { return checkoutDate; }
    public LocalDate getDueDate() { return dueDate; }
    public LocalDate getReturnDate() { return returnDate; }

    @Override
    public String toString() {
        return "Loan[" + loanId + ", patron=" + patronId + ", copy=" + barcode + ", isbn=" + isbn
                + ", out=" + checkoutDate + ", due=" + dueDate
                + (returnDate == null ? "" : ", returned=" + returnDate) + "]";
    }
}
