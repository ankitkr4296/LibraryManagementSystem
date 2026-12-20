package com.library.service;

import com.library.exception.DuplicateEntityException;
import com.library.exception.NotFoundException;
import com.library.exception.OperationNotAllowedException;
import com.library.model.Genre;
import com.library.model.LoanRecord;
import com.library.model.Patron;
import com.library.model.PatronFactory;
import com.library.model.PatronType;
import com.library.repository.PatronRepository;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

public class PatronService {
    private static final Logger LOG = Logger.getLogger(PatronService.class.getName());

    private final PatronRepository patrons;
    private final AtomicLong idSeq = new AtomicLong();

    public PatronService(PatronRepository patrons) {
        this.patrons = patrons;
    }

    public Patron register(PatronType type, String name, String email, String phone) {
        Patron patron = PatronFactory.create(type, String.format("P-%04d", idSeq.get() + 1), name, email, phone);
        if (patrons.findByEmail(patron.getEmail()).isPresent()) {
            throw new DuplicateEntityException("A patron with email " + patron.getEmail() + " already exists");
        }
        idSeq.incrementAndGet();
        patrons.save(patron);
        LOG.info("Patron registered: " + patron);
        return patron;
    }

    public Patron updateContact(String id, String name, String email, String phone) {
        Patron patron = getPatron(id);
        patrons.findByEmail(email).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new DuplicateEntityException("Email already used by " + other.getId());
        });
        patron.updateContact(name, email, phone);
        LOG.info("Patron updated: " + patron);
        return patron;
    }

    public void setPreferredGenres(String id, Collection<Genre> genres) {
        getPatron(id).setPreferredGenres(genres);
    }

    public void removePatron(String id) {
        Patron patron = getPatron(id);
        if (!patron.getActiveLoans().isEmpty()) {
            throw new OperationNotAllowedException("Patron " + id + " still has books on loan");
        }
        patrons.delete(id);
        LOG.info("Patron removed: " + id);
    }

    public Patron getPatron(String id) {
        return patrons.findById(id).orElseThrow(() -> new NotFoundException("Patron", id));
    }

    public Collection<Patron> findAll() {
        return patrons.findAll();
    }

    public List<LoanRecord> borrowingHistory(String id) {
        return getPatron(id).getBorrowingHistory();
    }
}
