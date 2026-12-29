package com.campus;
import com.campus.db.SeedData;
import com.campus.handlers.*;
import com.campus.util.ConfigLoader;
import com.campus.util.EmailService;
import com.campus.util.SmsService;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
public class Main {
    public static void main(String[] args) throws Exception {
        ConfigLoader.load(); // must run first — everything below reads config via System properties
        int port = Integer.parseInt(System.getProperty("server.port", "8080"));
        System.out.println("Connecting to database and checking demo data...");
        SeedData.run();
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(16));
        server.createContext("/api/register", new AuthHandler(AuthHandler.Action.REGISTER));
        server.createContext("/api/login", new AuthHandler(AuthHandler.Action.LOGIN));
        server.createContext("/api/logout", new AuthHandler(AuthHandler.Action.LOGOUT));
        server.createContext("/api/me", new AuthHandler(AuthHandler.Action.ME));
        server.createContext("/api/complaints", new ComplaintHandler());
        server.createContext("/api/users", new UserHandler());
        server.createContext("/api/stats", new StatsHandler());
        server.createContext("/api/announcements", new AnnouncementHandler());
        server.createContext("/api/notifications", new NotificationHandler());
        server.createContext("/uploads/", new StaticFileHandler("uploads", "/uploads"));
        server.createContext("/", new StaticFileHandler("web", ""));
        server.start();
        System.out.println("=================================================");
        System.out.println(" Campus Maintenance System running:");
        System.out.println(" http://localhost:" + port);
        System.out.println("=================================================");
        if (EmailService.isConfigured()) {
            System.out.println(" Email notifications: ON  — real emails WILL be sent to students'");
            System.out.println("                            Gmail addresses when a complaint is resolved.");
        } else {
            System.out.println(" Email notifications: OFF — students will only see the in-app bell");
            System.out.println("                            notification, no real email will be sent.");
            System.out.println("                            To send real email, copy config.properties.example");
            System.out.println("                            to config.properties, fill in your Gmail details,");
            System.out.println("                            and restart (see README).");
        }
        if (SmsService.isConfigured()) {
            System.out.println(" SMS notifications:   ON  — real text messages WILL be sent.");
        } else {
            System.out.println(" SMS notifications:   OFF — no real text messages will be sent.");
        }
        System.out.println("=================================================");
    }
}
