package eventsms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * In-memory repository for {@link Event}s with filtering, sorting and
 * change-notification support. Persistence is delegated to
 * {@link EventStore}; this class owns the working list and business rules.
 */
public class EventManager {

    /** Observer interface used by the GUI to refresh when data changes. */
    public interface Listener { void onEventsChanged(); }

    private final List<Event> events = new ArrayList<>();
    private final List<Listener> listeners = new ArrayList<>();
    private final EventStore store;

    public EventManager(EventStore store) {
        this.store = store;
    }

    /* ----- lifecycle ----------------------------------------------------- */

    public void load() {
        events.clear();
        events.addAll(store.load());
    }

    public void save() {
        store.save(events);
    }

    /* ----- query --------------------------------------------------------- */

    public List<Event> all() {
        return Collections.unmodifiableList(events);
    }

    public Event findById(String id) {
        return events.stream().filter(e -> e.getId().equals(id)).findFirst().orElse(null);
    }

    /**
     * Returns the events matching the given filter, sorted by the given
     * comparator. Never returns {@code null}.
     */
    public List<Event> query(Predicate<Event> filter, Comparator<Event> sort) {
        return events.stream()
                .filter(filter == null ? e -> true : filter)
                .sorted(sort == null ? Comparator.comparing(Event::getStartDateTime) : sort)
                .collect(Collectors.toList());
    }

    /* ----- mutation ------------------------------------------------------ */

    public void add(Event e) {
        events.add(e);
        fireChanged();
    }

    public void update(Event updated) {
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i).getId().equals(updated.getId())) {
                events.set(i, updated);
                fireChanged();
                return;
            }
        }
    }

    public void delete(String id) {
        events.removeIf(e -> e.getId().equals(id));
        fireChanged();
    }

    public void delete(Event e) {
        delete(e.getId());
    }

    public void clear() {
        events.clear();
        fireChanged();
    }

    /* ----- statistics ---------------------------------------------------- */

    public int count() { return events.size(); }

    public long countUpcoming() {
        long t = events.stream().filter(e -> switch (e.getStatus()) {
            case UPCOMING, TODAY, ONGOING -> true;
            default -> false;
        }).count();
        return t;
    }

    public long countPast() {
        return events.stream().filter(e -> e.getStatus() == Event.Status.PAST).count();
    }

    public int totalAttendees() {
        return events.stream().mapToInt(Event::getAttendees).sum();
    }

    public int totalCapacity() {
        return events.stream().mapToInt(Event::getCapacity).sum();
    }

    public List<String> distinctCategories() {
        List<String> cats = events.stream()
                .map(Event::getCategory)
                .filter(c -> c != null && !c.isBlank())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
        return cats;
    }

    /* ----- listeners ----------------------------------------------------- */

    public void addListener(Listener l)  { listeners.add(l); }
    public void removeListener(Listener l){ listeners.remove(l); }

    private void fireChanged() {
        for (Listener l : listeners) l.onEventsChanged();
    }
}
