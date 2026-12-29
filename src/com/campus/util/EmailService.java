package com.campus.util;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sends real emails via SMTP (JavaMail). Configure with system properties —
 * see README "Email notifications" section for provider-specific examples
 * (Gmail, Outlook/Office365, SendGrid, Mailtrap, etc).
 *
 * If smtp.host isn't set, the app just runs without email — nothing breaks,
 * in-app notifications still work. Sending happens on a background thread
 * so a slow/unreachable mail server never blocks an HTTP request.
 */
public class EmailService {

    private static final String HOST = System.getProperty("smtp.host", "");
    private static final String PORT = System.getProperty("smtp.port", "587");
    private static final String USERNAME = System.getProperty("smtp.username", "");
    private static final String PASSWORD = System.getProperty("smtp.password", "");
    private static final String FROM_ADDRESS = System.getProperty("smtp.from", USERNAME);
    private static final String FROM_NAME = System.getProperty("smtp.fromName", "Campus Maintenance Desk");
    // Implicit TLS (SMTPS) is the norm on port 465; STARTTLS is the norm on 587/25.
    private static final boolean IMPLICIT_SSL =
            Boolean.parseBoolean(System.getProperty("smtp.ssl", String.valueOf("465".equals(PORT))));
    private static final boolean STARTTLS =
            Boolean.parseBoolean(System.getProperty("smtp.starttls", String.valueOf(!IMPLICIT_SSL)));
    private static final boolean AUTH = USERNAME != null && !USERNAME.isEmpty();

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "email-sender");
        t.setDaemon(true);
        return t;
    });

    public static boolean isConfigured() {
        return HOST != null && !HOST.isEmpty();
    }

    /** Fire-and-forget send. Failures are logged, never thrown back at the caller. */
    public static void sendAsync(String toEmail, String subject, String body) {
        if (!isConfigured()) return;
        if (toEmail == null || toEmail.isEmpty()) return;
        POOL.submit(() -> {
            try {
                send(toEmail, subject, body);
                System.out.println("[email] sent to " + toEmail + " — " + subject);
            } catch (Exception e) {
                System.out.println("[email] FAILED to send to " + toEmail + ": " + e.getMessage());
            }
        });
    }

    private static void send(String toEmail, String subject, String body) throws MessagingException, UnsupportedEncodingException {
        Properties props = new Properties();
        props.put("mail.smtp.host", HOST);
        props.put("mail.smtp.port", PORT);
        props.put("mail.smtp.auth", String.valueOf(AUTH));
        props.put("mail.smtp.starttls.enable", String.valueOf(STARTTLS));
        props.put("mail.smtp.ssl.enable", String.valueOf(IMPLICIT_SSL));
        props.put("mail.smtp.connectiontimeout", "8000");
        props.put("mail.smtp.timeout", "8000");
        props.put("mail.smtp.writetimeout", "8000");
        // Needed for providers with certs from a different CA chain quirk (e.g. some campus relays);
        // harmless no-op for mainstream providers like Gmail/Outlook/SendGrid.
        props.put("mail.smtp.ssl.checkserveridentity", "true");

        Session session = AUTH
                ? Session.getInstance(props, new Authenticator() {
                    protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(USERNAME, PASSWORD);
                    }
                })
                : Session.getInstance(props);

        MimeMessage msg = new MimeMessage(session);
        msg.setFrom(new InternetAddress(FROM_ADDRESS, FROM_NAME));
        msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
        msg.setSubject(subject);
        msg.setText(body);

        Transport.send(msg);
    }
}
