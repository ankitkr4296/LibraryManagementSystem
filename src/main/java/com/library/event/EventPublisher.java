package com.library.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Subject in the Observer pattern. A failing listener never breaks the business operation. */
public class EventPublisher {
    private static final Logger LOG = Logger.getLogger(EventPublisher.class.getName());
    private final List<LibraryEventListener> listeners = new CopyOnWriteArrayList<>();

    public void subscribe(LibraryEventListener listener) {
        listeners.add(listener);
    }

    public void publish(LibraryEvent event) {
        for (LibraryEventListener listener : listeners) {
            try {
                listener.onEvent(event);
            } catch (RuntimeException ex) {
                LOG.log(Level.SEVERE, "Listener " + listener.getClass().getSimpleName()
                        + " failed on " + event, ex);
            }
        }
    }
}
