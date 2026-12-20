package com.library.model;

public class StudentPatron extends Patron {
    public StudentPatron(String id, String name, String email, String phone) { super(id, name, email, phone); }
    @Override public PatronType type() { return PatronType.STUDENT; }
    @Override public int maxActiveLoans() { return 5; }
    @Override public int loanPeriodDays() { return 21; }
}
