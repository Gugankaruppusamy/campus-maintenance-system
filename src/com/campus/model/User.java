package com.campus.model;

/** Plain data holder. Public fields are serialized directly to JSON by Gson. */
public class User {
    public int userId;
    public String name;
    public String email;
    public transient String passwordHash; // never sent to the client
    public transient String passwordSalt; // never sent to the client
    public String role;       // STUDENT | STAFF | ADMIN
    public String rollNo;
    public String department;
    public String roomNo;
    public String phone;
    public String status;     // ACTIVE | BLOCKED
    public String createdAt;
}
