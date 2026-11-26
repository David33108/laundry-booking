package laundry.controller;

import laundry.dao.UserDAO;
import laundry.model.User;
import laundry.util.PasswordUtil;

public class AuthController {

    private final UserDAO userDAO = new UserDAO();

    // Returns the User on success, null if the username or password is wrong.
    // The same result is used for both cases so the screen cannot reveal which one failed.
    public User login(String username, String password) {
        if (username == null || password == null) return null;
        User user = userDAO.findByUsername(username.trim().toLowerCase());
        if (user == null) return null;
        return PasswordUtil.verify(password, user.getPasswordHash()) ? user : null;
    }

    // Self-registration: the role is always User. Returns null on success, or an error message.
    public String register(String username, String password, String confirm,
                           String name, String roomNo) {
        return createAccount(username, password, confirm, name, roomNo, User.ROLE_USER);
    }

    // Shared by register() and AdminController.addUser() (same package only)
    String createAccount(String username, String password, String confirm,
                         String name, String roomNo, String role) {
        if (username == null || password == null || confirm == null
                || name == null || roomNo == null) {
            return "All fields are required.";
        }
        String u = username.trim().toLowerCase();
        if (!u.matches("[a-z0-9_]{3,20}")) {
            return "Username must be 3-20 characters (letters, digits or underscore).";
        }
        if (password.length() < 6) return "Password must be at least 6 characters.";
        if (!password.equals(confirm)) return "Passwords do not match.";
        if (name.isBlank() || name.trim().length() > 40) return "Name must be 1-40 characters.";
        if (roomNo.isBlank()) return "Room number is required.";
        if (userDAO.usernameExists(u)) return "That username is already taken.";

        boolean saved = userDAO.insert(u, PasswordUtil.hash(password),
                name.trim(), roomNo.trim(), role);
        return saved ? null : "Failed to create the account.";
    }

    public User getUser(int userId) { return userDAO.findById(userId); }

    public String updateProfile(int userId, String name, String roomNo) {
        if (name.isBlank() || name.trim().length() > 40) return "Name must be 1-40 characters.";
        if (roomNo.isBlank()) return "Room number is required.";
        return userDAO.update(userId, name.trim(), roomNo.trim()) ? null : "Failed to update profile.";
    }

    public String changePassword(int userId, String oldPassword, String newPassword) {
        User user = userDAO.findById(userId);
        if (user == null) return "User not found.";
        if (!PasswordUtil.verify(oldPassword, user.getPasswordHash())) {
            return "Current password is incorrect.";
        }
        if (newPassword.length() < 6) return "New password must be at least 6 characters.";
        return userDAO.updatePassword(userId, PasswordUtil.hash(newPassword))
                ? null : "Failed to change password.";
    }
}