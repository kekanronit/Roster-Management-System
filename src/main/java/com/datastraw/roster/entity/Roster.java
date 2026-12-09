package com.datastraw.roster.entity;

import com.datastraw.roster.enums.RosterStatus;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "rosters", uniqueConstraints = @UniqueConstraint(columnNames = { "roster_year", "roster_month" }))
@Getter
@Setter
@NoArgsConstructor
public class Roster {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "roster_year", nullable = false)
  private int year;

  @Column(name = "roster_month", nullable = false)
  private int month;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private RosterStatus status = RosterStatus.DRAFT;

  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  @PrePersist
  void onCreate() {
    createdAt = LocalDateTime.now();
  }
}