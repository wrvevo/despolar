package br.com.despolar.engine.application.port.in;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import br.com.despolar.engine.domain.RuleEngine;
import br.com.despolar.engine.application.port.out.AiContentPort;
import br.com.despolar.engine.application.port.out.MediaInspectorPort.MediaDetails;

public interface AnalyzePublicationUseCase {
    @FunctionalInterface interface StreamSupplier { InputStream open() throws IOException; }
    record MediaAsset(long size, StreamSupplier data) {}
    record Command(String description, MediaAsset image, MediaAsset video) {}
    record Result(String analysisId, String evaluatedAt, String decision,
      int polarizationScore, int policyRiskScore, List<RuleEngine.Signal> signals,
      List<String> unassessed, List<String> reasons, MediaDetails media,
      String policyVersion, boolean contentStored, boolean humanReviewRequired,
      AiContentPort.Assessment ai) {}
    Result analyze(Command request) throws Exception;
}
