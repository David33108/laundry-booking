package laundry.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import laundry.model.Machine;
import laundry.util.DBConnection;

public class MachineDAO {

    // Machines are always listed in the same order: Washers before Dryers, Small before Large,
    // then by name (so "Washer Small 2" comes before "Washer Small 10"). A new machine
    // therefore lands next to the machines of the same kind, not at the bottom.
    private static final String ORDER = "ORDER BY CASE type WHEN 'Washer' THEN 0 ELSE 1 END, "
            + "CASE size WHEN 'Small' THEN 0 ELSE 1 END, length(name), name, machine_id";

    private Machine map(ResultSet rs) throws SQLException {
        return new Machine(
                rs.getInt("machine_id"),
                rs.getString("name"),
                rs.getString("type"),
                rs.getString("size"),
                rs.getDouble("price"),
                rs.getInt("cycle_min"),
                rs.getString("status"),
                rs.getInt("is_deleted") == 1);
    }

    private List<Machine> queryList(String sql, Object... params) {
        List<Machine> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            System.err.println("MachineDAO query error: " + e.getMessage());
        }
        return list;
    }

    private boolean execute(String sql, Object... params) {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("MachineDAO execute error: " + e.getMessage());
            return false;
        }
    }

    public boolean insert(String name, String type, String size, double price, int cycleMin) {
        return execute("INSERT INTO machines (name, type, size, price, cycle_min) "
                + "VALUES (?, ?, ?, ?, ?)", name, type, size, price, cycleMin);
    }

    public List<Machine> getAll() {
        return queryList("SELECT * FROM machines WHERE is_deleted = 0 " + ORDER);
    }

    public Machine findById(int machineId) {
        List<Machine> list = queryList(
                "SELECT * FROM machines WHERE machine_id = ? AND is_deleted = 0", machineId);
        return list.isEmpty() ? null : list.get(0);
    }

    // Used by "Earliest Available" and by maintenance moves:
    // only machines that are Active (a machine under maintenance is skipped)
    public List<Machine> getByTypeAndSize(String type, String size) {
        return queryList("SELECT * FROM machines WHERE is_deleted = 0 "
                + "AND status = 'Active' AND type = ? AND size = ? " + ORDER,
                type, size);
    }

    // Search by name, type, size or status
    public List<Machine> search(String keyword) {
        String like = "%" + keyword + "%";
        return queryList("SELECT * FROM machines WHERE is_deleted = 0 "
                + "AND (name LIKE ? OR type LIKE ? OR size LIKE ? OR status LIKE ?) "
                + ORDER, like, like, like, like);
    }

    public boolean update(int machineId, String name, String type, String size,
                          double price, int cycleMin) {
        return execute("UPDATE machines SET name = ?, type = ?, size = ?, price = ?, "
                + "cycle_min = ? WHERE machine_id = ?",
                name, type, size, price, cycleMin, machineId);
    }

    public boolean setStatus(int machineId, String status) {
        return execute("UPDATE machines SET status = ? WHERE machine_id = ?", status, machineId);
    }

    public boolean softDelete(int machineId) {
        return execute("UPDATE machines SET is_deleted = 1 WHERE machine_id = ?", machineId);
    }
}
