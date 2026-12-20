package com.library.event;

import com.library.model.LoanRecord;
import com.library.model.Reservation;

/** Everything noteworthy that happens in the library. Sealed so listeners know the full set. */
public sealed interface LibraryEvent {
    record BookCheckedOut(LoanRecord loan) implements LibraryEvent { }
    record BookReturned(LoanRecord loan, String branchId) implements LibraryEvent { }
    record CopyAdded(String isbn, String barcode, String branchId) implements LibraryEvent { }
    record TransferStarted(String barcode, String fromBranchId, String toBranchId) implements LibraryEvent { }
    record TransferCompleted(String barcode, String isbn, String branchId) implements LibraryEvent { }
    record ReservationPlaced(Reservation reservation) implements LibraryEvent { }
    record ReservationReady(Reservation reservation) implements LibraryEvent { }
    record ReservationCancelled(Reservation reservation) implements LibraryEvent { }
}
