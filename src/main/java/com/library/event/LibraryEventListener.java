package com.library.event;

/** Observer in the Observer pattern. */
@FunctionalInterface
public interface LibraryEventListener {
    void onEvent(LibraryEvent event);
}
