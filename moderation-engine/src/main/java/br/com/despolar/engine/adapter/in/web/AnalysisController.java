package br.com.despolar.engine.adapter.in.web;

import br.com.despolar.engine.application.port.in.AnalyzePublicationUseCase;
import br.com.despolar.engine.application.port.in.AnalyzePublicationUseCase.MediaAsset;
import br.com.despolar.engine.domain.RuleEngine;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@RestController
@RequestMapping("/v1")
public class AnalysisController {
  private final AnalyzePublicationUseCase useCase;
  public AnalysisController(AnalyzePublicationUseCase useCase) { this.useCase=useCase; }
  @GetMapping("/health") public Map<String,Object> health(){
    return Map.of("service","despolar-moderation-engine","status","UP","policyVersion",RuleEngine.POLICY_VERSION,"storage","EPHEMERAL_ONLY");
  }
  @GetMapping("/policy") public Map<String,Object> policy(){
    return Map.of("version",RuleEngine.POLICY_VERSION,"decisions",List.of("ALLOW","REVIEW"),
      "coverage",List.of("description text","image OCR","sampled video frame OCR"),
      "notCovered",List.of("video audio transcription","video scene semantics","external fact checking","political affiliation classification"),
      "retention","Raw uploads and extracted text are never sent to Kafka or stored in the application database.",
      "notice","ALLOW is provisional. Enforce independent publishing, moderation and appeal rules.");
  }
  @PostMapping(value="/analyze",consumes=MediaType.MULTIPART_FORM_DATA_VALUE,produces=MediaType.APPLICATION_JSON_VALUE)
  public AnalyzePublicationUseCase.Result analyze(@RequestParam(value="description",required=false) String description,
    @RequestPart(value="image",required=false) MultipartFile image,
    @RequestPart(value="video",required=false) MultipartFile video) throws Exception {
      return useCase.analyze(new AnalyzePublicationUseCase.Command(description,convert(image),convert(video)));
  }
  private static MediaAsset convert(MultipartFile f) {
    return f==null?null:new MediaAsset(f.getSize(),f::getInputStream);
  }
}
