package laundry.view;

import javax.swing.*;
import java.util.ArrayList;
import java.util.List;

import laundry.controller.AdminController;
import laundry.model.Machine;
import laundry.model.User;

// Admin: manage machines. Search, add, edit, switch Active / Maintenance, soft delete.
public class AdminMachinesTab extends AdminTab {

    public AdminMachinesTab(User admin) {
        super(admin, new String[]{"ID", "Name", "Type", "Size", "Price (RM)", "Cycle (min)", "Status"},
                "(name, type, size, status)");
        addButton("Add Machine", this::onAdd);
        addButton("Edit", this::onEdit);
        addButton("Switch Maintenance / Active", this::onSwitchStatus);
        addButton("Delete", this::onDelete);
        refresh();
    }

    @Override
    protected List<Object[]> loadRows(String keyword) {
        List<Object[]> rows = new ArrayList<>();
        for (Machine m : controller.searchMachines(keyword)) {
            rows.add(new Object[]{m.getMachineId(), m.getName(), m.getType(), m.getSize(),
                    String.format("%.2f", m.getPrice()), m.getCycleMin(), m.getStatus()});
        }
        return rows;
    }

    private void onAdd() {
        JTextField name = new JTextField();
        JComboBox<String> type = new JComboBox<>(new String[]{Machine.TYPE_WASHER, Machine.TYPE_DRYER});
        JComboBox<String> size = new JComboBox<>(new String[]{Machine.SIZE_SMALL, Machine.SIZE_LARGE});
        JTextField price = new JTextField("4.00");
        JTextField cycle = new JTextField("30");

        if (!ask("Add Machine", new Object[]{"Name:", name, "Type:", type, "Size:", size,
                "Price (RM):", price, "Cycle time (minutes):", cycle})) return;

        finish(controller.addMachine(name.getText(), (String) type.getSelectedItem(),
                (String) size.getSelectedItem(), price.getText(), cycle.getText()));
    }

    private void onEdit() {
        int id = selectedId();
        if (id < 0) return;
        JTextField name = new JTextField(selectedText(1));
        JComboBox<String> type = new JComboBox<>(new String[]{Machine.TYPE_WASHER, Machine.TYPE_DRYER});
        type.setSelectedItem(selectedText(2));
        JComboBox<String> size = new JComboBox<>(new String[]{Machine.SIZE_SMALL, Machine.SIZE_LARGE});
        size.setSelectedItem(selectedText(3));
        JTextField price = new JTextField(selectedText(4));
        JTextField cycle = new JTextField(selectedText(5));

        if (!ask("Edit Machine #" + id, new Object[]{"Name:", name, "Type:", type, "Size:", size,
                "Price (RM):", price, "Cycle time (minutes):", cycle})) return;

        finish(controller.editMachine(id, name.getText(), (String) type.getSelectedItem(),
                (String) size.getSelectedItem(), price.getText(), cycle.getText()));
    }

    // One confirmation window. Going into Maintenance shows how many bookings are affected.
    private void onSwitchStatus() {
        int id = selectedId();
        if (id < 0) return;
        Machine machine = null;
        for (Machine m : controller.getMachines()) {
            if (m.getMachineId() == id) machine = m;
        }
        if (machine == null) return;

        boolean toMaintenance = !machine.isMaintenance();
        String question;
        if (toMaintenance) {
            int affected = controller.countAffectedBookings(id);
            question = "Set " + machine.getName() + " to Maintenance?\n\n"
                    + affected + " upcoming booking(s) are affected.\n"
                    + "Each one is moved to another machine of the same type and size at the same time;\n"
                    + "if none is free, it is cancelled. A machine already in use is allowed to finish.";
        } else {
            question = "Set " + machine.getName() + " back to Active?";
        }
        if (!confirm(question)) return;

        AdminController.MaintenanceResult result = controller.setMachineStatus(id,
                toMaintenance ? Machine.STATUS_MAINTENANCE : Machine.STATUS_ACTIVE);
        if (result.getError() == null && toMaintenance) {
            JOptionPane.showMessageDialog(this, machine.getName() + " is now under maintenance.\n"
                    + "Moved to another machine: " + result.getMoved() + "\n"
                    + "Cancelled: " + result.getCancelled());
        }
        finish(result.getError());
    }

    private void onDelete() {
        int id = selectedId();
        if (id < 0) return;
        if (!confirm("Delete machine " + selectedText(1) + "? (soft delete)")) return;
        finish(controller.deleteMachine(id));
    }
}
