package com.lawyer.translator.repository;

import com.lawyer.translator.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByCaseId(Long caseId);
    List<Task> findByCaseIdOrderByDueDateAsc(Long caseId);
}
