package com.library.repository;

import com.library.model.Patron;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryPatronRepository implements PatronRepository {
    private final Map<String, Patron> patrons = new LinkedHashMap<>();

    @Override public void save(Patron patron) { patrons.put(patron.getId(), patron); }
    @Override public void delete(String id) { patrons.remove(id); }
    @Override public Optional<Patron> findById(String id) { return Optional.ofNullable(patrons.get(id)); }
    @Override public Collection<Patron> findAll() { return Collections.unmodifiableCollection(patrons.values()); }

    @Override
    public Optional<Patron> findByEmail(String email) {
        String e = email == null ? "" : email.trim().toLowerCase();
        return patrons.values().stream().filter(p -> p.getEmail().equals(e)).findFirst();
    }
}
