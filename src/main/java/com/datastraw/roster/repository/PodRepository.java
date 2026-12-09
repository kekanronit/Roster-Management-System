package com.datastraw.roster.repository;

import com.datastraw.roster.entity.Pod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PodRepository extends JpaRepository<Pod, Long> {

  boolean existsByNameIgnoreCase(String name);

  boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

  List<Pod> findByLeadEmployeeId(Long leadEmployeeId);
}