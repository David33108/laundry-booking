package laundry.view;

import javax.swing.*;
import java.util.ArrayList;
import java.util.List;

import laundry.model.User;

// Admin: manage user accounts. Search, add (User or Admin), edit, reset password, soft delete.
public class AdminUsersTab extends AdminTab {

    public AdminUsersTab(User admin) {
        super(admin, new String[]{"ID", "Username", "Name", "Room", "Role"},
                "(name, username, room)");
        addButton("Add User", this::onAdd);
        addButton("Edit", this::onEdit);
        addButton("Reset Password", this::onResetPassword);
        addButton("Delete", this::onDelete);
        refresh();
    }

    @Override
    protected List<Object[]> loadRows(String keyword) {
        List<Object[]> rows = new ArrayList<>();
        for (User u : controller.searchUsers(keyword)) {
            rows.add(new Object[]{u.getUserId(), u.getUsername(), u.getName(),
                    u.getRoomNo(), u.getRole()});
        }
        return rows;
    }

    private void onAdd() {
        JTextField username = new JTextField();
        JPasswordField password = new JPasswordField();
        JTextField name = new JTextField();
        JTextField room = new JTextField();
        JComboBox<String> role = new JComboBox<>(new String[]{User.ROLE_USER, User.ROLE_ADMIN});

        if (!ask("Add User", new Object[]{"Username:", username,
                "Password (at least 6 characters):", password, "Full name:", name,
                "Room number:", room, "Role:", role})) return;

        finish(controller.addUser(username.getText().trim(), new String(password.getPassword()),
                name.getText().trim(), room.getText().trim(), (String) role.getSelectedItem()));
    }

    private void onEdit() {
        int id = selectedId();
        if (id < 0) return;
        JTextField name = new JTextField(selectedText(2));
        JTextField room = new JTextField(selectedText(3));
        if (!ask("Edit User #" + id, new Object[]{"Full name:", name, "Room number:", room})) return;
        finish(controller.editUser(id, name.getText(), room.getText()));
    }

    private void onResetPassword() {
        int id = selectedId();
        if (id < 0) return;
        JPasswordField password = new JPasswordField();
        if (!ask("Reset Password", new Object[]{
                "New password for " + selectedText(1) + " (at least 6 characters):", password})) return;
        finish(controller.resetPassword(id, new String(password.getPassword())));
    }

    private void onDelete() {
        int id = selectedId();
        if (id < 0) return;
        if (!confirm("Delete user " + selectedText(1) + "?\n"
                + "Their upcoming bookings are cancelled and they can no longer log in (soft delete).")) return;
        finish(controller.deleteUser(id));
    }
}
