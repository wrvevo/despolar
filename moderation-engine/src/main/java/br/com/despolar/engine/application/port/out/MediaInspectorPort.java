package br.com.despolar.engine.application.port.out;
import java.util.List;
import br.com.despolar.engine.application.port.in.AnalyzePublicationUseCase.MediaAsset;
public interface MediaInspectorPort {
    record MediaDetails(String imageType,String videoType,int framesInspected,double videoDurationSeconds,
        boolean videoHasAudio,boolean imageOcrSucceeded,boolean videoFramesOcrSucceeded) {}
    record Inspection(String extractedText,List<String> unassessed,MediaDetails media) {}
    Inspection inspect(MediaAsset image,MediaAsset video) throws Exception;
}
