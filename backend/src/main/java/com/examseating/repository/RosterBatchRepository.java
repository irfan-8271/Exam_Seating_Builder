package com.examseating.repository;

import com.examseating.entity.RosterBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RosterBatchRepository extends JpaRepository<RosterBatch, Long> {
    List<RosterBatch> findByInstitutionIdOrderByCreatedAtDesc(Long institutionId);
    Optional<RosterBatch> findByIdAndInstitutionId(Long id, Long institutionId);
    void deleteByInstitutionId(Long institutionId);
}
