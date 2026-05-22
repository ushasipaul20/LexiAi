package com.lawyer.translator.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawyer.translator.model.*;
import com.lawyer.translator.repository.*;
import com.lawyer.translator.service.DocumentParserService;
import com.lawyer.translator.service.GeminiService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class CaseController {

    private final CaseRepository caseRepository;
    private final HearingRepository hearingRepository;
    private final TaskRepository taskRepository;
    private final EvidenceRepository evidenceRepository;
    private final DocumentParserService parserService;
    private final GeminiService geminiService;
    private final ObjectMapper objectMapper;

    public CaseController(CaseRepository caseRepository,
                          HearingRepository hearingRepository,
                          TaskRepository taskRepository,
                          EvidenceRepository evidenceRepository,
                          DocumentParserService parserService,
                          GeminiService geminiService,
                          ObjectMapper objectMapper) {
        this.caseRepository = caseRepository;
        this.hearingRepository = hearingRepository;
        this.taskRepository = taskRepository;
        this.evidenceRepository = evidenceRepository;
        this.parserService = parserService;
        this.geminiService = geminiService;
        this.objectMapper = objectMapper;
    }

    // --- CASE ENDPOINTS ---

    @GetMapping("/cases")
    public List<Case> getCases(@RequestParam(value = "search", required = false) String search) {
        if (search != null && !search.trim().isEmpty()) {
            return caseRepository.findByClientNameContainingIgnoreCaseOrCaseNumberContainingIgnoreCaseOrCourtNameContainingIgnoreCase(
                    search, search, search);
        }
        return caseRepository.findAll();
    }

    @GetMapping("/cases/{id}")
    public ResponseEntity<Case> getCaseById(@PathVariable Long id) {
        return caseRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/cases")
    public ResponseEntity<?> createCase(@RequestBody Case caseObj) {
        try {
            if (caseObj.getCaseNumber() == null || caseObj.getCaseNumber().trim().isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Case number is required."));
            }
            if (caseRepository.findByCaseNumber(caseObj.getCaseNumber()).isPresent()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Case number already exists."));
            }
            Case savedCase = caseRepository.save(caseObj);
            return ResponseEntity.status(HttpStatus.CREATED).body(savedCase);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to create case: " + e.getMessage()));
        }
    }

    @PutMapping("/cases/{id}")
    public ResponseEntity<?> updateCase(@PathVariable Long id, @RequestBody Case caseDetails) {
        return caseRepository.findById(id).map(existingCase -> {
            existingCase.setClientName(caseDetails.getClientName());
            existingCase.setOpposingParty(caseDetails.getOpposingParty());
            existingCase.setCaseType(caseDetails.getCaseType());
            existingCase.setCourtName(caseDetails.getCourtName());
            existingCase.setJudgeName(caseDetails.getJudgeName());
            existingCase.setDescription(caseDetails.getDescription());
            existingCase.setStatus(caseDetails.getStatus());
            existingCase.setNotes(caseDetails.getNotes());
            Case updatedCase = caseRepository.save(existingCase);
            return ResponseEntity.ok(updatedCase);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/cases/{id}")
    public ResponseEntity<?> deleteCase(@PathVariable Long id) {
        return caseRepository.findById(id).map(c -> {
            caseRepository.delete(c);
            // Cascading deletes manually since we are using basic relationships
            List<Hearing> hearings = hearingRepository.findByCaseIdOrderByHearingDateAsc(id);
            hearingRepository.deleteAll(hearings);
            List<Task> tasks = taskRepository.findByCaseId(id);
            taskRepository.deleteAll(tasks);
            List<Evidence> evidence = evidenceRepository.findByCaseId(id);
            evidenceRepository.deleteAll(evidence);
            return ResponseEntity.ok(Map.of("message", "Case deleted successfully."));
        }).orElse(ResponseEntity.notFound().build());
    }

    // --- HEARING ENDPOINTS ---

    @GetMapping("/cases/{caseId}/hearings")
    public List<Hearing> getHearingsForCase(@PathVariable Long caseId) {
        return hearingRepository.findByCaseIdOrderByHearingDateAsc(caseId);
    }

    @PostMapping("/cases/{caseId}/hearings")
    public ResponseEntity<?> addHearing(@PathVariable Long caseId, @RequestBody Hearing hearing) {
        if (!caseRepository.existsById(caseId)) {
            return ResponseEntity.notFound().build();
        }
        hearing.setCaseId(caseId);
        Hearing savedHearing = hearingRepository.save(hearing);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedHearing);
    }

    @PutMapping("/hearings/{id}")
    public ResponseEntity<?> updateHearing(@PathVariable Long id, @RequestBody Hearing hearingDetails) {
        return hearingRepository.findById(id).map(existing -> {
            existing.setHearingDate(hearingDetails.getHearingDate());
            existing.setHearingType(hearingDetails.getHearingType());
            existing.setCourtroom(hearingDetails.getCourtroom());
            existing.setStatus(hearingDetails.getStatus());
            existing.setNotes(hearingDetails.getNotes());
            return ResponseEntity.ok(hearingRepository.save(existing));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/hearings/{id}")
    public ResponseEntity<?> deleteHearing(@PathVariable Long id) {
        return hearingRepository.findById(id).map(h -> {
            hearingRepository.delete(h);
            return ResponseEntity.ok(Map.of("message", "Hearing deleted."));
        }).orElse(ResponseEntity.notFound().build());
    }

    // --- TASK ENDPOINTS ---

    @GetMapping("/cases/{caseId}/tasks")
    public List<Task> getTasksForCase(@PathVariable Long caseId) {
        return taskRepository.findByCaseIdOrderByDueDateAsc(caseId);
    }

    @PostMapping("/cases/{caseId}/tasks")
    public ResponseEntity<?> addTask(@PathVariable Long caseId, @RequestBody Task task) {
        if (!caseRepository.existsById(caseId)) {
            return ResponseEntity.notFound().build();
        }
        task.setCaseId(caseId);
        Task savedTask = taskRepository.save(task);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedTask);
    }

    @PutMapping("/tasks/{id}")
    public ResponseEntity<?> updateTask(@PathVariable Long id, @RequestBody Task taskDetails) {
        return taskRepository.findById(id).map(existing -> {
            existing.setDescription(taskDetails.getDescription());
            existing.setDueDate(taskDetails.getDueDate());
            existing.setAssignedTo(taskDetails.getAssignedTo());
            existing.setPriority(taskDetails.getPriority());
            existing.setStatus(taskDetails.getStatus());
            return ResponseEntity.ok(taskRepository.save(existing));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<?> deleteTask(@PathVariable Long id) {
        return taskRepository.findById(id).map(t -> {
            taskRepository.delete(t);
            return ResponseEntity.ok(Map.of("message", "Task deleted."));
        }).orElse(ResponseEntity.notFound().build());
    }

    // --- EVIDENCE ENDPOINTS & AI ANALYSIS ---

    @GetMapping("/cases/{caseId}/evidence")
    public List<Evidence> getEvidenceForCase(@PathVariable Long caseId) {
        return evidenceRepository.findByCaseIdOrderByUploadedAtDesc(caseId);
    }

    @PostMapping("/cases/{caseId}/evidence")
    public ResponseEntity<?> uploadEvidence(
            @PathVariable Long caseId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "language", required = false, defaultValue = "English") String language,
            @RequestHeader(value = "X-Gemini-API-Key", required = false) String customApiKey) {
        
        Optional<Case> caseOpt = caseRepository.findById(caseId);
        if (caseOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Case not found."));
        }

        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "The uploaded file is empty."));
            }

            String filename = file.getOriginalFilename();
            String contentType = file.getContentType();
            byte[] fileBytes = file.getBytes();

            // Extract text locally if it is docx or non-scanned pdf
            String extractedText = "";
            boolean isImage = parserService.isImageFile(filename);
            if (!isImage) {
                try {
                    extractedText = parserService.extractText(filename, fileBytes);
                } catch (Exception e) {
                    extractedText = "";
                }
            }

            // Run Gemini Analysis
            AnalysisResult result = geminiService.analyzeDocument(
                    extractedText,
                    fileBytes,
                    filename,
                    contentType,
                    customApiKey,
                    language
            );

            // Serialize analysis result to JSON string
            String analysisJson = objectMapper.writeValueAsString(result);

            // Create Evidence Record
            Evidence evidence = new Evidence(
                    caseId,
                    filename,
                    contentType != null ? contentType : "application/octet-stream",
                    result.summary(),
                    analysisJson,
                    fileBytes
            );

            Evidence savedEvidence = evidenceRepository.save(evidence);

            // Suggest auto-filling case details if currently empty or generic
            Case c = caseOpt.get();
            boolean caseUpdated = false;
            
            // Auto fill case number if metadata found and current case number is generic
            if (result.metadata() != null) {
                var meta = result.metadata();
                if (meta.caseNumber() != null && !meta.caseNumber().equalsIgnoreCase("Not Specified") && c.getCaseNumber().startsWith("TEMP_")) {
                    c.setCaseNumber(meta.caseNumber());
                    caseUpdated = true;
                }
                if (meta.judgeName() != null && !meta.judgeName().equalsIgnoreCase("Not Specified") && (c.getJudgeName() == null || c.getJudgeName().isEmpty())) {
                    c.setJudgeName(meta.judgeName());
                    caseUpdated = true;
                }
                if (meta.courtName() != null && !meta.courtName().equalsIgnoreCase("Not Specified") && (c.getCourtName() == null || c.getCourtName().isEmpty())) {
                    c.setCourtName(meta.courtName());
                    caseUpdated = true;
                }
                if (meta.petitioner() != null && !meta.petitioner().equalsIgnoreCase("Not Specified") && (c.getClientName() == null || c.getClientName().equalsIgnoreCase("Client"))) {
                    c.setClientName(meta.petitioner());
                    caseUpdated = true;
                }
                if (meta.respondent() != null && !meta.respondent().equalsIgnoreCase("Not Specified") && (c.getOpposingParty() == null || c.getOpposingParty().isEmpty())) {
                    c.setOpposingParty(meta.respondent());
                    caseUpdated = true;
                }
            }

            if (caseUpdated) {
                caseRepository.save(c);
            }

            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "evidence", savedEvidence,
                    "analysis", result,
                    "caseUpdated", caseUpdated
            ));

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Evidence upload/AI analysis failed: " + e.getMessage()));
        }
    }

    @GetMapping("/evidence/{id}")
    public ResponseEntity<?> getEvidence(@PathVariable Long id) {
        return evidenceRepository.findById(id).map(e -> {
            try {
                AnalysisResult result = objectMapper.readValue(e.getAnalysisJson(), AnalysisResult.class);
                return ResponseEntity.ok(Map.of(
                        "id", e.getId(),
                        "caseId", e.getCaseId(),
                        "filename", e.getFilename(),
                        "fileType", e.getFileType(),
                        "uploadedAt", e.getUploadedAt(),
                        "summary", e.getSummary(),
                        "analysis", result
                ));
            } catch (Exception ex) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(Map.of("error", "Failed to deserialize analysis results."));
            }
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/evidence/{id}/download")
    public ResponseEntity<byte[]> downloadEvidenceFile(@PathVariable Long id) {
        return evidenceRepository.findById(id).map(e -> {
            if (e.getFileBytes() == null || e.getFileBytes().length == 0) {
                return ResponseEntity.status(HttpStatus.NO_CONTENT).<byte[]>build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + e.getFilename() + "\"")
                    .contentType(MediaType.parseMediaType(e.getFileType() != null ? e.getFileType() : "application/octet-stream"))
                    .body(e.getFileBytes());
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/evidence/{id}")
    public ResponseEntity<?> deleteEvidence(@PathVariable Long id) {
        return evidenceRepository.findById(id).map(e -> {
            evidenceRepository.delete(e);
            return ResponseEntity.ok(Map.of("message", "Evidence deleted."));
        }).orElse(ResponseEntity.notFound().build());
    }

    // --- CASE BRIEFING & TASK SUGGESTIONS ---

    @PostMapping("/cases/{id}/brief")
    public ResponseEntity<?> generateCaseBrief(
            @PathVariable Long id,
            @RequestHeader(value = "X-Gemini-API-Key", required = false) String customApiKey) {
        
        Optional<Case> caseOpt = caseRepository.findById(id);
        if (caseOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        try {
            Case c = caseOpt.get();
            List<Hearing> hearings = hearingRepository.findByCaseIdOrderByHearingDateAsc(id);
            List<Task> tasks = taskRepository.findByCaseId(id);
            List<Evidence> evidence = evidenceRepository.findByCaseId(id);

            // Construct compact representation of case details
            Map<String, Object> detailsMap = new HashMap<>();
            detailsMap.put("caseNumber", c.getCaseNumber());
            detailsMap.put("clientName", c.getClientName());
            detailsMap.put("opposingParty", c.getOpposingParty());
            detailsMap.put("caseType", c.getCaseType());
            detailsMap.put("courtName", c.getCourtName());
            detailsMap.put("judgeName", c.getJudgeName());
            detailsMap.put("description", c.getDescription());
            detailsMap.put("status", c.getStatus());
            detailsMap.put("notes", c.getNotes());

            detailsMap.put("hearings", hearings.stream().map(h -> Map.of(
                    "date", h.getHearingDate().toString(),
                    "type", h.getHearingType() != null ? h.getHearingType() : "N/A",
                    "courtroom", h.getCourtroom() != null ? h.getCourtroom() : "N/A",
                    "status", h.getStatus(),
                    "notes", h.getNotes() != null ? h.getNotes() : ""
            )).collect(Collectors.toList()));

            detailsMap.put("tasks", tasks.stream().map(t -> Map.of(
                    "description", t.getDescription(),
                    "dueDate", t.getDueDate() != null ? t.getDueDate().toString() : "N/A",
                    "priority", t.getPriority(),
                    "status", t.getStatus()
            )).collect(Collectors.toList()));

            detailsMap.put("evidence", evidence.stream().map(e -> Map.of(
                    "filename", e.getFilename(),
                    "summary", e.getSummary() != null ? e.getSummary() : ""
            )).collect(Collectors.toList()));

            String caseDetailsJson = objectMapper.writeValueAsString(detailsMap);

            // Call Gemini
            String brief = geminiService.generateCaseBrief(caseDetailsJson, customApiKey);

            // Save Brief back to the Case
            c.setAiBrief(brief);
            caseRepository.save(c);

            return ResponseEntity.ok(Map.of("brief", brief));

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to generate Case Brief: " + e.getMessage()));
        }
    }

    @PostMapping("/cases/{id}/suggest-tasks")
    public ResponseEntity<?> suggestTasks(
            @PathVariable Long id,
            @RequestHeader(value = "X-Gemini-API-Key", required = false) String customApiKey) {
        
        Optional<Case> caseOpt = caseRepository.findById(id);
        if (caseOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        try {
            Case c = caseOpt.get();
            
            // Call Gemini to suggest tasks
            List<Map<String, Object>> suggested = geminiService.suggestTasks(
                    c.getDescription() != null ? c.getDescription() : "General case preparation.",
                    c.getCaseType() != null ? c.getCaseType() : "General Legal",
                    customApiKey
            );

            // Save suggested tasks to the DB for this case
            List<Task> createdTasks = new ArrayList<>();
            for (Map<String, Object> tMap : suggested) {
                String description = (String) tMap.get("description");
                String priority = (String) tMap.get("priority");
                int days = ((Number) tMap.get("daysFromNow")).intValue();

                Task task = new Task(
                        id,
                        description,
                        LocalDate.now().plusDays(days),
                        "Lead Counsel",
                        priority,
                        "Pending"
                );
                createdTasks.add(taskRepository.save(task));
            }

            return ResponseEntity.ok(createdTasks);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to suggest tasks: " + e.getMessage()));
        }
    }

    // --- STATISTICS & OVERVIEW ENDPOINTS ---

    @GetMapping("/stats")
    public ResponseEntity<?> getDashboardStats() {
        try {
            List<Case> cases = caseRepository.findAll();
            List<Hearing> hearings = hearingRepository.findAll();
            List<Task> tasks = taskRepository.findAll();

            long activeCases = cases.stream().filter(c -> c.getStatus().equalsIgnoreCase("Active")).count();
            long pendingTasks = tasks.stream().filter(t -> !t.getStatus().equalsIgnoreCase("Completed")).count();
            
            // Upcoming hearings (next 7 days)
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime sevenDaysLater = now.plusDays(7);
            List<Hearing> upcomingHearings = hearings.stream()
                    .filter(h -> h.getHearingDate().isAfter(now) && h.getHearingDate().isBefore(sevenDaysLater))
                    .sorted(Comparator.comparing(Hearing::getHearingDate))
                    .collect(Collectors.toList());

            // Build map of caseId to Case details for lookup
            Map<Long, Map<String, String>> caseLookup = cases.stream()
                    .collect(Collectors.toMap(Case::getId, c -> Map.of(
                            "caseNumber", c.getCaseNumber(),
                            "clientName", c.getClientName(),
                            "caseType", c.getCaseType() != null ? c.getCaseType() : "General"
                    )));

            // Map upcoming hearings to details including Case details
            List<Map<String, Object>> scheduledHearings = new ArrayList<>();
            for (Hearing h : upcomingHearings) {
                Map<String, Object> hMap = new HashMap<>();
                hMap.put("id", h.getId());
                hMap.put("date", h.getHearingDate().toString());
                hMap.put("type", h.getHearingType());
                hMap.put("courtroom", h.getCourtroom());
                hMap.put("status", h.getStatus());
                hMap.put("notes", h.getNotes());
                hMap.put("caseId", h.getCaseId());
                
                Map<String, String> caseDetails = caseLookup.get(h.getCaseId());
                if (caseDetails != null) {
                    hMap.put("caseNumber", caseDetails.get("caseNumber"));
                    hMap.put("clientName", caseDetails.get("clientName"));
                    hMap.put("caseType", caseDetails.get("caseType"));
                } else {
                    hMap.put("caseNumber", "Unknown");
                    hMap.put("clientName", "Unknown");
                    hMap.put("caseType", "General");
                }
                scheduledHearings.add(hMap);
            }

            // Reminders list: tasks that are due soon (next 3 days) or overdue
            LocalDate today = LocalDate.now();
            LocalDate threeDaysLater = today.plusDays(3);
            List<Map<String, Object>> taskReminders = tasks.stream()
                    .filter(t -> !t.getStatus().equalsIgnoreCase("Completed") &&
                                 (t.getDueDate().isBefore(today) || t.getDueDate().isBefore(threeDaysLater)))
                    .map(t -> {
                        Map<String, Object> rMap = new HashMap<>();
                        rMap.put("id", t.getId());
                        rMap.put("type", "Task Deadline");
                        rMap.put("description", t.getDescription());
                        rMap.put("dueDate", t.getDueDate().toString());
                        rMap.put("priority", t.getPriority());
                        rMap.put("isOverdue", t.getDueDate().isBefore(today));
                        rMap.put("caseId", t.getCaseId());

                        Map<String, String> caseDetails = caseLookup.get(t.getCaseId());
                        if (caseDetails != null) {
                            rMap.put("caseNumber", caseDetails.get("caseNumber"));
                            rMap.put("clientName", caseDetails.get("clientName"));
                        }
                        return rMap;
                    })
                    .sorted((r1, r2) -> ((String) r1.get("dueDate")).compareTo((String) r2.get("dueDate")))
                    .collect(Collectors.toList());

            // Build response package
            Map<String, Object> stats = new HashMap<>();
            stats.put("totalCases", (long) cases.size());
            stats.put("activeCases", activeCases);
            stats.put("upcomingHearingsCount", (long) scheduledHearings.size());
            stats.put("pendingTasksCount", pendingTasks);
            stats.put("upcomingHearings", scheduledHearings);
            stats.put("reminders", taskReminders);

            return ResponseEntity.ok(stats);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to retrieve statistics: " + e.getMessage()));
        }
    }
}
