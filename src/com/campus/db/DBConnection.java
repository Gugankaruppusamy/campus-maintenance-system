package com.campus.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {

    private static final String URL =
        System.getProperty("db.url", "jdbc:mysql://localhost:3306/campus_maintenance?allowPublicKeyRetrieval=true&useSSL=false");
    private static final String USER =
        System.getProperty("db.user", "campus_app");
    private static final String PASSWORD =
        System.getProperty("db.password", "campus_pass123");

    static {
        try {
            Class.forName("org.mariadb.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("JDBC driver not found on classpath (lib/mariadb-java-client.jar)", e);
        }
    }

    public static Connection get() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
