package com.campus.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Loads config.properties (if it exists) from the project root and applies
 * every key/value pair as a System property — BEFORE any other class in the
 * app reads its configuration. This means real credentials (Gmail app
 * password, Twilio token, etc.) live in one plain-text file on your own
 * machine only. It is never read by anyone else, never needs pasting into
 * chat, and is excluded from version control via .gitignore.
 *
 * If config.properties doesn't exist, this does nothing — the app falls
 * back to whatever -D system properties were passed on the command line (or
 * defaults), exactly as before. Nothing breaks if you never create the file.
 */
public class ConfigLoader {

    public static void load() {
        Path path = Paths.get("config.properties").toAbsolutePath();
        if (!Files.exists(path)) {
            System.out.println("[config] No config.properties found — looked at: " + path);
            System.out.println("[config] (This is fine if you haven't set one up yet. If you HAVE created");
            System.out.println("[config]  one and still see this, it's not in the folder shown above — move");
            System.out.println("[config]  or recreate it there. See README \"Email notifications\".)");
            return; // nothing to do — not an error, just optional
        }
        Properties props = new Properties();
        try (FileInputStream in = new FileInputStream(path.toFile())) {
            props.load(in);
        } catch (IOException e) {
            System.out.println("[config] Found config.properties at " + path + " but couldn't read it: " + e.getMessage());
            return;
        }
        int count = 0;
        for (String key : props.stringPropertyNames()) {
            String value = props.getProperty(key);
            // Don't let an empty line accidentally blank out a real -D flag passed on the command line.
            if (value != null && !value.isEmpty()) {
                System.setProperty(key, value);
                count++;
            }
        }
        System.out.println("[config] Loaded " + count + " setting(s) from " + path);
    }
}
