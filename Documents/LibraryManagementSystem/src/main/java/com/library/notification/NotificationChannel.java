package com.library.notification;

import com.library.model.Patron;

/** How a patron is contacted (email, SMS, ...). Implementations are interchangeable. */
public interface NotificationChannel {
    void send(Patron patron, String message);
}
