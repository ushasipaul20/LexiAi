package com.lawyer.translator.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long caseId;

    @Column(nullable = false)
    private String description;

    private LocalDate dueDate;
    private String assignedTo;

    @Column(nullable = false)
    private String priority = "Medium"; // High, Medium, Low

    @Column(nullable = false)
    private String status = "Pending"; // Pending, In_Progress, Completed

    public Task() {}

    public Task(Long caseId, String description, LocalDate dueDate, String assignedTo, String priority, String status) {
        this.caseId = caseId;
        this.description = description;
        this.dueDate = dueDate;
        this.assignedTo = assignedTo;
        this.priority = priority != null ? priority : "Medium";
        this.status = status != null ? status : "Pending";
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCaseId() {
        return caseId;
    }

    public void setCaseId(Long caseId) {
        this.caseId = caseId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public String getAssignedTo() {
        return assignedTo;
    }

    public void setAssignedTo(String assignedTo) {
        this.assignedTo = assignedTo;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
