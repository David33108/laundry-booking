package laundry.view;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.StandardCategoryItemLabelGenerator;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.data.category.DefaultCategoryDataset;

import javax.swing.*;
import java.awt.*;
import java.util.List;

import laundry.controller.AdminController;
import laundry.model.User;
import laundry.util.DemoData;

// Admin: totals (calculation module) and two JFreeChart bar charts:
// completed uses per machine, and revenue per machine
public class AdminStatsTab extends JPanel {

    private static final Color BAR_COLOR = new Color(66, 133, 244);

    private final AdminController controller;
    private final JLabel revenueLabel = new JLabel();
    private final JLabel usesLabel = new JLabel();
    private final JLabel averageLabel = new JLabel();
    private final ChartPanel usagePanel;
    private final ChartPanel revenuePanel;

    public AdminStatsTab(User admin) {
        this.controller = new AdminController(admin);
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        Font big = revenueLabel.getFont().deriveFont(Font.BOLD, 16f);
        revenueLabel.setFont(big);
        usesLabel.setFont(big);
        averageLabel.setFont(big);

        JPanel summary = new JPanel(new FlowLayout(FlowLayout.LEFT, 40, 6));
        summary.add(revenueLabel);
        summary.add(usesLabel);
        summary.add(averageLabel);
        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.addActionListener(e -> refresh());
        summary.add(refreshBtn);
        JButton demoBtn = new JButton("Load Demo Data");
        demoBtn.addActionListener(e -> onLoadDemo());
        summary.add(demoBtn);
        add(summary, BorderLayout.NORTH);

        usagePanel = new ChartPanel(buildChart("Completed uses per machine", "Uses",
                new DefaultCategoryDataset(), true));
        revenuePanel = new ChartPanel(buildChart("Revenue per machine (RM)", "RM",
                new DefaultCategoryDataset(), false));
        JPanel charts = new JPanel(new GridLayout(1, 2, 8, 8));
        charts.add(usagePanel);
        charts.add(revenuePanel);
        add(charts, BorderLayout.CENTER);

        refresh();
    }

    public void refresh() {
        List<Object[]> rows = controller.getRevenueByMachine();
        DefaultCategoryDataset usage = new DefaultCategoryDataset();
        DefaultCategoryDataset revenue = new DefaultCategoryDataset();
        for (Object[] row : rows) {
            String machine = (String) row[0];
            usage.addValue((Integer) row[1], "Uses", machine);
            revenue.addValue((Double) row[2], "Revenue", machine);
        }
        usagePanel.setChart(buildChart("Completed uses per machine", "Uses", usage, true));
        revenuePanel.setChart(buildChart("Revenue per machine (RM)", "RM", revenue, false));

        revenueLabel.setText(String.format("Total revenue: RM%.2f", controller.getTotalRevenue()));
        usesLabel.setText("Logged uses: " + controller.getUsageStats()[0]);
        averageLabel.setText(String.format("Average usage time: %.1f min", controller.getAverageMinutes()));
    }

    // Fills the database with fake users, bookings and usage logs so everything can be tried quickly
    private void onLoadDemo() {
        if (JOptionPane.showConfirmDialog(this,
                "Add demo data?\n\n"
                        + "- 8 demo users (demo1 to demo8, password " + DemoData.DEMO_PASSWORD + ")\n"
                        + "- about 10 days of past bookings with usage logs\n"
                        + "- one machine in use now and a few upcoming bookings\n\n"
                        + "To remove it again: close the program and delete laundry.db.",
                "Load Demo Data", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        String message = DemoData.load();
        if (message != null) {
            JOptionPane.showMessageDialog(this, message, "Load Demo Data", JOptionPane.WARNING_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this, "Demo data loaded.");
        }
        refresh();
    }

    private JFreeChart buildChart(String title, String valueLabel,
                                  DefaultCategoryDataset data, boolean wholeNumbers) {
        JFreeChart chart = ChartFactory.createBarChart(title, "Machine", valueLabel, data,
                PlotOrientation.VERTICAL, false, true, false);
        CategoryPlot plot = chart.getCategoryPlot();
        plot.getDomainAxis().setCategoryLabelPositions(CategoryLabelPositions.UP_45);
        if (wholeNumbers) {
            ((NumberAxis) plot.getRangeAxis()).setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        }
        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setSeriesPaint(0, BAR_COLOR);
        renderer.setDefaultItemLabelGenerator(new StandardCategoryItemLabelGenerator());
        renderer.setDefaultItemLabelsVisible(true);
        return chart;
    }
}
