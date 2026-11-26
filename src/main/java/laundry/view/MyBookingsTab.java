package laundry.view;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import laundry.controller.BookingController;
import laundry.model.Booking;
import laundry.model.Machine;
import laundry.model.User;

public class MyBookingsTab extends JPanel {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final int STATUS_COL = 5;
    private static final int MAX_NOTICE_LINES = 6;

    private final User user;
    private final BookingController controller;
    private Runnable onChange = () -> { };

    // What each booking looked like last time, to spot changes made behind the user's back
    private final Map<Integer, String> lastSeen = new HashMap<>();
    private boolean loaded = false;

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Machine", "Date", "Start", "End", "Status", "Note"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel warningLabel = new JLabel();

    public MyBookingsTab(User user, BookingController controller) {
        this.user = user;
        this.controller = controller;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        warningLabel.setForeground(new Color(180, 30, 30));
        warningLabel.setFont(warningLabel.getFont().deriveFont(Font.BOLD));
        warningLabel.setVisible(false);

        JPanel north = new JPanel();
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));
        north.add(new JLabel("Press Start when you put your clothes in. "
                + "Press Complete when you take them out."));
        north.add(new JLabel("Row colours: red = cancelled, orange = no-show, "
                + "blue = in use, grey = completed."));
        north.add(warningLabel);
        add(north, BorderLayout.NORTH);

        add(new JScrollPane(table), BorderLayout.CENTER);
        installRowColours();
        table.getColumnModel().getColumn(6).setPreferredWidth(260);

        JButton startBtn = new JButton("Start");
        JButton completeBtn = new JButton("Complete");
        JButton cancelBtn = new JButton("Cancel Booking");
        JButton refreshBtn = new JButton("Refresh");
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(startBtn);
        bottom.add(completeBtn);
        bottom.add(cancelBtn);
        bottom.add(refreshBtn);
        add(bottom, BorderLayout.SOUTH);

        startBtn.addActionListener(e -> {
            int id = selectedId();
            if (id < 0) return;
            String error = controller.startUsing(user, id);
            if (error != null) showError(error);
            else JOptionPane.showMessageDialog(this, "Started. Press Complete when you collect your clothes.");
            refresh(true);
            onChange.run();
        });

        completeBtn.addActionListener(e -> {
            int id = selectedId();
            if (id < 0) return;
            String error = controller.complete(user, id);
            if (error != null) showError(error);
            else JOptionPane.showMessageDialog(this, "Completed. Your usage has been logged.");
            refresh(true);
            onChange.run();
        });

        cancelBtn.addActionListener(e -> {
            int id = selectedId();
            if (id < 0) return;
            if (JOptionPane.showConfirmDialog(this, "Cancel this booking?", "Confirm",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            String error = controller.cancel(user, id);
            if (error != null) showError(error);
            else JOptionPane.showMessageDialog(this, "Booking cancelled.");
            refresh(true);
            onChange.run();
        });

        refreshBtn.addActionListener(e -> refresh());

        // Check every 30 seconds, so a booking that was cancelled / moved / delayed is noticed
        new javax.swing.Timer(30_000, e -> refresh()).start();
        refresh();
    }

    public void setOnChange(Runnable onChange) { this.onChange = onChange; }

    // Normal refresh: tells the user if something changed that they did not do themselves
    public void refresh() { refresh(false); }

    // silent = true after the user's own action (they already know what they did)
    private void refresh(boolean silent) {
        int selectedBookingId = table.getSelectedRow() < 0 ? -1
                : (int) table.getValueAt(table.getSelectedRow(), 0);

        model.setRowCount(0);
        Map<Integer, Machine> machines = controller.getMachineMap();
        LocalDateTime now = LocalDateTime.now();
        List<String> notices = new ArrayList<>();
        int attention = 0;

        for (Booking b : controller.getMyBookings(user)) {
            Machine m = machines.get(b.getMachineId());
            String machineName = m == null ? "(removed)" : m.getName();
            model.addRow(new Object[]{b.getBookingId(), machineName,
                    b.getStartTime().format(DATE), b.getStartTime().format(HM),
                    b.getEndTime().format(HM), b.getStatus(), b.getNote()});

            boolean hasNote = !b.getNote().isEmpty();
            boolean upcoming = b.getEndTime().isAfter(now);
            if (hasNote && upcoming) attention++;

            String key = b.getStatus() + "|" + b.getNote();
            String previous = lastSeen.get(b.getBookingId());
            boolean flagged = hasNote || Booking.STATUS_CANCELLED.equals(b.getStatus())
                    || Booking.STATUS_NO_SHOW.equals(b.getStatus());
            boolean notice;
            if (loaded) notice = previous != null && !previous.equals(key) && flagged;
            else notice = hasNote && upcoming;   // first load: only system changes still ahead
            if (notice) notices.add(describe(b, machineName));
            lastSeen.put(b.getBookingId(), key);
        }
        loaded = true;

        if (selectedBookingId >= 0) {
            for (int r = 0; r < model.getRowCount(); r++) {
                if ((int) model.getValueAt(r, 0) == selectedBookingId) {
                    table.setRowSelectionInterval(r, r);
                    break;
                }
            }
        }

        warningLabel.setVisible(attention > 0);
        warningLabel.setText(attention + " upcoming booking(s) were changed by the system. "
                + "See the Note column.");

        if (!silent && !notices.isEmpty()) {
            StringBuilder sb = new StringBuilder("Your booking(s) were changed:\n\n");
            for (int i = 0; i < notices.size() && i < MAX_NOTICE_LINES; i++) {
                sb.append(notices.get(i)).append("\n");
            }
            if (notices.size() > MAX_NOTICE_LINES) {
                sb.append("...and ").append(notices.size() - MAX_NOTICE_LINES).append(" more.\n");
            }
            String message = sb.toString();
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, message,
                    "Booking update", JOptionPane.WARNING_MESSAGE));
        }
    }

    private String describe(Booking b, String machineName) {
        String text = "- " + machineName + ", " + b.getStartTime().format(DATE) + " "
                + b.getStartTime().format(HM) + "-" + b.getEndTime().format(HM)
                + ": " + b.getStatus();
        if (!b.getNote().isEmpty()) text += " (" + b.getNote() + ")";
        return text;
    }

    // Colours a whole row by its status
    private void installRowColours() {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value,
                    boolean selected, boolean focus, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, value, selected, focus, row, col);
                if (!selected) {
                    String status = String.valueOf(t.getValueAt(row, STATUS_COL));
                    Color background = Color.WHITE;
                    Color foreground = Color.BLACK;
                    if (Booking.STATUS_CANCELLED.equals(status)) {
                        background = new Color(255, 220, 220);
                        foreground = new Color(160, 30, 30);
                    } else if (Booking.STATUS_NO_SHOW.equals(status)) {
                        background = new Color(255, 235, 200);
                        foreground = new Color(150, 80, 0);
                    } else if (Booking.STATUS_IN_USE.equals(status)) {
                        background = new Color(215, 232, 255);
                    } else if (Booking.STATUS_COMPLETED.equals(status)) {
                        background = new Color(238, 238, 238);
                        foreground = new Color(90, 90, 90);
                    }
                    c.setBackground(background);
                    c.setForeground(foreground);
                }
                return c;
            }
        };
        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(renderer);
        }
    }

    private int selectedId() {
        int row = table.getSelectedRow();
        if (row < 0) {
            showError("Please select a booking first.");
            return -1;
        }
        return (int) table.getValueAt(row, 0);
    }

    private void showError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }
}
