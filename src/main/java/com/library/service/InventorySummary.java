package com.library.service;

public record InventorySummary(int total, int available, int borrowed, int onHold, int inTransit) { }
