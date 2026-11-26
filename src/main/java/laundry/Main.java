package laundry;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import laundry.util.DBConnection;
import laundry.view.LoginFrame;

public class Main {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // keep the default look if the system one is not available
        }
        DBConnection.initDatabase();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}