package com.library.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A library member. Lending rules differ per membership type, so the rules are
 * abstract methods overridden by subclasses (polymorphism) and the lending code
 * never needs to branch on the type.
 */
public abstract class Patron {
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final String id;
    private String name;
    private String email;
    private String phone;
    private final Set<Genre> preferredGenres = EnumSet.noneOf(Genre.class);
    private final List<LoanRecord> history = new ArrayList<>();

    protected Patron(String id, String name, String email, String phone) {
        this.id = id;
        updateContact(name, email, phone);
    }

    public abstract PatronType type();
    public abstract int maxActiveLoans();
    public abstract int loanPeriodDays();

    public final void updateContact(String name, String email, String phone) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Patron name must not be blank");
        }
        if (email == null || !EMAIL.matcher(email).matches()) {
            throw new IllegalArgumentException("Invalid email: " + email);
        }
        this.name = name.trim();
        this.email = email.trim().toLowerCase();
        this.phone = phone == null ? "" : phone.trim();
    }

    public void setPreferredGenres(Collection<Genre> genres) {
        preferredGenres.clear();
        preferredGenres.addAll(genres);
    }

    public void recordLoan(LoanRecord loan) { history.add(loan); }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public Set<Genre> getPreferredGenres() { return Collections.unmodifiableSet(preferredGenres); }

    /** Full borrowing history, oldest first (read-only view). */
    public List<LoanRecord> getBorrowingHistory() { return Collections.unmodifiableList(history); }

    public List<LoanRecord> getActiveLoans() {
        return history.stream().filter(LoanRecord::isActive).toList();
    }

    @Override
    public String toString() {
        return type() + " patron " + id + " (" + name + ", " + email + ")";
    }
}
