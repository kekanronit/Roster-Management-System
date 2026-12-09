package com.datastraw.roster.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

/** Special-day staffing rule, e.g. a sale day needing 2 people. */
@Entity
@Table(name = "coverage_overrides", uniqueConstraints = @UniqueConstraint(columnNames = { "process_id",
    "override_date" }))
@Getter
@Setter
@NoArgsConstructor
public class CoverageOverride {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "process_id")
  private BrandProcess process;

  @Column(name = "override_date", nullable = false)
  private LocalDate date;

  @Column(name = "min_staff", nullable = false)
  private int minStaff;

  private String reason;
}