package com.library.model;

public class RegularPatron extends Patron {
    public RegularPatron(String id, String name, String email, String phone) { super(id, name, email, phone); }
    @Override public PatronType type() { return PatronType.REGULAR; }
    @Override public int maxActiveLoans() { return 3; }
    @Override public int loanPeriodDays() { return 14; }
}
