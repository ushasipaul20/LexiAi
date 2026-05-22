package com.lawyer.translator.repository;

import com.lawyer.translator.model.Case;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CaseRepository extends JpaRepository<Case, Long> {
    List<Case> findByClientNameContainingIgnoreCaseOrCaseNumberContainingIgnoreCaseOrCourtNameContainingIgnoreCase(
            String clientName, String caseNumber, String courtName);
            
    Optional<Case> findByCaseNumber(String caseNumber);
}
