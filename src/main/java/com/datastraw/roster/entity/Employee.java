package com.datastraw.roster.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.DayOfWeek;

@Entity
@Table(name = "employees")
@Getter
@Setter
@NoArgsConstructor
public class Employee {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(length = 150)
  private String email;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "pod_id")
  private Pod pod;

  /** A PREFERENCE only. Coverage requirements always take priority. */
  @Enumerated(EnumType.STRING)
  @Column(name = "preferred_weekly_off")
  private DayOfWeek preferredWeeklyOff;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;
}