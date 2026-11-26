package laundry.view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import laundry.controller.BookingController;
import laundry.model.Booking;
import laundry.model.Machine;
import laundry.model.User;

// Draws one day: x axis = time, y axis = one row per machine, a block = one booking
public class TimelinePanel extends JPanel {

    private static final int LABEL_W = 170;   // width of the machine-name column
    private static final int HEADER_H = 32;   // height of the hour labels
    private static final int ROW_H = 46;      // height of one machine row
    private static final int RIGHT_PAD = 24;
    private static final int BOTTOM_PAD = 12;
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private static final Color OTHERS = new Color(176, 176, 176);
    private static final Color OTHERS_IN_USE = new Color(120, 120, 120);
    private static final Color MINE = new Color(66, 133, 244);
    private static final Color MINE_IN_USE = new Color(15, 70, 170);
    private static final Color DONE = new Color(222, 222, 222);
    private static final Color MAINTENANCE_BG = new Color(214, 214, 214);
    private static final Color GHOST_FILL = new Color(255, 205, 210);
    private static final Color GHOST_LINE = new Color(211, 47, 47);
    private static final Color GHOST_TEXT = new Color(150, 30, 30);

    // What happens when the user double-clicks on the timeline
    public interface Listener {
        void onSlotDoubleClick(Machine machine, LocalDateTime start);   // a free spot in a row
        void onMachineDoubleClick(Machine machine);                     // a machine name
    }

    // One booking block on the screen (used to show the tooltip when the mouse is over it)
    private static class Block {
        final Rectangle area;
        final Booking booking;

        Block(Rectangle area, Booking booking) {
            this.area = area;
            this.booking = booking;
        }
    }

    private LocalDate date = LocalDate.now();
    private User viewer;
    private List<Machine> machines = new ArrayList<>();
    private List<Booking> bookings = new ArrayList<>();
    private Map<Integer, String> userLabels;   // only set for an Admin; null for a normal user
    private final Map<Integer, Integer> rowOfMachine = new HashMap<>();
    private final Map<Integer, Machine> machineById = new HashMap<>();
    private final List<Block> blocks = new ArrayList<>();
    private Listener listener;

    public TimelinePanel() {
        setBackground(Color.WHITE);
        setToolTipText(""); // switches tooltips on
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) handleDoubleClick(e.getPoint());
            }
        });
    }

    public void setListener(Listener listener) { this.listener = listener; }

    public void setData(User viewer, LocalDate date, List<Machine> machines,
                        List<Booking> bookings, Map<Integer, String> userLabels) {
        this.viewer = viewer;
        this.date = date;
        this.machines = machines;
        this.bookings = bookings;
        this.userLabels = userLabels;
        rowOfMachine.clear();
        machineById.clear();
        for (int i = 0; i < machines.size(); i++) {
            rowOfMachine.put(machines.get(i).getMachineId(), i);
            machineById.put(machines.get(i).getMachineId(), machines.get(i));
        }
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(900, HEADER_H + Math.max(1, machines.size()) * ROW_H + BOTTOM_PAD);
    }

    // A cancelled / no-show booking: it no longer blocks the machine
    private boolean isGhost(Booking b) {
        return Booking.STATUS_CANCELLED.equals(b.getStatus())
                || Booking.STATUS_NO_SHOW.equals(b.getStatus());
    }

    private double pxPerMin() {
        int totalMin = (BookingController.CLOSE_HOUR - BookingController.OPEN_HOUR) * 60;
        return (double) (getWidth() - LABEL_W - RIGHT_PAD) / totalMin;
    }

    // Double-click on a free spot -> book there; double-click on a machine name -> maintenance
    private void handleDoubleClick(Point p) {
        if (listener == null || p.y < HEADER_H) return;
        int row = (p.y - HEADER_H) / ROW_H;
        if (row >= machines.size()) return;
        Machine m = machines.get(row);

        if (p.x < LABEL_W) {
            listener.onMachineDoubleClick(m);
            return;
        }
        for (Block block : blocks) {
            if (!isGhost(block.booking) && block.area.contains(p)) return;   // clicked a booking
        }
        int totalMin = (BookingController.CLOSE_HOUR - BookingController.OPEN_HOUR) * 60;
        int minutes = (int) ((p.x - LABEL_W) / pxPerMin());
        if (minutes < 0 || minutes >= totalMin) return;
        minutes = minutes - minutes % BookingController.STEP_MIN;   // snap to 5 minutes
        listener.onSlotDoubleClick(m, date.atTime(BookingController.OPEN_HOUR, 0).plusMinutes(minutes));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        blocks.clear();

        int open = BookingController.OPEN_HOUR;
        int close = BookingController.CLOSE_HOUR;
        int totalMin = (close - open) * 60;
        int gridW = getWidth() - LABEL_W - RIGHT_PAD;
        double pxPerMin = (double) gridW / totalMin;   // how many pixels one minute takes
        int bottom = HEADER_H + machines.size() * ROW_H;

        // 1. Row backgrounds and machine names (a machine under maintenance is grey)
        for (int i = 0; i < machines.size(); i++) {
            Machine m = machines.get(i);
            int y = HEADER_H + i * ROW_H;
            if (m.isMaintenance()) {
                g.setColor(MAINTENANCE_BG);
            } else {
                g.setColor(i % 2 == 0 ? Color.WHITE : new Color(246, 247, 249));
            }
            g.fillRect(0, y, getWidth(), ROW_H);
            g.setColor(m.isMaintenance() ? new Color(110, 110, 110) : new Color(60, 60, 60));
            g.setFont(getFont().deriveFont(Font.BOLD, 13f));
            g.drawString(m.getName(), 10, y + 20);
            g.setColor(Color.GRAY);
            g.setFont(getFont().deriveFont(11f));
            g.drawString(String.format("RM%.2f  |  %d min", m.getPrice(), m.getCycleMin()), 10, y + 36);
        }

        // 2. Hour lines (solid) and half-hour lines (light) with the hour labels on top
        g.setFont(getFont().deriveFont(11f));
        FontMetrics fm = g.getFontMetrics();
        for (int h = open; h <= close; h++) {
            int x = LABEL_W + (int) Math.round((h - open) * 60 * pxPerMin);
            g.setColor(new Color(205, 208, 214));
            g.drawLine(x, HEADER_H - 6, x, bottom);
            String label = String.format("%02d:00", h);
            g.setColor(Color.DARK_GRAY);
            g.drawString(label, x - fm.stringWidth(label) / 2, HEADER_H - 12);
            if (h < close) {
                int xHalf = LABEL_W + (int) Math.round(((h - open) * 60 + 30) * pxPerMin);
                g.setColor(new Color(232, 234, 238));
                g.drawLine(xHalf, HEADER_H, xHalf, bottom);
            }
        }
        g.setColor(new Color(205, 208, 214));
        g.drawLine(0, HEADER_H, getWidth(), HEADER_H);

        // 2b. "Under maintenance" text in the grey rows
        g.setFont(getFont().deriveFont(Font.ITALIC, 12f));
        FontMetrics fmText = g.getFontMetrics();
        String maintenanceText = "Under maintenance - cannot be booked";
        for (int i = 0; i < machines.size(); i++) {
            if (!machines.get(i).isMaintenance()) continue;
            int textX = LABEL_W + (gridW - fmText.stringWidth(maintenanceText)) / 2;
            int textY = HEADER_H + i * ROW_H + ROW_H / 2 + 4;
            g.setColor(new Color(105, 105, 105));
            g.drawString(maintenanceText, textX, textY);
        }

        // 3. Booking blocks. Pass 0 = cancelled / no-show (drawn underneath), pass 1 = the rest.
        LocalDateTime windowStart = date.atTime(open, 0);
        LocalDateTime windowEnd = date.atTime(close, 0);
        for (int pass = 0; pass < 2; pass++) {
            for (Booking b : bookings) {
                boolean ghost = isGhost(b);
                if ((pass == 0) != ghost) continue;

                boolean mine = viewer != null && b.getUserId() == viewer.getUserId();
                // A cancelled / no-show booking is only shown to its owner and to an Admin
                if (ghost && !mine && userLabels == null) continue;

                Integer row = rowOfMachine.get(b.getMachineId());
                if (row == null) continue;
                LocalDateTime start = b.getStartTime().isBefore(windowStart) ? windowStart : b.getStartTime();
                LocalDateTime end = b.getEndTime().isAfter(windowEnd) ? windowEnd : b.getEndTime();
                if (!end.isAfter(start)) continue;

                int x1 = LABEL_W + (int) Math.round(Duration.between(windowStart, start).toMinutes() * pxPerMin);
                int x2 = LABEL_W + (int) Math.round(Duration.between(windowStart, end).toMinutes() * pxPerMin);
                int y = HEADER_H + row * ROW_H + 6;
                Rectangle rect = new Rectangle(x1, y, Math.max(x2 - x1, 3), ROW_H - 12);

                boolean inUse = Booking.STATUS_IN_USE.equals(b.getStatus());
                boolean done = Booking.STATUS_COMPLETED.equals(b.getStatus());

                String text;
                if (ghost) {
                    g.setColor(GHOST_FILL);
                    g.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 8, 8);
                    g.setColor(GHOST_LINE);
                    g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                            10f, new float[]{4f, 3f}, 0f));
                    g.drawRoundRect(rect.x, rect.y, rect.width - 1, rect.height - 1, 8, 8);
                    g.setStroke(new BasicStroke(1f));
                    text = (userLabels != null ? userLabels.getOrDefault(b.getUserId(), "?") + " - " : "")
                            + b.getStatus();
                } else {
                    Color color;
                    if (done) color = DONE;
                    else if (mine) color = inUse ? MINE_IN_USE : MINE;
                    else color = inUse ? OTHERS_IN_USE : OTHERS;
                    g.setColor(color);
                    g.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 8, 8);

                    // Text inside the block: an Admin sees the name, a normal user never does
                    if (userLabels != null) text = userLabels.getOrDefault(b.getUserId(), "?");
                    else text = mine ? "You" : "Booked";
                    if (inUse) text += " (in use)";
                    if (done) text += " (done)";
                }

                Shape oldClip = g.getClip();
                g.setClip(rect);
                if (ghost) g.setColor(GHOST_TEXT);
                else g.setColor(done ? new Color(90, 90, 90) : Color.WHITE);
                g.setFont(getFont().deriveFont(Font.BOLD, 11f));
                g.drawString(text, rect.x + 6, rect.y + rect.height / 2 + 4);
                g.setClip(oldClip);

                blocks.add(new Block(rect, b));
            }
        }

        // 4. Red line = now (only when the shown day is today)
        if (date.equals(LocalDate.now())) {
            LocalTime now = LocalTime.now();
            int nowMin = now.getHour() * 60 + now.getMinute() - open * 60;
            if (nowMin >= 0 && nowMin <= totalMin) {
                int x = LABEL_W + (int) Math.round(nowMin * pxPerMin);
                g.setColor(new Color(229, 57, 53));
                g.setStroke(new BasicStroke(2f));
                g.drawLine(x, HEADER_H - 6, x, bottom);
            }
        }
        g.dispose();
    }

    // Tooltip: hover over a block to see its details
    @Override
    public String getToolTipText(MouseEvent e) {
        // An Admin hovering over a machine name gets a hint
        if (viewer != null && viewer.isAdmin() && e.getX() < LABEL_W && e.getY() >= HEADER_H
                && (e.getY() - HEADER_H) / ROW_H < machines.size()) {
            return "Double-click to switch this machine between Active and Maintenance";
        }
        for (int i = blocks.size() - 1; i >= 0; i--) {
            Block block = blocks.get(i);
            if (!block.area.contains(e.getPoint())) continue;
            Booking b = block.booking;
            Machine m = machineById.get(b.getMachineId());
            boolean mine = viewer != null && b.getUserId() == viewer.getUserId();

            StringBuilder sb = new StringBuilder("<html><b>");
            sb.append(m == null ? "Machine" : m.getName()).append("</b><br>");
            sb.append(b.getStartTime().format(HM)).append(" - ").append(b.getEndTime().format(HM));
            sb.append("<br>Status: ").append(b.getStatus());
            if (userLabels != null) {
                sb.append("<br>Booked by: ").append(userLabels.getOrDefault(b.getUserId(), "?"));
            } else if (mine) {
                sb.append("<br>This is your booking");
            }
            // The note (delay / moved / cancelled reason) is only shown to the owner and to an Admin
            if (!b.getNote().isEmpty() && (mine || userLabels != null)) {
                sb.append("<br>Note: ").append(b.getNote());
            }
            sb.append("</html>");
            return sb.toString();
        }
        return null;
    }
}
