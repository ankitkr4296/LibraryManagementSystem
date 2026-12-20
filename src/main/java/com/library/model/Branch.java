package com.library.model;

public record Branch(String id, String name) {
    public Branch {
        if (id == null || id.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("Branch id and name are required");
        }
    }
}
