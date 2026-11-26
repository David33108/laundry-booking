package laundry.view;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

import laundry.controller.AdminController;
import laundry.model.User;

// Base for the Admin tabs that show a table: search bar on top, table in the middle,
// buttons at the bottom. The first column of every table must be the row's ID (an int).
public abstract class AdminTab extends JPanel {

    protected final User admin;
    protected final AdminController controller;
    protected final DefaultTableModel model;
    protected final JTable table;
    private final JTextField searchField = new JTextField(22);
    private final JPanel buttonBar = new JPanel(new FlowLayout(FlowLayout.LEFT));

    protected AdminTab(User admin, String[] columns, String searchHint) {
        this.admin = admin;
        this.controller = new AdminController(admin);
        this.model = new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        this.table = new JTable(model);
        table.setAutoCreateRowSorter(true);   // click a column header to sort

        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JButton searchBtn = new JButton("Search");
        JButton showAllBtn = new JButton("Show All");
        JPanel searchBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        searchBar.add(new JLabel("Search " + searchHint + ":"));
        searchBar.add(searchField);
        searchBar.add(searchBtn);
        searchBar.add(showAllBtn);

        add(searchBar, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buttonBar, BorderLayout.SOUTH);

        searchField.addActionListener(e -> refresh());
        searchBtn.addActionListener(e -> refresh());
        showAllBtn.addActionListener(e -> {
            searchField.setText("");
            refresh();
        });
    }

    // Each subclass returns the rows to show for the search keyword (empty = everything)
    protected abstract List<Object[]> loadRows(String keyword);

    public void refresh() {
        int selectedId = -1;
        int row = table.getSelectedRow();
        if (row >= 0) selectedId = (int) table.getValueAt(row, 0);

        model.setRowCount(0);
        for (Object[] r : loadRows(searchField.getText().trim())) model.addRow(r);

        if (selectedId >= 0) {
            for (int i = 0; i < model.getRowCount(); i++) {
                if ((int) model.getValueAt(i, 0) == selectedId) {
                    int view = table.convertRowIndexToView(i);
                    table.setRowSelectionInterval(view, view);
                    break;
                }
            }
        }
    }

    protected void addButton(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(e -> action.run());
        buttonBar.add(button);
    }

    // ID of the selected row, or -1 (after telling the Admin to select one)
    protected int selectedId() {
        int row = table.getSelectedRow();
        if (row < 0) {
            showError("Please select a row first.");
            return -1;
        }
        return (int) table.getValueAt(row, 0);
    }

    // Text in a column of the selected row
    protected String selectedText(int column) {
        return String.valueOf(table.getValueAt(table.getSelectedRow(), column));
    }

    protected boolean ask(String title, Object[] form) {
        return JOptionPane.showConfirmDialog(this, form, title,
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION;
    }

    protected boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, "Confirm",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    protected void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    // Shows the error (if there is one) and refreshes the table
    protected void finish(String error) {
        if (error != null) showError(error);
        refresh();
    }
}
