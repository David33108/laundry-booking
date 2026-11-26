package laundry.view;

import javax.swing.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import laundry.controller.BookingController;
import laundry.model.Booking;
import laundry.model.Machine;
import laundry.model.User;

// Admin: every booking of every user. Search, move (edit), cancel, soft delete.
public class AdminBookingsTab extends AdminTab {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingController bookings;

    public AdminBookingsTab(User admin, BookingController bookings) {
        super(admin, new String[]{"ID", "User", "Machine", "Date", "Start", "End", "Status", "Note"},
                "(user, machine, date, status, note)");
        this.bookings = bookings;
        addButton("Edit (move)", this::onEdit);
        addButton("Cancel Booking", this::onCancel);
        addButton("Delete", this::onDelete);
        refresh();
    }

    @Override
    protected List<Object[]> loadRows(String keyword) {
        bookings.releaseNoShows();
        Map<Integer, String> users = bookings.getUserLabels();
        Map<Integer, Machine> machines = bookings.getMachineMap();
        List<Object[]> rows = new ArrayList<>();
        for (Booking b : controller.getAllBookings(keyword)) {
            Machine m = machines.get(b.getMachineId());
            rows.add(new Object[]{b.getBookingId(),
                    users.getOrDefault(b.getUserId(), "?"),
                    m == null ? "(removed)" : m.getName(),
                    b.getStartTime().format(DATE), b.getStartTime().format(HM),
                    b.getEndTime().format(HM), b.getStatus(), b.getNote()});
        }
        return rows;
    }

    // Move a Booked / In Use booking to another machine and / or time
    private void onEdit() {
        int id = selectedId();
        if (id < 0) return;

        JComboBox<Machine> machineBox = new JComboBox<>(controller.getMachines().toArray(new Machine[0]));
        String currentMachine = selectedText(2);
        for (int i = 0; i < machineBox.getItemCount(); i++) {
            if (machineBox.getItemAt(i).getName().equals(currentMachine)) machineBox.setSelectedIndex(i);
        }
        JTextField dateField = new JTextField(selectedText(3));
        JTextField timeField = new JTextField(selectedText(4));

        if (!ask("Edit Booking #" + id, new Object[]{"Machine:", machineBox,
                "Date (yyyy-MM-dd):", dateField, "Start time (HH:mm):", timeField,
                "The end time follows the machine's cycle time."})) return;

        LocalDate date;
        LocalTime time;
        try {
            date = LocalDate.parse(dateField.getText().trim(), DATE);
            time = LocalTime.parse(timeField.getText().trim(), HM);
        } catch (DateTimeParseException ex) {
            showError("Use the formats yyyy-MM-dd (for example 2026-12-01) and HH:mm (for example 14:30).");
            return;
        }
        Machine machine = (Machine) machineBox.getSelectedItem();
        finish(controller.editBooking(id, machine.getMachineId(), date.atTime(time)));
    }

    private void onCancel() {
        int id = selectedId();
        if (id < 0) return;
        if (!confirm("Cancel booking #" + id + "?")) return;
        finish(bookings.cancel(admin, id));
    }

    private void onDelete() {
        int id = selectedId();
        if (id < 0) return;
        if (!confirm("Delete booking #" + id + "?\nIt will disappear from every list (soft delete).")) return;
        finish(controller.deleteBooking(id));
    }
}
