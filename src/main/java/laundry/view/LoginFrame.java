package laundry.view;

import javax.swing.*;
import java.awt.*;

import laundry.controller.AuthController;
import laundry.model.User;

public class LoginFrame extends JFrame {

    private final AuthController auth = new AuthController();
    private final JTextField usernameField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);

    public LoginFrame() {
        setTitle("Smart Laundry Room Booking System - Login");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(420, 340);
        setLocationRelativeTo(null);
        setResizable(false);

        JLabel title = new JLabel("Smart Laundry Room", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel subtitle = new JLabel("Booking System", SwingConstants.CENTER);
        subtitle.setFont(subtitle.getFont().deriveFont(14f));

        JButton loginBtn = new JButton("Login");
        JButton registerBtn = new JButton("Register");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttons.add(loginBtn);
        buttons.add(registerBtn);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        form.add(title, c);
        c.gridy = 1;
        form.add(subtitle, c);
        c.gridwidth = 1;
        c.gridy = 2; c.gridx = 0;
        form.add(new JLabel("Username:"), c);
        c.gridx = 1;
        form.add(usernameField, c);
        c.gridy = 3; c.gridx = 0;
        form.add(new JLabel("Password:"), c);
        c.gridx = 1;
        form.add(passwordField, c);
        c.gridy = 4; c.gridx = 0; c.gridwidth = 2;
        form.add(buttons, c);

        add(form);
        getRootPane().setDefaultButton(loginBtn);   // Enter key = Login
        loginBtn.addActionListener(e -> doLogin());
        registerBtn.addActionListener(e -> doRegister());
    }

    private void doLogin() {
        User user = auth.login(usernameField.getText(), new String(passwordField.getPassword()));
        if (user == null) {
            JOptionPane.showMessageDialog(this, "Wrong username or password.",
                    "Login failed", JOptionPane.ERROR_MESSAGE);
            passwordField.setText("");
            return;
        }
        dispose();
        new MainFrame(user).setVisible(true);
    }

    private void doRegister() {
        JTextField username = new JTextField();
        JPasswordField password = new JPasswordField();
        JPasswordField confirm = new JPasswordField();
        JTextField name = new JTextField();
        JTextField room = new JTextField();
        Object[] form = {
                "Username (3-20 letters, digits or _):", username,
                "Password (at least 6 characters):", password,
                "Confirm password:", confirm,
                "Full name:", name,
                "Room number:", room};

        // Keeps showing the form (with the typed text) until it succeeds or the user cancels
        while (true) {
            if (JOptionPane.showConfirmDialog(this, form, "Register",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
                return;
            }
            String error = auth.register(username.getText(), new String(password.getPassword()),
                    new String(confirm.getPassword()), name.getText(), room.getText());
            if (error == null) {
                JOptionPane.showMessageDialog(this, "Account created. You can log in now.");
                usernameField.setText(username.getText().trim().toLowerCase());
                passwordField.setText("");
                passwordField.requestFocus();
                return;
            }
            JOptionPane.showMessageDialog(this, error, "Registration failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}