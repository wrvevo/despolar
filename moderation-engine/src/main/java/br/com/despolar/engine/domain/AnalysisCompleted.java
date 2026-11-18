package br.com.despolar.engine.domain;
/** Sanitized, versioned event. NEVER add descriptions, media, OCR text or usernames. */
public record AnalysisCompleted(String schemaVersion, String analysisId, String evaluatedAt,
  String decision, int polarizationScore, int policyRiskScore, String policyVersion,
  int unassessedCount, boolean imagePresent,boolean videoPresent,boolean humanReviewRequired) {}
