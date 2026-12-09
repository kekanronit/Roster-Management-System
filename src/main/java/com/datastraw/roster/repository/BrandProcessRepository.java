package com.datastraw.roster.repository;

import com.datastraw.roster.entity.BrandProcess;
import com.datastraw.roster.enums.ProcessType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BrandProcessRepository extends JpaRepository<BrandProcess, Long> {

  @Query("select p from BrandProcess p join fetch p.brand order by p.id")
  List<BrandProcess> findAllWithBrand();

  @Query("select p from BrandProcess p join fetch p.brand b where b.active = true order by p.id")
  List<BrandProcess> findAllWithActiveBrand();

  boolean existsByBrand_IdAndType(Long brandId, ProcessType type);

  boolean existsByBrand_IdAndTypeAndIdNot(Long brandId, ProcessType type, Long id);

  @Query("select p from BrandProcess p join fetch p.brand where p.id = :id")
  java.util.Optional<BrandProcess> findByIdWithBrand(@Param("id") Long id);
}