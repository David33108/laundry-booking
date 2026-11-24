package laundry;

import javax.swing.SwingUtilities;

public class Main {

    public static void main(String[] args) {
        DBConnection.initDatabase();
        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));
    }
}