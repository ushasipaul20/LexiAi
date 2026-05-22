package com.lawyer.translator.repository;

import com.lawyer.translator.model.Hearing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface HearingRepository extends JpaRepository<Hearing, Long> {
    List<Hearing> findByCaseIdOrderByHearingDateAsc(Long caseId);
    
    List<Hearing> findByHearingDateBetweenOrderByHearingDateAsc(LocalDateTime start, LocalDateTime end);
    
    List<Hearing> findByHearingDateAfterOrderByHearingDateAsc(LocalDateTime date);
}
