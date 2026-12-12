package eventsms;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a single event in the Event Management System.
 *
 * <p>The class is a plain data holder with sensible defaults and small helper
 * methods for computing the event's status (UPCOMING, TODAY, ONGOING, PAST) and
 * for parsing/formatting the date & time fields. It is immutable-by-convention:
 * the {@link EventManager} creates new instances when editing.</p>
 */
public final class Event {

    private final String id;
    private String name;
    private String category;
    private LocalDate date;
    private LocalTime time;
    private String location;
    private String organizer;
    private int capacity;
    private int attendees;
    private String description;

    public Event() {
        this.id = UUID.randomUUID().toString();
        this.name = "";
        this.category = "General";
        this.date = LocalDate.now();
        this.time = LocalTime.of(9, 0);
        this.location = "";
        this.organizer = "";
        this.capacity = 0;
        this.attendees = 0;
        this.description = "";
    }

    public Event(String id, String name, String category, LocalDate date, LocalTime time,
                 String location, String organizer, int capacity, int attendees,
                 String description) {
        this.id = id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
        this.name = name;
        this.category = category;
        this.date = date;
        this.time = time;
        this.location = location;
        this.organizer = organizer;
        this.capacity = capacity;
        this.attendees = attendees;
        this.description = description;
    }

    public String getId()                 { return id; }
    public String getName()               { return name; }
    public String getCategory()           { return category; }
    public LocalDate getDate()            { return date; }
    public LocalTime getTime()            { return time; }
    public String getLocation()           { return location; }
    public String getOrganizer()          { return organizer; }
    public int     getCapacity()          { return capacity; }
    public int     getAttendees()         { return attendees; }
    public String  getDescription()       { return description; }

    public void setName(String name)             { this.name = name; }
    public void setCategory(String category)     { this.category = category; }
    public void setDate(LocalDate date)          { this.date = date; }
    public void setTime(LocalTime time)          { this.time = time; }
    public void setLocation(String location)     { this.location = location; }
    public void setOrganizer(String organizer)   { this.organizer = organizer; }
    public void setCapacity(int capacity)        { this.capacity = capacity; }
    public void setAttendees(int attendees)      { this.attendees = attendees; }
    public void setDescription(String desc)      { this.description = desc; }

    /** Combined date+time for sorting and status computation. */
    public LocalDateTime getStartDateTime() {
        return LocalDateTime.of(date, time);
    }

    public enum Status { UPCOMING, TODAY, ONGOING, PAST }

    /** Computes the human-readable status of this event relative to "now". */
    public Status getStatus() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = getStartDateTime();
        LocalDateTime end = start.plusHours(2); // assume a default 2-hour window
        LocalDate today = LocalDate.now();
        if (date.isEqual(today)) {
            if (now.isBefore(start))      return Status.TODAY;     // happens later today
            if (now.isAfter(end))         return Status.PAST;
            return Status.ONGOING;
        }
        return start.isBefore(now) ? Status.PAST : Status.UPCOMING;
    }

    public String getStatusLabel() {
        return switch (getStatus()) {
            case UPCOMING -> "Upcoming";
            case TODAY    -> "Today";
            case ONGOING  -> "Ongoing";
            case PAST     -> "Past";
        };
    }

    /** True when the attendee count meets or exceeds the capacity. */
    public boolean isFull() {
        return capacity > 0 && attendees >= capacity;
    }

    public String getFormattedDate() {
        return date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    }

    public String getFormattedTime() {
        return time.format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Event e)) return false;
        return Objects.equals(id, e.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() {
        return name + " (" + getFormattedDate() + " " + getFormattedTime() + ")";
    }
}
