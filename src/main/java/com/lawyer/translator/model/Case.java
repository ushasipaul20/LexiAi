package com.lawyer.translator.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "cases")
public class Case {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String caseNumber;

    @Column(nullable = false)
    private String clientName;

    private String opposingParty;
    private String caseType;
    private String courtName;
    private String judgeName;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String description;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(nullable = false)
    private String status = "Active"; // Active, Pending, Closed, Won, Lost, Settled

    private LocalDateTime createdAt;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String aiBrief; // AI generated brief for the entire case

    public Case() {
        this.createdAt = LocalDateTime.now();
    }

    public Case(String caseNumber, String clientName, String opposingParty, String caseType, String courtName, String judgeName, String description, String status) {
        this.caseNumber = caseNumber;
        this.clientName = clientName;
        this.opposingParty = opposingParty;
        this.caseType = caseType;
        this.courtName = courtName;
        this.judgeName = judgeName;
        this.description = description;
        this.status = status != null ? status : "Active";
        this.createdAt = LocalDateTime.now();
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCaseNumber() {
        return caseNumber;
    }

    public void setCaseNumber(String caseNumber) {
        this.caseNumber = caseNumber;
    }

    public String getClientName() {
        return clientName;
    }

    public void setClientName(String clientName) {
        this.clientName = clientName;
    }

    public String getOpposingParty() {
        return opposingParty;
    }

    public void setOpposingParty(String opposingParty) {
        this.opposingParty = opposingParty;
    }

    public String getCaseType() {
        return caseType;
    }

    public void setCaseType(String caseType) {
        this.caseType = caseType;
    }

    public String getCourtName() {
        return courtName;
    }

    public void setCourtName(String courtName) {
        this.courtName = courtName;
    }

    public String getJudgeName() {
        return judgeName;
    }

    public void setJudgeName(String judgeName) {
        this.judgeName = judgeName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getAiBrief() {
        return aiBrief;
    }

    public void setAiBrief(String aiBrief) {
        this.aiBrief = aiBrief;
    }
}
