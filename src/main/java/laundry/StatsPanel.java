package laundry;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;

import javax.swing.*;
import java.awt.*;

public class StatsPanel extends JPanel {

    private final BookingController controller;
    private final JLabel infoLabel = new JLabel(" ");
    private final JPanel chartHolder = new JPanel(new BorderLayout());

    public StatsPanel(BookingController controller) {
        this.controller = controller;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        infoLabel.setFont(infoLabel.getFont().deriveFont(Font.BOLD, 14f));
        add(infoLabel, BorderLayout.NORTH);
        add(chartHolder, BorderLayout.CENTER);

        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.addActionListener(e -> refresh());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(refreshBtn);
        add(bottom, BorderLayout.SOUTH);

        refresh();
    }

    public void refresh() {
        int[] counts = controller.getSlotCounts();
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (int s = BookingController.FIRST_SLOT; s <= BookingController.LAST_SLOT; s++) {
            dataset.addValue(counts[s], "Bookings", String.format("%02d:00", s));
        }

        JFreeChart chart = ChartFactory.createBarChart(
                "Bookings per Time Slot", "Time Slot", "Number of Bookings",
                dataset, PlotOrientation.VERTICAL, false, true, false);

        chartHolder.removeAll();
        chartHolder.add(new ChartPanel(chart), BorderLayout.CENTER);
        chartHolder.revalidate();
        chartHolder.repaint();

        int peak = controller.getPeakSlot();
        String peakText = peak < 0 ? "No bookings yet" : BookingController.slotLabel(peak);
        infoLabel.setText("Peak time: " + peakText
                + "     |     Recommended (least busy): "
                + BookingController.slotLabel(controller.getRecommendedSlot()));
    }
}