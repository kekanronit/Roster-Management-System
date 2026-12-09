package com.datastraw.roster.entity;

import com.datastraw.roster.enums.CalendarType;
import com.datastraw.roster.enums.ProcessType;
import jakarta.persistence.*;
import lombok.*;

/**
 * A process (CS, ACC, NDR...) of a brand. Holds the operating-calendar rules.
 */
@Entity
@Table(name = "processes", uniqueConstraints = @UniqueConstraint(columnNames = { "brand_id", "type" }))
@Getter
@Setter
@NoArgsConstructor
public class BrandProcess {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "brand_id")
  private Brand brand;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private ProcessType type;

  @Enumerated(EnumType.STRING)
  @Column(name = "calendar_type", nullable = false)
  private CalendarType calendarType;

  @Column(name = "min_staff_weekday", nullable = false)
  private int minStaffWeekday = 1;

  @Column(name = "min_staff_sunday", nullable = false)
  private int minStaffSunday = 1;

  @Column(name = "min_staff_holiday", nullable = false)
  private int minStaffHoliday = 1;
}