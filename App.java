package eventsms;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Application entry point. Sets up the persistence store, loads events,
 * seeds a few sample events on first run, and shows the main window.
 */
public final class App {

    private App() {}

    public static void main(String[] args) {
        // Use the system look-and-feel for a more native appearance.
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // fall back to the cross-platform Metal L&F
        }

        Path dataFile = defaultDataFile();
        EventStore store = new EventStore(dataFile);
        EventManager manager = new EventManager(store);
        manager.load();
        if (manager.all().isEmpty()) {
            seed(manager);
            manager.save();
        }

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame(manager);
            frame.setVisible(true);
        });
    }

    /** {@code ~/.eventsms/events.json} by default. */
    private static Path defaultDataFile() {
        String home = System.getProperty("user.home", ".");
        return Path.of(home, ".eventsms", "events.json");
    }

    /** Seeds a handful of realistic events when the store is empty. */
    private static void seed(EventManager m) {
        LocalDate t = LocalDate.now();
        m.add(new Event(null, "Annual Tech Conference 2026", "Conference",
                t.plusDays(14), LocalTime.of(9, 0),
                "Grand Convention Center, Hall A", "Tech Innovators Inc.",
                300, 180, "Keynotes on AI, cloud and security. Networking lunch included."));
        m.add(new Event(null, "Spring Networking Mixer", "Networking",
                t.plusDays(3), LocalTime.of(18, 30),
                "Riverside Hotel, Rooftop Bar", "Local Business Alliance",
                80, 64, "Casual evening mixer for professionals across industries."));
        m.add(new Event(null, "Project Kick-off Workshop", "Workshop",
                t.plusDays(7), LocalTime.of(10, 0),
                "Innovation Lab, Building C", "PMO Team",
                25, 22, "Hands-on workshop to scope the new platform project."));
        m.add(new Event(null, "Charity Run for Education", "Charity",
                t.minusDays(10), LocalTime.of(7, 30),
                "Central Park, Start Line 3", "Education For All NGO",
                500, 470, "5km & 10km charity run. Proceeds fund scholarships."));
        m.add(new Event(null, "Quarterly Town Hall", "Internal",
                t.plusDays(1), LocalTime.of(14, 0),
                "Main Auditorium", "Executive Office",
                200, 150, "Company-wide update with Q&A session."));
    }
}
