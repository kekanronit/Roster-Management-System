package com.datastraw.roster.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "pods")
@Getter
@Setter
@NoArgsConstructor
public class Pod {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 100)
  private String name;

  /** ID of the employee who leads this pod. */
  @Column(name = "lead_employee_id")
  private Long leadEmployeeId;
}