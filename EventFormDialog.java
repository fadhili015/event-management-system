package eventsms;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Modal dialog used for creating and editing an {@link Event}. The dialog
 * collects all fields, validates them and returns a populated {@link Event}
 * (a new id is generated when creating).
 */
public class EventFormDialog extends JDialog {

    private final JTextField nameField      = new JTextField(24);
    private final JComboBox<String> catBox  = new JComboBox<>();
    private final JTextField dateField      = new JTextField(10); // yyyy-MM-dd
    private final JTextField timeField      = new JTextField(8);  // HH:mm
    private final JTextField locationField  = new JTextField(24);
    private final JTextField organizerField = new JTextField(24);
    private final JSpinner capacitySpinner  = new JSpinner(new SpinnerNumberModel(0, 0, 1_000_000, 1));
    private final JSpinner attendeesSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 1_000_000, 1));
    private final JTextArea  descArea       = new JTextArea(5, 30);

    private Event result;
    private final Event editing;

    public EventFormDialog(Frame owner, Event editing, List<String> categories) {
        super(owner, editing == null ? "Add Event" : "Edit Event", true);
        this.editing = editing;
        build(categories);
        populate();
        pack();
        setMinimumSize(new Dimension(460, 540));
        setLocationRelativeTo(owner);
    }

    /** @return the validated event, or {@code null} if the user cancelled. */
    public Event getResult() { return result; }

    private void build(List<String> categories) {
        JPanel content = new JPanel(new GridBagLayout());
        content.setBorder(new EmptyBorder(14, 16, 14, 16));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 5, 5, 5);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;

        catBox.setEditable(true);
        catBox.addItem("General");
        for (String cat : categories) {
            boolean present = false;
            for (int i = 0; i < catBox.getItemCount(); i++) {
                if (cat.equalsIgnoreCase(catBox.getItemAt(i))) { present = true; break; }
            }
            if (!present) catBox.addItem(cat);
        }

        int row = 0;
        addRow(content, c, row++, "Event name *:", nameField);
        addRow(content, c, row++, "Category:", catBox);
        addRow(content, c, row++, "Date * (yyyy-MM-dd):", dateField);
        addRow(content, c, row++, "Time * (HH:mm):", timeField);
        addRow(content, c, row++, "Location:", locationField);
        addRow(content, c, row++, "Organizer:", organizerField);
        addRow(content, c, row++, "Capacity:", capacitySpinner);
        addRow(content, c, row++, "Attendees:", attendeesSpinner);

        // description spans full width
        c.gridx = 0; c.gridy = row; c.gridwidth = 1; c.weightx = 0;
        content.add(new JLabel("Description:"), c);
        c.gridx = 1; c.gridy = row++; c.gridwidth = 2; c.weightx = 1; c.weighty = 1;
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        JScrollPane sp = new JScrollPane(descArea);
        sp.setPreferredSize(new Dimension(300, 90));
        content.add(sp, c);

        // button bar
        JButton save = new JButton("Save");
        JButton cancel = new JButton("Cancel");
        save.addActionListener(e -> onSave());
        cancel.addActionListener(e -> { result = null; dispose(); });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(cancel);
        buttons.add(save);
        getRootPane().setDefaultButton(save);

        c.gridx = 0; c.gridy = row; c.gridwidth = 3; c.weightx = 1; c.weighty = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        content.add(buttons, c);

        setContentPane(content);
    }

    private void addRow(JPanel p, GridBagConstraints c, int row, String label, JComponent field) {
        c.gridy = row;
        c.gridx = 0; c.gridwidth = 1; c.weightx = 0; c.fill = GridBagConstraints.NONE;
        p.add(new JLabel(label), c);
        c.gridx = 1; c.gridwidth = 2; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        p.add(field, c);
    }

    private void populate() {
        if (editing == null) {
            dateField.setText(LocalDate.now().plusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE));
            timeField.setText("09:00");
            return;
        }
        nameField.setText(editing.getName());
        catBox.setSelectedItem(editing.getCategory() == null ? "General" : editing.getCategory());
        dateField.setText(editing.getFormattedDate());
        timeField.setText(editing.getFormattedTime());
        locationField.setText(editing.getLocation());
        organizerField.setText(editing.getOrganizer());
        capacitySpinner.setValue(Math.max(0, editing.getCapacity()));
        attendeesSpinner.setValue(Math.max(0, editing.getAttendees()));
        descArea.setText(editing.getDescription());
    }

    private void onSave() {
        String name = nameField.getText().trim();
        String dateStr = dateField.getText().trim();
        String timeStr = timeField.getText().trim();
        if (name.isEmpty()) {
            warn("Event name is required."); return;
        }
        LocalDate date;
        LocalTime time;
        try {
            date = LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException ex) {
            warn("Date must be in the format yyyy-MM-dd."); return;
        }
        try {
            time = LocalTime.parse(timeStr, DateTimeFormatter.ISO_LOCAL_TIME);
        } catch (DateTimeParseException ex) {
            warn("Time must be in the format HH:mm (e.g. 14:30)."); return;
        }
        int capacity = (Integer) capacitySpinner.getValue();
        int attendees = (Integer) attendeesSpinner.getValue();
        if (capacity > 0 && attendees > capacity) {
            warn("Attendees cannot exceed capacity (" + capacity + ")."); return;
        }
        String category = catBox.getEditor().getItem() == null ? "General"
                : catBox.getEditor().getItem().toString().trim();
        if (category.isEmpty()) category = "General";

        String id = editing == null ? null : editing.getId();
        result = new Event(id, name, category, date, time,
                locationField.getText().trim(),
                organizerField.getText().trim(),
                capacity, attendees,
                descArea.getText());
        dispose();
    }

    private void warn(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Invalid input", JOptionPane.WARNING_MESSAGE);
    }
}
