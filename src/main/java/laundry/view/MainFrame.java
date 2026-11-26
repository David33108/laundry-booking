package laundry.view;

import javax.swing.*;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;

import laundry.controller.AuthController;
import laundry.controller.BookingController;
import laundry.model.User;

public class MainFrame extends JFrame {

    public MainFrame(User user) {
        BookingController controller = new BookingController();
        AuthController auth = new AuthController();

        setTitle("Smart Laundry Room Booking System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 650);
        setLocationRelativeTo(null);

        // Top bar: who is logged in, change password, logout
        JLabel who = new JLabel("Logged in as " + user.getName() + " (" + user.getRole() + ")");
        who.setFont(who.getFont().deriveFont(Font.BOLD, 13f));
        JButton passwordBtn = new JButton("Change Password");
        JButton logoutBtn = new JButton("Logout");
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.add(passwordBtn);
        right.add(logoutBtn);
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        bar.add(who, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);

        TimelineTab timelineTab = new TimelineTab(user, controller);
        MyBookingsTab myTab = new MyBookingsTab(user, controller);
        timelineTab.setOnChange(myTab::refresh);
        myTab.setOnChange(timelineTab::refresh);

        // Each tab knows how to reload itself; it runs every time the tab is opened
        Map<Component, Runnable> refreshers = new HashMap<>();
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Timeline", timelineTab);
        refreshers.put(timelineTab, timelineTab::refresh);
        tabs.addTab("My Bookings", myTab);
        refreshers.put(myTab, myTab::refresh);

        // These tabs only exist when an Admin is logged in
        if (user.isAdmin()) {
            AdminBookingsTab bookingsTab = new AdminBookingsTab(user, controller);
            AdminUsersTab usersTab = new AdminUsersTab(user);
            AdminMachinesTab machinesTab = new AdminMachinesTab(user);
            AdminLogsTab logsTab = new AdminLogsTab(user);
            AdminStatsTab statsTab = new AdminStatsTab(user);

            tabs.addTab("All Bookings", bookingsTab);
            refreshers.put(bookingsTab, bookingsTab::refresh);
            tabs.addTab("Users", usersTab);
            refreshers.put(usersTab, usersTab::refresh);
            tabs.addTab("Machines", machinesTab);
            refreshers.put(machinesTab, machinesTab::refresh);
            tabs.addTab("Usage Logs", logsTab);
            refreshers.put(logsTab, logsTab::refresh);
            tabs.addTab("Statistics", statsTab);
            refreshers.put(statsTab, statsTab::refresh);
        }

        tabs.addChangeListener(e -> {
            Runnable refresh = refreshers.get(tabs.getSelectedComponent());
            if (refresh != null) refresh.run();
        });

        setLayout(new BorderLayout());
        add(bar, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);

        passwordBtn.addActionListener(e -> changePassword(user, auth));
        logoutBtn.addActionListener(e -> {
            dispose();
            new LoginFrame().setVisible(true);
        });
    }

    private void changePassword(User user, AuthController auth) {
        JPasswordField oldPw = new JPasswordField();
        JPasswordField newPw = new JPasswordField();
        JPasswordField confirm = new JPasswordField();
        Object[] form = {"Current password:", oldPw, "New password (at least 6 characters):", newPw,
                "Confirm new password:", confirm};
        if (JOptionPane.showConfirmDialog(this, form, "Change Password",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        String newText = new String(newPw.getPassword());
        if (!newText.equals(new String(confirm.getPassword()))) {
            JOptionPane.showMessageDialog(this, "The new passwords do not match.",
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String error = auth.changePassword(user.getUserId(), new String(oldPw.getPassword()), newText);
        if (error != null) {
            JOptionPane.showMessageDialog(this, error, "Error", JOptionPane.ERROR_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this, "Password changed.");
        }
    }
}
