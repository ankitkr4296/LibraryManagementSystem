package com.library.event;

import java.util.logging.Logger;

/** Writes every event to the log, giving a complete audit trail. */
public class AuditLogListener implements LibraryEventListener {
    private static final Logger LOG = Logger.getLogger(AuditLogListener.class.getName());

    @Override
    public void onEvent(LibraryEvent event) {
        LOG.info("EVENT " + event);
    }
}
