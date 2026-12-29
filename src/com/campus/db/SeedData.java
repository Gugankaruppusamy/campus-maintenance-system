package com.campus.db;

import com.campus.dao.ComplaintDAO;
import com.campus.dao.UserDAO;
import com.campus.model.Complaint;
import com.campus.model.User;
import com.campus.util.PasswordUtil;

import java.sql.SQLException;

/** Inserts demo accounts (and one sample complaint) the first time the app runs against an empty database. */
public class SeedData {

    public static final String DEMO_PASSWORD = "Passw0rd!";

    public static void run() {
        UserDAO userDAO = new UserDAO();
        ComplaintDAO complaintDAO = new ComplaintDAO();
        try {
            User existingStudent = userDAO.findByEmail("student@campus.edu");
            boolean freshStudent = (existingStudent == null);
            int studentId = freshStudent
                    ? createUser(userDAO, "Asha Verma", "student@campus.edu", "STUDENT", "CS21B045", "Computer Science", "Hostel B, Room 214", "9876500001")
                    : existingStudent.userId;

            User existingStaff = userDAO.findByEmail("staff@campus.edu");
            int staffId = existingStaff == null
                    ? createUser(userDAO, "Ravi Kumar", "staff@campus.edu", "STAFF", null, "Maintenance", null, "9876500002")
                    : existingStaff.userId;

            if (userDAO.findByEmail("admin@campus.edu") == null) {
                createUser(userDAO, "Priya Nair", "admin@campus.edu", "ADMIN", null, "Administration", null, "9876500003");
            }

            // Only add the sample complaint the very first time the student account is created,
            // so re-runs / backfills never duplicate it.
            if (freshStudent) {
                Complaint c = new Complaint();
                c.studentId = studentId;
                c.category = "Electrical";
                c.locationBuilding = "Hostel B";
                c.locationFloor = "2nd Floor";
                c.locationRoom = "214";
                c.description = "Ceiling fan makes a loud grinding noise and sometimes stops working.";
                c.priority = "MEDIUM";
                int complaintId = complaintDAO.create(c);
                complaintDAO.assignStaff(complaintId, staffId, studentId);
            }

            System.out.println("Demo accounts ready (password for all: " + DEMO_PASSWORD + "):");
            System.out.println("  Student -> student@campus.edu");
            System.out.println("  Staff   -> staff@campus.edu");
            System.out.println("  Admin   -> admin@campus.edu");
        } catch (SQLException e) {
            System.out.println("Seed data step skipped: " + e.getMessage());
        }
    }

    private static int createUser(UserDAO dao, String name, String email, String role, String rollNo, String dept, String room, String phone) throws SQLException {
        User u = new User();
        u.name = name;
        u.email = email;
        u.passwordSalt = PasswordUtil.generateSalt();
        u.passwordHash = PasswordUtil.hash(DEMO_PASSWORD, u.passwordSalt);
        u.role = role;
        u.rollNo = rollNo;
        u.department = dept;
        u.roomNo = room;
        u.phone = phone;
        u.status = "ACTIVE";
        return dao.create(u);
    }
}
