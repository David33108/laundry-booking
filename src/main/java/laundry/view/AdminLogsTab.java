package laundry.view;

import javax.swing.*;
import java.util.List;

import laundry.model.User;

// Admin: usage logs written when a user presses Complete. Search, edit minutes, soft delete.
public class AdminLogsTab extends AdminTab {

    public AdminLogsTab(User admin) {
        super(admin, new String[]{"Log ID", "User", "Room", "Machine", "Booking Start",
                "Actual (min)", "Logged At"}, "(user, machine, date)");
        addButton("Edit Minutes", this::onEdit);
        addButton("Delete", this::onDelete);
        refresh();
    }

    @Override
    protected List<Object[]> loadRows(String keyword) {
        return controller.getLogs(keyword);
    }

    private void onEdit() {
        int id = selectedId();
        if (id < 0) return;
        String input = JOptionPane.showInputDialog(this,
                "Actual minutes for log #" + id + " (1 - 240):", selectedText(5));
        if (input == null) return;   // cancelled
        finish(controller.editLogMinutes(id, input));
    }

    private void onDelete() {
        int id = selectedId();
        if (id < 0) return;
        if (!confirm("Delete log #" + id + "? It no longer counts in the statistics (soft delete).")) return;
        finish(controller.deleteLog(id));
    }
}
