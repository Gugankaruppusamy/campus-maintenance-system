package com.campus.model;

public class Complaint {
    public int complaintId;
    public int studentId;
    public String studentName;   // joined, convenience for the UI
    public String studentEmail;  // joined, used to send email notifications
    public String studentPhone;  // joined, used to send SMS notifications
    public String category;
    public String locationBuilding;
    public String locationFloor;
    public String locationRoom;
    public String description;
    public String priority;      // LOW | MEDIUM | HIGH
    public String photoBefore;   // filename under /uploads
    public String photoAfter;
    public String status;        // PENDING | ACCEPTED | IN_PROGRESS | RESOLVED | CANNOT_RESOLVE | CANCELLED
    public Integer assignedStaffId;
    public String assignedStaffName;
    public String staffRemarks;
    public String createdAt;
    public String updatedAt;
}
