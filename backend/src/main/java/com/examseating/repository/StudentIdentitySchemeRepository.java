package com.examseating.repository;

import com.examseating.entity.StudentIdentityScheme;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link StudentIdentityScheme}.
 */
public interface StudentIdentitySchemeRepository extends JpaRepository<StudentIdentityScheme, Long> {

    /** The scheme configured for one institution, if any. */
    Optional<StudentIdentityScheme> findFirstByInstitutionIdOrderByUpdatedAtDesc(Long institutionId);

    default Optional<StudentIdentityScheme> findByInstitutionId(Long institutionId) {
        return findFirstByInstitutionIdOrderByUpdatedAtDesc(institutionId);
    }

    Optional<StudentIdentityScheme> findByInstitutionIdAndRosterBatchId(Long institutionId, Long rosterBatchId);

    List<StudentIdentityScheme> findAllByInstitutionId(Long institutionId);

    /** Removes all schemes of one institution (used during tenant deletion). */
    void deleteByInstitutionId(Long institutionId);

    void deleteByInstitutionIdAndRosterBatchId(Long institutionId, Long rosterBatchId);
}
