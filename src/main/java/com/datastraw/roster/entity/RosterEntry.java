package com.datastraw.roster.entity;

import com.datastraw.roster.enums.EntryStatus;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

/** One row per employee per day. */
@Entity
@Table(name = "roster_entries", uniqueConstraints = @UniqueConstraint(columnNames = { "roster_id", "employee_id",
    "entry_date" }))
@Getter
@Setter
@NoArgsConstructor
public class RosterEntry {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "roster_id")
  private Roster roster;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "employee_id")
  private Employee employee;

  @Column(name = "entry_date", nullable = false)
  private LocalDate date;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private EntryStatus status;

  /**
   * True when the manager edited this cell by hand (generator must not overwrite
   * it).
   */
  @Column(name = "is_manual_edit", nullable = false)
  private boolean manualEdit = false;
}