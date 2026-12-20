package com.library.app;

import java.io.File;
import java.io.IOException;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/** Configures java.util.logging: console + rolling-free file log at logs/library.log. */
public final class LoggingConfig {
    private LoggingConfig() { }

    public static void init(Level level) {
        System.setProperty("java.util.logging.SimpleFormatter.format",
                "%1$tH:%1$tM:%1$tS %4$-7s %3$s - %5$s%6$s%n");
        LogManager.getLogManager().reset();
        Logger root = Logger.getLogger("");
        root.setLevel(level);

        java.util.logging.ConsoleHandler console = new java.util.logging.ConsoleHandler();
        console.setLevel(level);
        console.setFormatter(new SimpleFormatter());
        root.addHandler(console);

        try {
            new File("logs").mkdirs();
            Handler file = new FileHandler("logs/library.log", true);
            file.setLevel(level);
            file.setFormatter(new SimpleFormatter());
            root.addHandler(file);
        } catch (IOException | SecurityException e) {
            Logger.getLogger(LoggingConfig.class.getName()).log(Level.WARNING, "File logging disabled", e);
        }
    }
}
