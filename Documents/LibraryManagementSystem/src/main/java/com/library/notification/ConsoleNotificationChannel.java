package com.library.notification;

import com.library.model.Patron;
import java.util.logging.Logger;

/** Stand-in for a real email/SMS gateway. */
public class ConsoleNotificationChannel implements NotificationChannel {
    private static final Logger LOG = Logger.getLogger(ConsoleNotificationChannel.class.getName());

    @Override
    public void send(Patron patron, String message) {
        LOG.info("Notifying " + patron.getEmail());
        System.out.println("  [NOTIFY -> " + patron.getName() + " <" + patron.getEmail() + ">] " + message);
    }
}
