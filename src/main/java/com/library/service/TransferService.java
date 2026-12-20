package com.library.service;

import com.library.event.EventPublisher;
import com.library.event.LibraryEvent;
import com.library.exception.OperationNotAllowedException;
import com.library.model.BookItem;
import com.library.model.BookStatus;
import java.util.List;
import java.util.logging.Logger;

/** Moves copies between branches in two steps: dispatch (in transit) then receive (available). */
public class TransferService {
    private static final Logger LOG = Logger.getLogger(TransferService.class.getName());

    private final InventoryService inventory;
    private final EventPublisher events;

    public TransferService(InventoryService inventory, EventPublisher events) {
        this.inventory = inventory;
        this.events = events;
    }

    public BookItem initiate(String barcode, String toBranchId) {
        BookItem item = inventory.getItem(barcode);
        inventory.getBranch(toBranchId);
        if (item.branchId().equals(toBranchId)) {
            throw new OperationNotAllowedException("Copy " + barcode + " is already at " + toBranchId);
        }
        String from = item.branchId();
        item.startTransfer(toBranchId);
        LOG.info("Transfer started: " + barcode + " " + from + " -> " + toBranchId);
        events.publish(new LibraryEvent.TransferStarted(barcode, from, toBranchId));
        return item;
    }

    public BookItem complete(String barcode) {
        BookItem item = inventory.getItem(barcode);
        item.completeTransfer();
        LOG.info("Transfer completed: " + barcode + " now at " + item.branchId());
        events.publish(new LibraryEvent.TransferCompleted(barcode, item.isbn(), item.branchId()));
        return item;
    }

    public List<BookItem> inTransit() {
        return inventory.itemsByStatus(BookStatus.IN_TRANSIT);
    }
}
