package laundry.view;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import laundry.controller.AdminController;
import laundry.controller.BookingController;
import laundry.model.Machine;
import laundry.model.User;
import laundry.util.DateTimeUtil;

public class TimelineTab extends JPanel {

    private static final DateTimeFormatter DATE_LABEL =
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final User user;
    private final BookingController controller;
    private final TimelinePanel timeline = new TimelinePanel();
    private final JLabel dateLabel = new JLabel();
    private LocalDate date = LocalDate.now();
    private Runnable onChange = () -> { };

    public TimelineTab(User user, BookingController controller) {
        this.user = user;
        this.controller = controller;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JButton prevBtn = new JButton("< Previous day");
        JButton todayBtn = new JButton("Today");
        JButton nextBtn = new JButton("Next day >");
        JButton bookBtn = new JButton("Book");
        JButton earliestBtn = new JButton("Earliest Available");
        dateLabel.setFont(dateLabel.getFont().deriveFont(Font.BOLD, 15f));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        top.add(prevBtn);
        top.add(todayBtn);
        top.add(nextBtn);
        top.add(dateLabel);
        top.add(Box.createHorizontalStrut(24));
        top.add(bookBtn);
        top.add(earliestBtn);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(timeline), BorderLayout.CENTER);
        add(buildLegend(), BorderLayout.SOUTH);

        prevBtn.addActionListener(e -> { date = date.minusDays(1); refresh(); });
        nextBtn.addActionListener(e -> { date = date.plusDays(1); refresh(); });
        todayBtn.addActionListener(e -> { date = LocalDate.now(); refresh(); });
        bookBtn.addActionListener(e -> onBook());
        earliestBtn.addActionListener(e -> onEarliest());

        // Double-click a free spot to book it; an Admin double-clicks a machine name for maintenance
        timeline.setListener(new TimelinePanel.Listener() {
            @Override
            public void onSlotDoubleClick(Machine machine, LocalDateTime start) {
                bookSlot(machine, start);
            }

            @Override
            public void onMachineDoubleClick(Machine machine) {
                if (user.isAdmin()) toggleMaintenance(machine);
            }
        });

        // Refresh every 30 seconds so the red "now" line moves and No-Shows are released
        new javax.swing.Timer(30_000, e -> refresh()).start();
        refresh();
    }

    public void setOnChange(Runnable onChange) { this.onChange = onChange; }

    public void refresh() {
        dateLabel.setText(date.format(DATE_LABEL));
        // Only an Admin gets the user names. A normal user gets null, so names never reach the screen.
        Map<Integer, String> labels = user.isAdmin() ? controller.getUserLabels() : null;
        timeline.setData(user, date, controller.getMachines(),
                controller.getBookingsForDate(date), labels);
    }

    private JPanel buildLegend() {
        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 2));
        row1.add(new JLabel("White = free"));
        row1.add(new JLabel("<html><font color='#B0B0B0'>&#9632;</font> Booked by someone else</html>"));
        row1.add(new JLabel("<html><font color='#4285F4'>&#9632;</font> Your booking</html>"));
        row1.add(new JLabel("<html><font color='#0F46AA'>&#9632;</font> Your booking, in use</html>"));
        row1.add(new JLabel("<html><font color='#787878'>&#9632;</font> In use</html>"));
        row1.add(new JLabel("<html><font color='#D32F2F'>&#9633;</font> Cancelled / No-Show (red dashed)</html>"));
        row1.add(new JLabel("<html><font color='#D6D6D6'>&#9632;</font> Grey row = maintenance</html>"));
        row1.add(new JLabel("<html><font color='#E53935'>|</font> Now</html>"));

        String hint = "Tip: double-click a free spot in a machine row to book it. Hover over a block for details.";
        if (user.isAdmin()) hint += " Double-click a machine name to switch Maintenance on / off.";
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 2));
        row2.add(new JLabel(hint));

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.add(row1);
        p.add(row2);
        return p;
    }

    private void showError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }

    // Default start time in the Book dialog: the next 5-minute mark if today, otherwise 08:00
    private String defaultTime() {
        if (!date.equals(LocalDate.now())) return "08:00";
        LocalTime t = LocalTime.now().withSecond(0).withNano(0);
        int rem = t.getMinute() % BookingController.STEP_MIN;
        if (rem != 0) t = t.plusMinutes(BookingController.STEP_MIN - rem);
        if (t.getHour() < BookingController.OPEN_HOUR) t = LocalTime.of(BookingController.OPEN_HOUR, 0);
        return t.format(HM);
    }

    // Book by double-clicking a free spot: one confirmation window, no typing
    private void bookSlot(Machine machine, LocalDateTime start) {
        if (machine.isMaintenance()) {
            showError("This machine is under maintenance.");
            return;
        }
        LocalDateTime end = start.plusMinutes(machine.getCycleMin());
        String question = String.format("Book %s on %s%nfrom %s to %s (RM%.2f)?",
                machine.getName(), start.toLocalDate().format(DATE_LABEL),
                start.format(HM), end.format(HM), machine.getPrice());

        JComboBox<User> userBox = null;
        Object[] form;
        if (user.isAdmin()) {
            userBox = new JComboBox<>(new AdminController(user).getUsers().toArray(new User[0]));
            form = new Object[]{"Book for:", userBox, question};
        } else {
            form = new Object[]{question};
        }
        if (JOptionPane.showConfirmDialog(this, form, "Book",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        int targetUserId = user.isAdmin() ? ((User) userBox.getSelectedItem()).getUserId()
                : user.getUserId();
        String error = controller.book(user, targetUserId, machine.getMachineId(), start);
        if (error != null) showError(error);
        refresh();
        onChange.run();
    }

    // The "Book" button: pick a machine and type the time
    private void onBook() {
        // Machines under maintenance cannot be booked, so they are not offered
        List<Machine> machines = new ArrayList<>();
        for (Machine m : controller.getMachines()) {
            if (!m.isMaintenance()) machines.add(m);
        }
        if (machines.isEmpty()) {
            showError("There are no machines available to book.");
            return;
        }
        JComboBox<Machine> machineBox = new JComboBox<>(machines.toArray(new Machine[0]));
        JTextField timeField = new JTextField(defaultTime());
        String dateText = "Date: " + date.format(DATE_LABEL);

        JComboBox<User> userBox = null;
        Object[] form;
        if (user.isAdmin()) {
            userBox = new JComboBox<>(new AdminController(user).getUsers().toArray(new User[0]));
            form = new Object[]{"Book for:", userBox, "Machine:", machineBox, dateText,
                    "Start time (HH:mm, 24-hour):", timeField};
        } else {
            form = new Object[]{"Machine:", machineBox, dateText,
                    "Start time (HH:mm, 24-hour):", timeField,
                    "Rules: max " + BookingController.MAX_ACTIVE_BOOKINGS + " active bookings, up to "
                            + BookingController.MAX_DAYS_AHEAD + " days ahead."};
        }

        if (JOptionPane.showConfirmDialog(this, form, "New Booking",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        LocalTime time;
        try {
            time = LocalTime.parse(timeField.getText().trim(), HM);
        } catch (DateTimeParseException ex) {
            showError("Use 24-hour format with two digits, for example 09:30 or 14:30.");
            return;
        }

        Machine machine = (Machine) machineBox.getSelectedItem();
        int targetUserId = user.isAdmin() ? ((User) userBox.getSelectedItem()).getUserId()
                : user.getUserId();
        String error = controller.book(user, targetUserId, machine.getMachineId(), date.atTime(time));
        if (error != null) {
            showError(error);
        } else {
            JOptionPane.showMessageDialog(this, String.format("Booked %s on %s from %s to %s.",
                    machine.getName(), date.format(DATE_LABEL), time.format(HM),
                    time.plusMinutes(machine.getCycleMin()).format(HM)));
        }
        refresh();
        onChange.run();
    }

    private void onEarliest() {
        JComboBox<String> box = new JComboBox<>(new String[]{
                "Washer - Small", "Washer - Large", "Dryer - Small", "Dryer - Large"});
        if (JOptionPane.showConfirmDialog(this, new Object[]{"What do you need?", box},
                "Earliest Available", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        String[] parts = ((String) box.getSelectedItem()).split(" - ");
        BookingController.Suggestion s = controller.findEarliest(user, parts[0], parts[1]);
        if (s == null) {
            JOptionPane.showMessageDialog(this, "No free slot found in the next "
                    + BookingController.MAX_DAYS_AHEAD + " days.");
            return;
        }
        Machine m = s.getMachine();
        String msg = String.format("%s is free from %s (%d min, RM%.2f).%nBook it now?",
                m.getName(), DateTimeUtil.toText(s.getStart()), m.getCycleMin(), m.getPrice());
        if (JOptionPane.showConfirmDialog(this, msg, "Earliest Available",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        String error = controller.book(user, user.getUserId(), m.getMachineId(), s.getStart());
        if (error != null) showError(error);
        date = s.getStart().toLocalDate();   // jump to the day of the new booking
        refresh();
        onChange.run();
    }

    // Admin only: double-click a machine name switches it between Active and Maintenance.
    // One confirmation window; going into Maintenance shows how many bookings are affected.
    private void toggleMaintenance(Machine m) {
        AdminController admin = new AdminController(user);
        boolean toMaintenance = !m.isMaintenance();

        String question;
        if (toMaintenance) {
            int affected = admin.countAffectedBookings(m.getMachineId());
            question = "Set " + m.getName() + " to Maintenance?\n\n"
                    + affected + " upcoming booking(s) are affected.\n"
                    + "Each one is moved to another machine of the same type and size at the same time;\n"
                    + "if none is free, it is cancelled. A machine already in use is allowed to finish.";
        } else {
            question = "Set " + m.getName() + " back to Active?";
        }
        if (JOptionPane.showConfirmDialog(this, question, "Machine Maintenance",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        AdminController.MaintenanceResult result = admin.setMachineStatus(m.getMachineId(),
                toMaintenance ? Machine.STATUS_MAINTENANCE : Machine.STATUS_ACTIVE);
        if (result.getError() != null) {
            showError(result.getError());
        } else if (toMaintenance) {
            JOptionPane.showMessageDialog(this, m.getName() + " is now under maintenance.\n"
                    + "Moved to another machine: " + result.getMoved() + "\n"
                    + "Cancelled: " + result.getCancelled());
        }
        refresh();
        onChange.run();
    }
}
