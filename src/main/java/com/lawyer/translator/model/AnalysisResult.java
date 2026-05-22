package com.lawyer.translator.model;

import java.util.List;

public record AnalysisResult(
    String summary,
    List<String> keyFacts,
    JudgmentOutcome outcome,
    List<JargonTerm> jargonBuster,
    ExtractedMetadata metadata,
    LegalRisks riskAnalysis,
    String originalText
) {
    public record JargonTerm(String term, String definition) {}

    public record JudgmentOutcome(
        String bailStatus,
        String appealStatus,
        String penalty,
        String finalVerdict
    ) {}

    public record LegalRisks(
        List<String> weakArguments,
        List<String> missingEvidence,
        List<String> riskySections
    ) {}

    public record ExtractedMetadata(
        String caseNumber,
        String judgeName,
        String courtName,
        String petitioner,
        String respondent,
        List<String> importantDates,
        List<String> sectionsArticles
    ) {}
}

