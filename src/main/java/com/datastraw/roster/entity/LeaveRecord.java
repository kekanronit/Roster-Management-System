package com.datastraw.roster.entity;

import com.datastraw.roster.enums.LeaveType;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

/** Planned leave or comp-off as a date range (inclusive). */
@Entity
@Table(name = "leaves")
@Getter
@Setter
@NoArgsConstructor
public class LeaveRecord {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "employee_id")
  private Employee employee;

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "end_date", nullable = false)
  private LocalDate endDate;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private LeaveType type;

  private String reason;

  public boolean covers(LocalDate d) {
    return !d.isBefore(startDate) && !d.isAfter(endDate);
  }
}