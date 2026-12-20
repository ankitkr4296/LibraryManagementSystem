package com.library.model;

/** Factory pattern: callers choose a {@link PatronType}; only this class knows the concrete subclasses. */
public final class PatronFactory {
    private PatronFactory() { }

    public static Patron create(PatronType type, String id, String name, String email, String phone) {
        return switch (type) {
            case REGULAR -> new RegularPatron(id, name, email, phone);
            case STUDENT -> new StudentPatron(id, name, email, phone);
            case FACULTY -> new FacultyPatron(id, name, email, phone);
        };
    }
}
