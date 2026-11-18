package br.com.despolar.application.legacy;
import br.com.despolar.adapter.out.persistence.Store;
import br.com.despolar.application.legacy.*;
import br.com.despolar.domain.PolarizationRules;


import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** OCR offline para captura de tela de Story enviada pelo próprio usuário.
 * Não captura Stories de terceiros nem grava a imagem em banco/disco após a análise. */
@Service
public class StoryOcrService {
  public Map<String,Object> extract(MultipartFile file) throws IOException {
    if(file==null||file.isEmpty()||file.getSize()>8_000_000)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Envie PNG/JPEG de até 8 MB");
    byte[] bytes=file.getBytes();
    boolean png=bytes.length>=8&&(bytes[0]&255)==137&&(bytes[1]&255)==80&&(bytes[2]&255)==78&&(bytes[3]&255)==71;
    boolean jpeg=bytes.length>=3&&(bytes[0]&255)==255&&(bytes[1]&255)==216&&(bytes[2]&255)==255;
    if(!png&&!jpeg)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Apenas imagens PNG ou JPEG são aceitas");
    Path temp=Files.createTempFile("despolar-story-",png?".png":".jpg");
    try {
      Files.write(temp,bytes);
      var proc=new ProcessBuilder("tesseract",temp.toAbsolutePath().toString(),"stdout","-l","por+eng","--psm","11")
        .redirectErrorStream(true).start();
      boolean finished=proc.waitFor(15,TimeUnit.SECONDS);
      if(!finished){proc.destroyForcibly();throw new ResponseStatusException(HttpStatus.REQUEST_TIMEOUT,"OCR excedeu 15 segundos");}
      String text=new String(proc.getInputStream().readNBytes(12000),StandardCharsets.UTF_8).strip();
      if(proc.exitValue()!=0)throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"OCR local indisponível: confira o Tesseract");
      if(text.length()>2000)text=text.substring(0,2000);
      return Map.of("text",text,"recognized",!text.isBlank(),"note","Revise e corrija o texto reconhecido antes da análise. OCR não interpreta imagens, ironia, áudio ou contexto.");
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"OCR interrompido");
    } finally {Files.deleteIfExists(temp);}
  }
}
