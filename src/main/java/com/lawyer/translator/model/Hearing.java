package com.lawyer.translator.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "hearings")
public class Hearing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long caseId;

    @Column(nullable = false)
    private LocalDateTime hearingDate;

    private String hearingType;
    private String courtroom;

    @Column(nullable = false)
    private String status = "Scheduled"; // Scheduled, Completed, Postponed

    @Lob
    @Column(columnDefinition = "TEXT")
    private String notes;

    public Hearing() {}

    public Hearing(Long caseId, LocalDateTime hearingDate, String hearingType, String courtroom, String status, String notes) {
        this.caseId = caseId;
        this.hearingDate = hearingDate;
        this.hearingType = hearingType;
        this.courtroom = courtroom;
        this.status = status != null ? status : "Scheduled";
        this.notes = notes;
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

    public LocalDateTime getHearingDate() {
        return hearingDate;
    }

    public void setHearingDate(LocalDateTime hearingDate) {
        this.hearingDate = hearingDate;
    }

    public String getHearingType() {
        return hearingType;
    }

    public void setHearingType(String hearingType) {
        this.hearingType = hearingType;
    }

    public String getCourtroom() {
        return courtroom;
    }

    public void setCourtroom(String courtroom) {
        this.courtroom = courtroom;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
