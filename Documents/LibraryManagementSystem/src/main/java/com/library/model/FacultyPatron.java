package com.library.model;

public class FacultyPatron extends Patron {
    public FacultyPatron(String id, String name, String email, String phone) { super(id, name, email, phone); }
    @Override public PatronType type() { return PatronType.FACULTY; }
    @Override public int maxActiveLoans() { return 10; }
    @Override public int loanPeriodDays() { return 30; }
}
