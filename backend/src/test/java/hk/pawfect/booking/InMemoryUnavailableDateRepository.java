package hk.pawfect.booking;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryUnavailableDateRepository implements UnavailableDateRepository {

    private final Map<String, TreeSet<LocalDate>> dates = new ConcurrentHashMap<>();

    @Override
    public List<LocalDate> findBySitter(String sitterId) {
        return List.copyOf(dates.getOrDefault(sitterId, new TreeSet<>()));
    }

    @Override
    public List<LocalDate> findBySitterBetween(String sitterId, LocalDate from, LocalDate until) {
        return List.copyOf(dates.getOrDefault(sitterId, new TreeSet<>()).subSet(from, true, until, false));
    }

    @Override
    public void add(String sitterId, LocalDate date) {
        dates.computeIfAbsent(sitterId, k -> new TreeSet<>()).add(date);
    }

    @Override
    public void remove(String sitterId, LocalDate date) {
        dates.getOrDefault(sitterId, new TreeSet<>()).remove(date);
    }
}
