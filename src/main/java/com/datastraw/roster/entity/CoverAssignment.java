package com.datastraw.roster.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

/** A backup employee covering a process on one specific date. */
@Entity
@Table(name = "cover_assignments", uniqueConstraints = @UniqueConstraint(columnNames = { "roster_id", "process_id",
    "employee_id", "cover_date" }))
@Getter
@Setter
@NoArgsConstructor
public class CoverAssignment {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "roster_id")
  private Roster roster;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "process_id")
  private BrandProcess process;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "employee_id")
  private Employee employee;

  @Column(name = "cover_date", nullable = false)
  private LocalDate date;

  private String note;
}