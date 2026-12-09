package com.datastraw.roster.repository;

import com.datastraw.roster.entity.Roster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RosterRepository extends JpaRepository<Roster, Long> {

  Optional<Roster> findByYearAndMonth(int year, int month);
}