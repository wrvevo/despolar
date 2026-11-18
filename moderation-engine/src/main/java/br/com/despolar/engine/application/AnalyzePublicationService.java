package br.com.despolar.engine.application;
import br.com.despolar.engine.application.port.in.AnalyzePublicationUseCase;
import br.com.despolar.engine.application.port.out.MediaInspectorPort;
import br.com.despolar.engine.application.port.out.AnalysisEventPort;
import br.com.despolar.engine.application.port.out.AiContentPort;
import br.com.despolar.engine.domain.AnalysisCompleted;
import br.com.despolar.engine.domain.RuleEngine;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class AnalyzePublicationService implements AnalyzePublicationUseCase {
  private final MediaInspectorPort media;
  private final AnalysisEventPort events;
  private final AiContentPort ai;
  private final MeterRegistry metrics;
  private final Clock clock;
  public AnalyzePublicationService(MediaInspectorPort media, AnalysisEventPort events, AiContentPort ai, MeterRegistry metrics) {
    this(media,events,ai,metrics,Clock.systemUTC());
  }
  AnalyzePublicationService(MediaInspectorPort media, AnalysisEventPort events,AiContentPort ai,MeterRegistry metrics,Clock clock) {
    this.media=media;this.events=events;this.ai=ai;this.metrics=metrics;this.clock=clock;
  }
  @Override public Result analyze(Command command) throws Exception {
    String description=command.description();
    if(description!=null && description.length()>8000) throw new IllegalArgumentException("Descrição excede 8.000 caracteres.");
    if((description==null||description.isBlank())&&empty(command.image())&&empty(command.video()))
      throw new IllegalArgumentException("Informe uma descrição, imagem ou vídeo.");
    Timer.Sample timer=Timer.start(metrics);
    String outcome="error";
    try {
      var inspection=media.inspect(command.image(),command.video());
      var verdict=RuleEngine.assess(description,inspection.extractedText(),inspection.unassessed());
      // Multimodal image semantic analysis in addition to OCR. Video remains OCR-only.
      byte[] bytes=null;String mime=inspection.media().imageType();
      if(command.image()!=null && command.image().size()>0 && command.image().size()<=8*1024*1024) {
        try(var input=command.image().data().open()){bytes=input.readNBytes(8*1024*1024+1);}
      }
      var aiResult=ai.evaluate(description,inspection.extractedText(),bytes,mime);
      int finalScore=aiResult.analyzed()?aiResult.polarizationScore():verdict.polarizationScore();
      int finalPolicyRisk=aiResult.analyzed() && verdict.policyRiskScore()==40 && finalScore<60 ? 0 : verdict.policyRiskScore();
      var unresolved=new java.util.ArrayList<>(verdict.unassessed());
      if(aiResult.analyzed() && !empty(command.image())) {
        unresolved.remove("IMAGE_VISUAL_SEMANTICS_NOT_ANALYZED");
        unresolved.remove("IMAGE_NO_READABLE_TEXT");
      }
      boolean requiresReview=finalPolicyRisk>=40 || !unresolved.isEmpty()
        || ((description==null || description.isBlank()) && inspection.extractedText().isBlank() && !aiResult.analyzed())
        || (aiResult.enabled() && !aiResult.analyzed()) || finalScore>=60;
      String finalDecision=requiresReview?"REVIEW":"ALLOW";
      var notes=new java.util.ArrayList<String>();
      if(aiResult.analyzed()) notes.add("A avaliação contextual da IA teve prioridade sobre a pontuação das palavras-chave.");
      else notes.addAll(verdict.reasons());
      if(aiResult.analyzed())notes.add("IA: "+aiResult.explanation());
      if(aiResult.enabled()&&!aiResult.analyzed())notes.add("IA indisponível: análise requer revisão.");
      var finalSignals=new java.util.ArrayList<RuleEngine.Signal>();
      if(aiResult.analyzed()) {
        int index=0;
        for(String indicator:aiResult.indicators()) {
          finalSignals.add(new RuleEngine.Signal("AI_CONTEXT_"+(++index),
            indicator.substring(0,Math.min(160,indicator.length())),"NOTICE",0));
        }
      } else finalSignals.addAll(verdict.signals());
      String id=UUID.randomUUID().toString();
      String evaluatedAt=Instant.now(clock).toString();
      var response=new Result(id,evaluatedAt,finalDecision,finalScore,
        finalPolicyRisk,finalSignals,unresolved,notes,
        inspection.media(),verdict.policyVersion(),false,requiresReview,aiResult);
      // The event does not contain images, videos, input text, OCR or user/profile IDs.
      events.publish(new AnalysisCompleted("1",id,evaluatedAt,finalDecision,
        finalScore,finalPolicyRisk,verdict.policyVersion(),
        unresolved.size(),!empty(command.image()),!empty(command.video()),response.humanReviewRequired()));
      outcome=finalDecision;
      return response;
    } finally {
      timer.stop(metrics.timer("despolar.analysis.duration", "outcome",outcome));
      metrics.counter("despolar.analysis.total","outcome",outcome).increment();
    }
  }
  private static boolean empty(MediaAsset asset) {return asset==null||asset.size()<=0;}
}
