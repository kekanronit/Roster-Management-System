package com.datastraw.roster.repository;

import com.datastraw.roster.entity.Holiday;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface HolidayRepository extends JpaRepository<Holiday, Long> {

  List<Holiday> findByDateBetween(LocalDate from, LocalDate to);

  boolean existsByDate(LocalDate date);

  boolean existsByDateAndIdNot(LocalDate date, Long id);
}