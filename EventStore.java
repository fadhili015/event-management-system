package eventsms;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads and saves {@link Event}s to a JSON file on disk.
 *
 * <p>This is a deliberately small, dependency-free JSON reader/writer that
 * handles the flat array-of-objects shape used by this application. It is not a
 * general-purpose JSON library: it assumes well-formed input that it wrote
 * itself, and parses defensively but not exhaustively.</p>
 */
public class EventStore {

    private final Path file;

    public EventStore(Path file) {
        this.file = file;
    }

    public Path getFile() { return file; }

    /* ----- loading ------------------------------------------------------- */

    public List<Event> load() {
        List<Event> result = new ArrayList<>();
        if (!Files.exists(file)) {
            return result;
        }
        String json;
        try {
            json = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("Could not read events file: " + e.getMessage());
            return result;
        }
        // Split into object blocks delimited by { ... } at the top level.
        List<String> objects = splitTopLevelObjects(json);
        for (String obj : objects) {
            Event e = parseObject(obj);
            if (e != null) result.add(e);
        }
        return result;
    }

    /** Splits a JSON array body into the string form of each top-level object. */
    private static List<String> splitTopLevelObjects(String json) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = -1;
        boolean inString = false;
        boolean escape = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inString) {
                if (escape) { escape = false; }
                else if (c == '\\') { escape = true; }
                else if (c == '"') { inString = false; }
                continue;
            }
            if (c == '"') { inString = true; }
            else if (c == '{') {
                if (depth == 0) start = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0 && start >= 0) {
                    out.add(json.substring(start, i + 1));
                    start = -1;
                }
            }
        }
        return out;
    }

    private Event parseObject(String obj) {
        try {
            String id         = field(obj, "id");
            String name       = unescape(field(obj, "name"));
            String category   = unescape(field(obj, "category"));
            LocalDate date    = LocalDate.parse(field(obj, "date"), DateTimeFormatter.ISO_LOCAL_DATE);
            LocalTime time    = LocalTime.parse(field(obj, "time"), DateTimeFormatter.ISO_LOCAL_TIME);
            String location   = unescape(field(obj, "location"));
            String organizer  = unescape(field(obj, "organizer"));
            int capacity      = parseInt(field(obj, "capacity"));
            int attendees     = parseInt(field(obj, "attendees"));
            String description= unescape(field(obj, "description"));
            return new Event(id, name, category, date, time, location, organizer,
                    capacity, attendees, description);
        } catch (Exception ex) {
            System.err.println("Skipping malformed event: " + ex.getMessage());
            return null;
        }
    }

    private static int parseInt(String s) {
        if (s == null || s.isBlank()) return 0;
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return 0; }
    }

    /** Extracts the value of {@code "key"} from a single JSON object string. */
    private static String field(String obj, String key) {
        // Group 1 = whole value, group 2 = string contents (escaped), group 3 = digits.
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(\"((?:\\\\.|[^\"\\\\])*)\"|([0-9]+))");
        Matcher m = p.matcher(obj);
        if (!m.find()) return "";
        if (m.group(2) != null) return m.group(2);   // string value (still escaped)
        return m.group(3);                            // numeric value
    }

    private static String unescape(String s) {
        if (s == null) return "";
        return s.replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace("\\n", "\n")
                .replace("\\t", "\t")
                .replace("\\r", "\r");
    }

    /* ----- saving -------------------------------------------------------- */

    public void save(List<Event> events) {
        StringBuilder sb = new StringBuilder();
        sb.append("[\n");
        for (int i = 0; i < events.size(); i++) {
            sb.append("  ").append(toJson(events.get(i)));
            if (i < events.size() - 1) sb.append(",");
            sb.append("\n");
        }
        sb.append("]\n");
        try {
            Files.createDirectories(file.getParent() == null ? Path.of(".") : file.getParent());
            Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("Could not write events file: " + e.getMessage());
        }
    }

    private static String toJson(Event e) {
        return String.format(
                "{\"id\":%s,\"name\":%s,\"category\":%s,\"date\":%s,\"time\":%s," +
                        "\"location\":%s,\"organizer\":%s,\"capacity\":%d,\"attendees\":%d," +
                        "\"description\":%s}",
                q(e.getId()), q(e.getName()), q(e.getCategory()),
                q(e.getFormattedDate()), q(e.getFormattedTime()),
                q(e.getLocation()), q(e.getOrganizer()),
                Math.max(0, e.getCapacity()), Math.max(0, e.getAttendees()),
                q(e.getDescription()));
    }

    /** Quote a string as a JSON literal, escaping special characters. */
    private static String q(String s) {
        if (s == null) s = "";
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\t' -> b.append("\\t");
                case '\r' -> b.append("\\r");
                default   -> {
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
                }
            }
        }
        return b.append('"').toString();
    }
}
