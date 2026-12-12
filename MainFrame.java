package eventsms;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * The main application window. Shows a table of events with a toolbar for
 * creating / editing / deleting, a search box, a category filter and live
 * statistics. A side panel shows details of the selected event.
 */
public class MainFrame extends JFrame {

    private final EventManager manager;
    private final EventTableModel tableModel = new EventTableModel();
    private final JTable table = new JTable(tableModel);
    private final TableRowSorter<EventTableModel> sorter = new TableRowSorter<>(tableModel);

    private final JTextField searchField = new JTextField(18);
    private final JComboBox<String> categoryFilter = new JComboBox<>();
    private final JComboBox<String> statusFilter   = new JComboBox<>();
    private final JLabel statsLabel = new JLabel(" ");

    private final JTextArea detailArea = new JTextArea();
    private Action addAction, editAction, deleteAction, refreshAction;

    public MainFrame(EventManager manager) {
        super("Event Management System");
        this.manager = manager;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 680);
        setMinimumSize(new Dimension(880, 520));
        setLocationRelativeTo(null);
        buildActions();
        buildUi();
        manager.addListener(this::refreshFromModel);
        refreshFromModel();
    }

    /* ----- UI construction ---------------------------------------------- */

    private void buildUi() {
        setJMenuBar(buildMenuBar());

        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(8, 8, 8, 8));
        root.add(buildToolbar(), BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                buildTablePanel(), buildDetailPanel());
        split.setResizeWeight(0.72);
        split.setDividerLocation(760);
        root.add(split, BorderLayout.CENTER);

        root.add(statsLabel, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File");
        file.add(refreshAction);
        file.addSeparator();
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(e -> dispose());
        file.add(exit);
        bar.add(file);

        JMenu edit = new JMenu("Event");
        edit.add(addAction);
        edit.add(editAction);
        edit.add(deleteAction);
        bar.add(edit);

        JMenu help = new JMenu("Help");
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "<html><b>Event Management System</b><br><br>" +
                        "A Java Swing desktop application to create, manage,<br>" +
                        "view and organize events.<br><br>" +
                        "Events are stored as JSON in the user home directory.<br><br>" +
                        "Java 17+ &middot; Swing UI</html>",
                "About", JOptionPane.INFORMATION_MESSAGE));
        help.add(about);
        bar.add(help);
        return bar;
    }

    private JComponent buildToolbar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.add(addAction);
        bar.add(editAction);
        bar.add(deleteAction);
        bar.addSeparator();
        bar.add(refreshAction);
        bar.addSeparator();

        bar.add(new JLabel("Search:"));
        bar.add(searchField);
        searchField.setToolTipText("Filter by name, location, organizer or description");
        bar.addSeparator();

        bar.add(new JLabel("Category:"));
        categoryFilter.setPrototypeDisplayValue("Conference ");
        bar.add(categoryFilter);
        bar.addSeparator();

        bar.add(new JLabel("Status:"));
        statusFilter.setModel(new DefaultComboBoxModel<>(new String[]
                {"All", "Upcoming", "Today", "Ongoing", "Past"}));
        bar.add(statusFilter);
        bar.addSeparator();

        JButton clearFilters = new JButton("Clear filters");
        clearFilters.addActionListener(e -> {
            searchField.setText("");
            categoryFilter.setSelectedIndex(0);
            statusFilter.setSelectedIndex(0);
        });
        bar.add(clearFilters);

        // listeners
        searchField.addActionListener(e -> applyFilters());
        categoryFilter.addActionListener(e -> applyFilters());
        statusFilter.addActionListener(e -> applyFilters());

        return bar;
    }

    private JComponent buildTablePanel() {
        table.setRowSorter(sorter);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(false);
        table.setRowHeight(26);
        table.getColumnModel().getColumn(0).setPreferredWidth(200); // name
        table.getColumnModel().getColumn(1).setPreferredWidth(110); // date
        table.getColumnModel().getColumn(2).setPreferredWidth(70);  // time
        table.getColumnModel().getColumn(3).setPreferredWidth(180); // location
        table.getColumnModel().getColumn(4).setPreferredWidth(110); // category
        table.getColumnModel().getColumn(5).setPreferredWidth(110); // organizer
        table.getColumnModel().getColumn(6).setPreferredWidth(80);  // attendees
        table.getColumnModel().getColumn(7).setPreferredWidth(90);  // status

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateDetail();
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    editCurrent();
                }
            }
        });

        // color rows by status
        table.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override public java.awt.Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, v, sel, focus, row, col);
                if (!sel) {
                    int modelRow = t.convertRowIndexToModel(row);
                    Event.Status s = tableModel.rowAt(modelRow).getStatus();
                    setBackground(switch (s) {
                        case UPCOMING -> new Color(0xE8F4FD);
                        case TODAY    -> new Color(0xE8F8E8);
                        case ONGOING  -> new Color(0xFFF6D5);
                        case PAST     -> new Color(0xF1F1F1);
                    });
                    setForeground(Color.BLACK);
                }
                return this;
            }
        });

        return new JScrollPane(table);
    }

    private JComponent buildDetailPanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setBorder(new EmptyBorder(0, 4, 0, 0));
        JLabel title = new JLabel("Selected event");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
        panel.add(title, BorderLayout.NORTH);

        detailArea.setEditable(false);
        detailArea.setLineWrap(true);
        detailArea.setWrapStyleWord(true);
        detailArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        panel.add(new JScrollPane(detailArea), BorderLayout.CENTER);

        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 6));
        JButton edit = new JButton(editAction);
        edit.setHideActionText(false);
        JButton del = new JButton(deleteAction);
        b.add(edit); b.add(Box.createHorizontalStrut(6)); b.add(del);
        panel.add(b, BorderLayout.SOUTH);
        return panel;
    }

    /* ----- actions ------------------------------------------------------- */

    private void buildActions() {
        addAction = new AbstractAction("Add Event") {
            @Override public void actionPerformed(ActionEvent e) { addEvent(); }
        };
        editAction = new AbstractAction("Edit") {
            @Override public void actionPerformed(ActionEvent e) { editCurrent(); }
        };
        deleteAction = new AbstractAction("Delete") {
            @Override public void actionPerformed(ActionEvent e) { deleteCurrent(); }
        };
        refreshAction = new AbstractAction("Refresh") {
            @Override public void actionPerformed(ActionEvent e) {
                manager.load();
                refreshFromModel();
            }
        };
    }

    private void addEvent() {
        EventFormDialog dlg = new EventFormDialog(this, null, manager.distinctCategories());
        dlg.setVisible(true);
        Event created = dlg.getResult();
        if (created != null) {
            manager.add(created);
            manager.save();
            selectById(created.getId());
        }
    }

    private void editCurrent() {
        Event sel = currentSelection();
        if (sel == null) return;
        EventFormDialog dlg = new EventFormDialog(this, sel, manager.distinctCategories());
        dlg.setVisible(true);
        Event updated = dlg.getResult();
        if (updated != null) {
            manager.update(updated);
            manager.save();
            selectById(updated.getId());
        }
    }

    private void deleteCurrent() {
        Event sel = currentSelection();
        if (sel == null) return;
        int choice = JOptionPane.showConfirmDialog(this,
                "Delete event \"" + sel.getName() + "\"?",
                "Confirm delete", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            manager.delete(sel);
            manager.save();
        }
    }

    private Event currentSelection() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Select an event first.",
                    "No selection", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return tableModel.rowAt(table.convertRowIndexToModel(viewRow));
    }

    private void selectById(String id) {
        for (int i = 0; i < table.getRowCount(); i++) {
            int m = table.convertRowIndexToModel(i);
            if (tableModel.rowAt(m).getId().equals(id)) {
                table.setRowSelectionInterval(i, i);
                return;
            }
        }
    }

    /* ----- filtering & refresh ------------------------------------------ */

    private void refreshFromModel() {
        tableModel.setEvents(manager.all());
        // refresh category filter items
        String current = categoryFilter.getSelectedItem() == null ? null
                : categoryFilter.getSelectedItem().toString();
        categoryFilter.removeAllItems();
        categoryFilter.addItem("All");
        for (String cat : manager.distinctCategories()) categoryFilter.addItem(cat);
        if (current != null) categoryFilter.setSelectedItem(current);
        applyFilters();
        updateStats();
        updateDetail();
    }

    private void applyFilters() {
        String text = searchField.getText().trim().toLowerCase();
        String cat  = categoryFilter.getSelectedItem() == null ? "All"
                : categoryFilter.getSelectedItem().toString();
        String stat = statusFilter.getSelectedItem() == null ? "All"
                : statusFilter.getSelectedItem().toString();

        Predicate<Event> p = e -> {
            if (!text.isEmpty()) {
                String hay = (e.getName() + " " + e.getLocation() + " " + e.getOrganizer()
                        + " " + e.getCategory() + " " + e.getDescription()).toLowerCase();
                if (!hay.contains(text)) return false;
            }
            if (!"All".equals(cat) && !cat.equalsIgnoreCase(e.getCategory())) return false;
            if (!"All".equals(stat) && !stat.equalsIgnoreCase(e.getStatusLabel())) return false;
            return true;
        };
        List<RowFilter<EventTableModel, Integer>> rf = new ArrayList<>();
        rf.add(new RowFilter<>() {
            @Override public boolean include(Entry<? extends EventTableModel, ? extends Integer> entry) {
                int modelRow = entry.getIdentifier();
                return p.test(tableModel.rowAt(modelRow));
            }
        });
        try {
            sorter.setRowFilter(RowFilter.andFilter(rf));
        } catch (Exception ex) {
            sorter.setRowFilter(null);
        }
    }

    private void updateStats() {
        long upcoming = manager.countUpcoming();
        long past = manager.countPast();
        int attendees = manager.totalAttendees();
        int capacity = manager.totalCapacity();
        statsLabel.setText(String.format(
                "Total events: %d   |   Upcoming/Today/Ongoing: %d   |   Past: %d   |   " +
                        "Attendees: %d / capacity %d",
                manager.count(), upcoming, past, attendees, capacity));
    }

    private void updateDetail() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) { detailArea.setText("No event selected."); return; }
        Event e = tableModel.rowAt(table.convertRowIndexToModel(viewRow));
        StringBuilder sb = new StringBuilder();
        sb.append("Name:        ").append(nullSafe(e.getName())).append('\n');
        sb.append("Category:    ").append(nullSafe(e.getCategory())).append('\n');
        sb.append("Date:        ").append(e.getFormattedDate()).append('\n');
        sb.append("Time:        ").append(e.getFormattedTime()).append('\n');
        sb.append("Location:    ").append(nullSafe(e.getLocation())).append('\n');
        sb.append("Organizer:   ").append(nullSafe(e.getOrganizer())).append('\n');
        sb.append("Capacity:    ").append(e.getCapacity()).append('\n');
        sb.append("Attendees:   ").append(e.getAttendees());
        if (e.isFull()) sb.append("  (FULL)");
        sb.append('\n');
        sb.append("Status:      ").append(e.getStatusLabel()).append('\n');
        sb.append("ID:          ").append(e.getId()).append('\n');
        sb.append('\n').append("Description:").append('\n');
        sb.append(nullSafe(e.getDescription()).isEmpty() ? "(none)" : e.getDescription());
        detailArea.setText(sb.toString());
        detailArea.setCaretPosition(0);
    }

    private static String nullSafe(String s) { return s == null ? "" : s; }

    /* ----- table model --------------------------------------------------- */

    private static class EventTableModel extends AbstractTableModel {
        private final String[] COLS = {"Name", "Date", "Time", "Location",
                "Category", "Organizer", "Attendees", "Status"};
        private List<Event> rows = new ArrayList<>();

        void setEvents(List<Event> e) { rows = new ArrayList<>(e); fireTableDataChanged(); }
        Event rowAt(int i) { return rows.get(i); }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return COLS.length; }
        @Override public String getColumnName(int c) { return COLS[c]; }
        @Override public Class<?> getColumnClass(int c) {
            if (c == 6) return Integer.class;
            return String.class;
        }
        @Override public Object getValueAt(int r, int c) {
            Event e = rows.get(r);
            return switch (c) {
                case 0 -> e.getName();
                case 1 -> e.getFormattedDate();
                case 2 -> e.getFormattedTime();
                case 3 -> e.getLocation();
                case 4 -> e.getCategory();
                case 5 -> e.getOrganizer();
                case 6 -> e.getAttendees();
                case 7 -> e.getStatusLabel();
                default -> "";
            };
        }
    }
}
