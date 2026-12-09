package com.datastraw.roster.entity;

import jakarta.persistence.*;
import lombok.*;

/** Links an employee to a process. isPrimary=false means backup resource. */
@Entity
@Table(name = "assignments", uniqueConstraints = @UniqueConstraint(columnNames = { "employee_id", "process_id" }))
@Getter
@Setter
@NoArgsConstructor
public class Assignment {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "employee_id")
  private Employee employee;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "process_id")
  private BrandProcess process;

  @Column(name = "is_primary", nullable = false)
  private boolean primary = true;
}