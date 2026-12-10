package com.github.kurs.diagnosis;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

// Termin wizyty; termin bez pacjenta jest wolny
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "visits")
public class Visit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String doctorName;
    @Column(nullable = false)
    private LocalDateTime startsAt;
    private String patientName;

    public boolean isFree() {
        return patientName == null;
    }

    public void book(String patientName) {
        this.patientName = patientName;
    }

    public void moveTo(LocalDateTime startsAt) {
        this.startsAt = startsAt;
    }
}
