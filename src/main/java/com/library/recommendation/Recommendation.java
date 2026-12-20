package com.library.recommendation;

import com.library.model.Book;

public record Recommendation(Book book, double score) { }
