package com.examseating.repository;

import com.examseating.entity.CohortRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CohortRuleRepository extends JpaRepository<CohortRule, Long> {

    List<CohortRule> findByInstitutionId(Long institutionId);

    List<CohortRule> findByInstitutionIdAndRosterBatchId(Long institutionId, Long rosterBatchId);

    Optional<CohortRule> findFirstByInstitutionIdAndScopeSignatureOrderByUpdatedAtDesc(Long institutionId, String scopeSignature);

    default Optional<CohortRule> findByInstitutionIdAndScopeSignature(Long institutionId, String scopeSignature) {
        return findFirstByInstitutionIdAndScopeSignatureOrderByUpdatedAtDesc(institutionId, scopeSignature);
    }

    Optional<CohortRule> findFirstByInstitutionIdAndRosterBatchIdAndScopeSignatureOrderByUpdatedAtDesc(Long institutionId, Long rosterBatchId, String scopeSignature);

    default Optional<CohortRule> findByInstitutionIdAndRosterBatchIdAndScopeSignature(Long institutionId, Long rosterBatchId, String scopeSignature) {
        return findFirstByInstitutionIdAndRosterBatchIdAndScopeSignatureOrderByUpdatedAtDesc(institutionId, rosterBatchId, scopeSignature);
    }

    void deleteByInstitutionId(Long institutionId);

    void deleteByInstitutionIdAndRosterBatchId(Long institutionId, Long rosterBatchId);
}
