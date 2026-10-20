package hk.pawfect.booking.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "sitter_unavailable_dates")
@IdClass(UnavailableDateEntity.Key.class)
public class UnavailableDateEntity {

    @Id
    private String sitterId;

    @Id
    private LocalDate date;

    protected UnavailableDateEntity() {
    }

    public UnavailableDateEntity(String sitterId, LocalDate date) {
        this.sitterId = sitterId;
        this.date = date;
    }

    public LocalDate getDate() {
        return date;
    }

    public static class Key implements Serializable {

        private String sitterId;
        private LocalDate date;

        protected Key() {
        }

        public Key(String sitterId, LocalDate date) {
            this.sitterId = sitterId;
            this.date = date;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(sitterId, k.sitterId) && Objects.equals(date, k.date);
        }

        @Override
        public int hashCode() {
            return Objects.hash(sitterId, date);
        }
    }
}
