package laundry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

public class MainFrame extends JFrame {

    private final BookingController controller = new BookingController();

    private final DefaultTableModel bookingModel = new DefaultTableModel(
            new String[]{"ID", "User ID", "Machine ID", "Date", "Time Slot"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final DefaultTableModel userModel = new DefaultTableModel(
            new String[]{"ID", "Name", "Room"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final DefaultTableModel machineModel = new DefaultTableModel(
            new String[]{"ID", "Type", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    private final JTable bookingTable = new JTable(bookingModel);
    private final JTable userTable = new JTable(userModel);
    private final JTable machineTable = new JTable(machineModel);

    private final StatsPanel statsPanel = new StatsPanel(controller);

    public MainFrame() {
        setTitle("Smart Laundry Room Booking System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(900, 560);
        setLocationRelativeTo(null);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Bookings", buildBookingPanel());
        tabs.addTab("Users", buildUserPanel());
        tabs.addTab("Machines", buildMachinePanel());
        tabs.addTab("Statistics", statsPanel);
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedComponent() == statsPanel) statsPanel.refresh();
        });
        add(tabs);

        loadBookings(controller.getBookings());
        loadUsers(controller.getUsers());
        loadMachines(controller.getMachines());
    }

    // ---------- Loaders ----------
    private void loadBookings(List<Booking> list) {
        bookingModel.setRowCount(0);
        for (Booking b : list) {
            bookingModel.addRow(new Object[]{b.getBookingId(), b.getUserId(),
                    b.getMachineId(), b.getBookingDate(), b.getSlotLabel()});
        }
    }

    private void loadUsers(List<User> list) {
        userModel.setRowCount(0);
        for (User u : list) {
            userModel.addRow(new Object[]{u.getUserId(), u.getName(), u.getRoomNo()});
        }
    }

    private void loadMachines(List<Machine> list) {
        machineModel.setRowCount(0);
        for (Machine m : list) {
            machineModel.addRow(new Object[]{m.getMachineId(), m.getType(), m.getStatus()});
        }
    }

    // ---------- Helpers ----------
    private void showError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }

    private int selectedId(JTable table) {
        int row = table.getSelectedRow();
        if (row < 0) {
            showError("Please select a row first.");
            return -1;
        }
        return (int) table.getValueAt(row, 0);
    }

    private JComboBox<Integer> slotCombo() {
        JComboBox<Integer> box = new JComboBox<>();
        for (int s = BookingController.FIRST_SLOT; s <= BookingController.LAST_SLOT; s++) box.addItem(s);
        box.setRenderer((list, value, index, sel, focus) ->
                new JLabel(BookingController.slotLabel(value)));
        return box;
    }

    // ---------- Bookings tab ----------
    private JPanel buildBookingPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JTextField searchField = new JTextField(18);
        JButton searchBtn = new JButton("Search");
        JButton showAll = new JButton("Show All");
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search (date or user name):"));
        top.add(searchField);
        top.add(searchBtn);
        top.add(showAll);
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(bookingTable), BorderLayout.CENTER);

        JButton addBtn = new JButton("New Booking");
        JButton editBtn = new JButton("Edit");
        JButton delBtn = new JButton("Delete");
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(addBtn);
        bottom.add(editBtn);
        bottom.add(delBtn);
        panel.add(bottom, BorderLayout.SOUTH);

        searchBtn.addActionListener(e -> loadBookings(controller.searchBookings(searchField.getText().trim())));
        showAll.addActionListener(e -> { searchField.setText(""); loadBookings(controller.getBookings()); });

        addBtn.addActionListener(e -> {
            List<User> users = controller.getUsers();
            List<Machine> machines = controller.getMachines();
            if (users.isEmpty() || machines.isEmpty()) {
                showError("Add at least one user and one machine first.");
                return;
            }
            JComboBox<User> userBox = new JComboBox<>(users.toArray(new User[0]));
            JComboBox<Machine> machineBox = new JComboBox<>(machines.toArray(new Machine[0]));
            JTextField dateField = new JTextField(java.time.LocalDate.now().toString());
            JComboBox<Integer> slotBox = slotCombo();
            slotBox.setSelectedItem(controller.getRecommendedSlot());

            Object[] form = {"User:", userBox, "Machine:", machineBox,
                    "Date (yyyy-MM-dd):", dateField,
                    "Time slot (default = least busy):", slotBox};
            if (JOptionPane.showConfirmDialog(this, form, "New Booking",
                    JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                String err = controller.addBooking(
                        ((User) userBox.getSelectedItem()).getUserId(),
                        ((Machine) machineBox.getSelectedItem()).getMachineId(),
                        dateField.getText().trim(), (Integer) slotBox.getSelectedItem());
                if (err != null) showError(err);
                loadBookings(controller.getBookings());
            }
        });

        editBtn.addActionListener(e -> {
            int id = selectedId(bookingTable);
            if (id < 0) return;
            List<Machine> machines = controller.getMachines();
            JComboBox<Machine> machineBox = new JComboBox<>(machines.toArray(new Machine[0]));
            JTextField dateField = new JTextField(
                    (String) bookingTable.getValueAt(bookingTable.getSelectedRow(), 3));
            JComboBox<Integer> slotBox = slotCombo();

            Object[] form = {"Machine:", machineBox, "Date (yyyy-MM-dd):", dateField,
                    "Time slot:", slotBox};
            if (JOptionPane.showConfirmDialog(this, form, "Edit Booking",
                    JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                String err = controller.editBooking(id,
                        ((Machine) machineBox.getSelectedItem()).getMachineId(),
                        dateField.getText().trim(), (Integer) slotBox.getSelectedItem());
                if (err != null) showError(err);
                loadBookings(controller.getBookings());
            }
        });

        delBtn.addActionListener(e -> {
            int id = selectedId(bookingTable);
            if (id < 0) return;
            if (JOptionPane.showConfirmDialog(this, "Delete this booking?", "Confirm",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                controller.deleteBooking(id);
                loadBookings(controller.getBookings());
            }
        });
        return panel;
    }

    // ---------- Users tab ----------
    private JPanel buildUserPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JTextField searchField = new JTextField(18);
        JButton searchBtn = new JButton("Search");
        JButton showAll = new JButton("Show All");
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search (name or room):"));
        top.add(searchField);
        top.add(searchBtn);
        top.add(showAll);
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(userTable), BorderLayout.CENTER);

        JButton addBtn = new JButton("Add User");
        JButton editBtn = new JButton("Edit");
        JButton delBtn = new JButton("Delete");
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(addBtn);
        bottom.add(editBtn);
        bottom.add(delBtn);
        panel.add(bottom, BorderLayout.SOUTH);

        searchBtn.addActionListener(e -> loadUsers(controller.searchUsers(searchField.getText().trim())));
        showAll.addActionListener(e -> { searchField.setText(""); loadUsers(controller.getUsers()); });

        addBtn.addActionListener(e -> {
            JTextField name = new JTextField();
            JTextField room = new JTextField();
            Object[] form = {"Name:", name, "Room no:", room};
            if (JOptionPane.showConfirmDialog(this, form, "Add User",
                    JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                String err = controller.addUser(name.getText(), room.getText());
                if (err != null) showError(err);
                loadUsers(controller.getUsers());
            }
        });

        editBtn.addActionListener(e -> {
            int id = selectedId(userTable);
            if (id < 0) return;
            int row = userTable.getSelectedRow();
            JTextField name = new JTextField((String) userTable.getValueAt(row, 1));
            JTextField room = new JTextField((String) userTable.getValueAt(row, 2));
            Object[] form = {"Name:", name, "Room no:", room};
            if (JOptionPane.showConfirmDialog(this, form, "Edit User",
                    JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                String err = controller.editUser(id, name.getText(), room.getText());
                if (err != null) showError(err);
                loadUsers(controller.getUsers());
            }
        });

        delBtn.addActionListener(e -> {
            int id = selectedId(userTable);
            if (id < 0) return;
            if (JOptionPane.showConfirmDialog(this, "Delete this user?", "Confirm",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                controller.deleteUser(id);
                loadUsers(controller.getUsers());
            }
        });
        return panel;
    }

    // ---------- Machines tab ----------
    private JPanel buildMachinePanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JTextField searchField = new JTextField(18);
        JButton searchBtn = new JButton("Search");
        JButton showAll = new JButton("Show All");
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search (type or status):"));
        top.add(searchField);
        top.add(searchBtn);
        top.add(showAll);
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(machineTable), BorderLayout.CENTER);

        JButton addBtn = new JButton("Add Machine");
        JButton editBtn = new JButton("Edit");
        JButton delBtn = new JButton("Delete");
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(addBtn);
        bottom.add(editBtn);
        bottom.add(delBtn);
        panel.add(bottom, BorderLayout.SOUTH);

        searchBtn.addActionListener(e -> loadMachines(controller.searchMachines(searchField.getText().trim())));
        showAll.addActionListener(e -> { searchField.setText(""); loadMachines(controller.getMachines()); });

        String[] types = {"Washer", "Dryer"};
        String[] statuses = {"Available", "Maintenance"};

        addBtn.addActionListener(e -> {
            JComboBox<String> typeBox = new JComboBox<>(types);
            JComboBox<String> statusBox = new JComboBox<>(statuses);
            Object[] form = {"Type:", typeBox, "Status:", statusBox};
            if (JOptionPane.showConfirmDialog(this, form, "Add Machine",
                    JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                String err = controller.addMachine((String) typeBox.getSelectedItem(),
                        (String) statusBox.getSelectedItem());
                if (err != null) showError(err);
                loadMachines(controller.getMachines());
            }
        });

        editBtn.addActionListener(e -> {
            int id = selectedId(machineTable);
            if (id < 0) return;
            JComboBox<String> typeBox = new JComboBox<>(types);
            JComboBox<String> statusBox = new JComboBox<>(statuses);
            int row = machineTable.getSelectedRow();
            typeBox.setSelectedItem(machineTable.getValueAt(row, 1));
            statusBox.setSelectedItem(machineTable.getValueAt(row, 2));
            Object[] form = {"Type:", typeBox, "Status:", statusBox};
            if (JOptionPane.showConfirmDialog(this, form, "Edit Machine",
                    JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                String err = controller.editMachine(id, (String) typeBox.getSelectedItem(),
                        (String) statusBox.getSelectedItem());
                if (err != null) showError(err);
                loadMachines(controller.getMachines());
            }
        });

        delBtn.addActionListener(e -> {
            int id = selectedId(machineTable);
            if (id < 0) return;
            if (JOptionPane.showConfirmDialog(this, "Delete this machine?", "Confirm",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                controller.deleteMachine(id);
                loadMachines(controller.getMachines());
            }
        });
        return panel;
    }
}