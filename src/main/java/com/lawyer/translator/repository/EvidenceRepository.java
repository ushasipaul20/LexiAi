package com.lawyer.translator.repository;

import com.lawyer.translator.model.Evidence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvidenceRepository extends JpaRepository<Evidence, Long> {
    List<Evidence> findByCaseId(Long caseId);
    List<Evidence> findByCaseIdOrderByUploadedAtDesc(Long caseId);
}
