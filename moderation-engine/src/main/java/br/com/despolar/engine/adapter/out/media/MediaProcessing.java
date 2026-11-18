package br.com.despolar.engine.adapter.out.media;
import br.com.despolar.engine.application.port.out.MediaInspectorPort;
import br.com.despolar.engine.application.port.out.MediaInspectorPort.*;
import br.com.despolar.engine.application.port.in.AnalyzePublicationUseCase.MediaAsset;

import org.springframework.stereotype.Service;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/** Analyze safely bounded untrusted uploads in RAM-backed temporary storage. */
@Service
public class MediaProcessing implements MediaInspectorPort {
    private static final long MAX_IMAGE = 8L * 1024 * 1024;
    private static final long MAX_VIDEO = 48L * 1024 * 1024;
    private static final Semaphore ACTIVE = new Semaphore(2);

    @Override public Inspection inspect(MediaAsset image, MediaAsset video) throws Exception {
        if (!ACTIVE.tryAcquire()) throw new IllegalStateException("Engine ocupada. Tente novamente mais tarde.");
        Path work = null;
        try {
            work = Files.createTempDirectory(Path.of("/tmp"), "despolar-engine-");
            List<String> gaps = new ArrayList<>();
            StringBuilder text = new StringBuilder();
            String imageType = null, videoType = null;
            int frameCount = 0;
            double duration = 0;
            boolean audio = false, imageOk = true, videoOk = true;
            if (image != null && image.size()>0) {
                checkLength(image, MAX_IMAGE);
                imageType = sniff(image, true);
                Path path = copyLimited(image, work.resolve("image" + extension(imageType)), MAX_IMAGE);
                var result = ocr(path, work, "image");
                imageOk = result != null;
                if (imageOk && !result.isBlank()) text.append("\n").append(result);
                // OCR alone never evaluates visual scenes or visual manipulation.
                gaps.add("IMAGE_VISUAL_SEMANTICS_NOT_ANALYZED");
                if (!imageOk) gaps.add("IMAGE_OCR_UNAVAILABLE");
                if (imageOk && (result == null || result.isBlank())) gaps.add("IMAGE_NO_READABLE_TEXT");
            }
            if (video != null && video.size()>0) {
                checkLength(video, MAX_VIDEO);
                videoType = sniff(video, false);
                Path path = copyLimited(video, work.resolve("video" + extension(videoType)), MAX_VIDEO);
                String info = exec(work, 10, "ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "default=noprint_wrappers=1:nokey=1", path.toString());
                try { duration = Double.parseDouble(info.trim().lines().findFirst().orElse("NaN")); }
                catch (Exception e) { throw new IllegalArgumentException("Não foi possível validar a duração do vídeo."); }
                if (!Double.isFinite(duration) || duration <= 0 || duration > 60) throw new IllegalArgumentException("Vídeo deve ter duração entre 0 e 60 segundos.");
                String streams = exec(work, 10, "ffprobe", "-v", "error", "-select_streams", "a", "-show_entries", "stream=codec_type", "-of", "csv=p=0", path.toString());
                audio = streams.contains("audio");
                if (audio) gaps.add("VIDEO_AUDIO_NOT_TRANSCRIBED");
                Path frames = Files.createDirectory(work.resolve("frames"));
                exec(work, 18, "ffmpeg", "-hide_banner", "-loglevel", "error", "-nostdin", "-i", path.toString(),
                     "-vf", "select='isnan(prev_selected_t)+gte(t-prev_selected_t,15)',scale='min(960,iw)':-2",
                     "-fps_mode", "vfr", "-frames:v", "4", "-an", "-sn", "-y", frames.resolve("frame-%02d.png").toString());
                try (Stream<Path> paths = Files.list(frames)) {
                    List<Path> pics = paths.filter(Files::isRegularFile).sorted().limit(4).toList();
                    frameCount = pics.size();
                    for (int i=0;i<pics.size();i++) {
                        String extracted = ocr(pics.get(i),work,"frame"+i);
                        if (extracted==null) videoOk = false;
                        else if (!extracted.isBlank()) text.append("\n").append(extracted);
                    }
                }
                gaps.add("VIDEO_FRAMES_ONLY_SAMPLE");
                gaps.add("VIDEO_VISUAL_SEMANTICS_NOT_ANALYZED");
                if (frameCount == 0) gaps.add("VIDEO_NO_DECODABLE_FRAMES");
                if (!videoOk) gaps.add("VIDEO_OCR_UNAVAILABLE");
            }
            return new Inspection(text.toString(),List.copyOf(gaps),new MediaDetails(imageType,videoType,frameCount,duration,audio,imageOk,videoOk));
        } finally {
            if (work != null) deleteTree(work);
            ACTIVE.release();
        }
    }

    static String sniff(MediaAsset file, boolean image) throws IOException {
        byte[] start;
        try (InputStream in = file.data().open()) {start = in.readNBytes(16);}
        if (start.length >= 8 && (start[0]&255)==137 && start[1]==80 && start[2]==78 && start[3]==71 && start[4]==13 && start[5]==10) return requireType("image/png",image);
        if (start.length >= 3 && (start[0]&255)==255 && (start[1]&255)==216 && (start[2]&255)==255) return requireType("image/jpeg",image);
        if (start.length >= 12 && ascii(start,0,4).equals("RIFF") && ascii(start,8,4).equals("WEBP")) return requireType("image/webp",image);
        if (start.length >= 12 && ascii(start,4,4).equals("ftyp")) return requireType("video/mp4",image);
        if (start.length >= 4 && (start[0]&255)==0x1a && (start[1]&255)==0x45 && (start[2]&255)==0xdf && (start[3]&255)==0xa3) return requireType("video/webm",image);
        throw new IllegalArgumentException("Tipo de arquivo não suportado ou assinatura inválida.");
    }
    private static String ascii(byte[] b,int start,int n) {return new String(b,start,n,StandardCharsets.US_ASCII);}
    private static String requireType(String type, boolean image) {
        if (type.startsWith(image ? "image/" : "video/")) return type;
        throw new IllegalArgumentException("Arquivo enviado no campo incorreto (imagem/vídeo).");
    }
    static String extension(String type) {return switch(type) {
      case "image/png" -> ".png"; case "image/jpeg" -> ".jpg"; case "image/webp" -> ".webp";
      case "video/mp4" -> ".mp4"; case "video/webm" -> ".webm";
      default -> throw new IllegalArgumentException("Tipo não suportado.");
    };}
    private static void checkLength(MediaAsset file, long limit) {
        if (file.size() <= 0 || file.size() > limit) throw new IllegalArgumentException("Tamanho de mídia inválido: limite de "+(limit/(1024*1024))+" MB.");
    }
    private static Path copyLimited(MediaAsset file, Path dest, long max) throws IOException {
        try (InputStream in = file.data().open(); OutputStream out = Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)) {
            byte[] buf = new byte[65536]; long sum = 0; int n;
            while ((n = in.read(buf)) != -1) {
                sum += n;
                if (sum > max) throw new IllegalArgumentException("Arquivo excedeu o limite de tamanho.");
                out.write(buf,0,n);
            }
        }
        return dest;
    }
    private static String ocr(Path file, Path work, String name) {
        Path base = work.resolve(name + "-ocr");
        try {
            exec(work, 9, "tesseract", file.toString(), base.toString(), "-l", "por+eng", "--psm", "11");
            Path output = Path.of(base + ".txt");
            String raw = Files.readString(output,StandardCharsets.UTF_8);
            return raw.length()>16000 ? raw.substring(0,16000) : raw;
        } catch (Exception ex) {return null;}
    }
    private static String exec(Path work, int timeoutSeconds, String... command) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command).directory(work.toFile()).redirectErrorStream(true);
        Path log = Files.createTempFile(work,"proc-",".log");
        builder.redirectOutput(log.toFile());
        Process process = builder.start();
        boolean finished;
        try {finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);}
        catch (InterruptedException interrupted) {process.destroyForcibly();Thread.currentThread().interrupt();throw interrupted;}
        if (!finished) {process.destroyForcibly(); throw new IllegalArgumentException("Tempo de análise excedido.");}
        if (process.exitValue()!=0) throw new IllegalArgumentException("Não foi possível decodificar a mídia com segurança.");
        long size = Files.size(log);
        if(size > 100_000) throw new IllegalArgumentException("Saída do decodificador excedeu o limite.");
        return Files.readString(log,StandardCharsets.UTF_8);
    }
    private static void deleteTree(Path root) {
        try (Stream<Path> paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> {try {Files.deleteIfExists(p);} catch(IOException ignored) {}});
        } catch (IOException ignored) {}
    }
}
