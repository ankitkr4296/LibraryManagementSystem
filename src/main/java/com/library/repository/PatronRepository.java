package com.library.repository;

import com.library.model.Patron;
import java.util.Collection;
import java.util.Optional;

public interface PatronRepository {
    void save(Patron patron);
    void delete(String id);
    Optional<Patron> findById(String id);
    Optional<Patron> findByEmail(String email);
    Collection<Patron> findAll();
}
