package laundry;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import laundry.util.DBConnection;
import laundry.util.DemoData;
import laundry.view.LoginFrame;

public class Main {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // keep the default look if the system one is not available
        }
        DBConnection.initDatabase();
        // Refresh the demo data once per program start, so the timeline is never empty
        String demoMessage = DemoData.load();
        if (demoMessage != null) System.err.println(demoMessage);
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}