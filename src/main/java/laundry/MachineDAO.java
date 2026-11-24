package laundry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class MachineDAO {

    public boolean insert(String type, String status) {
        String sql = "INSERT INTO machines (type, status) VALUES (?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, type);
            ps.setString(2, status);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.err.println("MachineDAO.insert error: " + e.getMessage());
            return false;
        }
    }

    public List<Machine> getAll() {
        return query("SELECT * FROM machines WHERE is_deleted = 0 ORDER BY machine_id", null);
    }

    // Search by type or status
    public List<Machine> search(String keyword) {
        String sql = "SELECT * FROM machines WHERE is_deleted = 0 "
                + "AND (type LIKE ? OR status LIKE ?) ORDER BY machine_id";
        return query(sql, "%" + keyword + "%");
    }

    public boolean update(int machineId, String type, String status) {
        String sql = "UPDATE machines SET type = ?, status = ? WHERE machine_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, type);
            ps.setString(2, status);
            ps.setInt(3, machineId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("MachineDAO.update error: " + e.getMessage());
            return false;
        }
    }

    public boolean softDelete(int machineId) {
        String sql = "UPDATE machines SET is_deleted = 1 WHERE machine_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, machineId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("MachineDAO.softDelete error: " + e.getMessage());
            return false;
        }
    }

    private List<Machine> query(String sql, String keyword) {
        List<Machine> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (keyword != null) {
                ps.setString(1, keyword);
                ps.setString(2, keyword);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Machine(
                            rs.getInt("machine_id"),
                            rs.getString("type"),
                            rs.getString("status"),
                            rs.getInt("is_deleted") == 1));
                }
            }
        } catch (SQLException e) {
            System.err.println("MachineDAO.query error: " + e.getMessage());
        }
        return list;
    }
}