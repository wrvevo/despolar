package br.com.despolar.domain;
import br.com.despolar.adapter.out.persistence.Store;
import br.com.despolar.application.legacy.*;
import br.com.despolar.domain.PolarizationRules;


import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Modelo heurístico v0.1, auditável, para linguagem de confronto em TEXTOS.
 * NÃO classifica posicionamento, identidade, partido ou ideologia de pessoas.
 * Padrões/weights são escolhas do produto, não dados científicos validados. */
public final class PolarizationRules {
  private PolarizationRules() {}
  private record Rule(String label,int weight,Pattern pattern) {}
  private static Rule rule(String label,int weight,String regex){return new Rule(label,weight,Pattern.compile(regex,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE));}
  private static final List<Rule> RULES=List.of(
    rule("Desumanização e hostilidade",30,"\\b(vermes?|sub[- ]?humanos?|lixo humano|nao merece viver|extermin(ar|em)|eliminar todos|praga humana)\\b"),
    rule("Generalizações absolutas",25,"\\b(todos eles|essa gente toda|nenhum deles|todo mundo que|quem discorda e|sao todos|sempre mentem|nunca prestam)\\b"),
    rule("Ataques e humilhação",20,"\\b(imbecis?|idiotas?|burros?|canalhas?|escorias?|inuteis?|corruptos? de merda)\\b"),
    rule("Sensacionalismo e confronto",15,"\\b(traidores? da patria|inimigos? do povo|guerra contra|destruindo nosso pais|escandalo total|acab(ar|ou) com todos)\\b"),
    rule("Silenciamento e exclusão",10,"\\b(calar a boca de|expulsar todos|banir todos|nao devem ter voz|proibir de falar|nao merecem falar)\\b")
  );
  private static final Pattern POLITICAL_TOPIC=Pattern.compile(
    "\\b(eleic(ao|oes)|vot(ar|o|os)|presidente|governo|congresso|senado|deputad[oa]s?|prefeit[oa]|"+
    "partid(os?|aria)|esquerda|direita|stf|minist(e|é)rio|democracia|ditadura|impeachment|"+
    "constitui(c|ç)ao|politic(as?|os?) public(as?|os?)|reforma tributaria|orcamento publico|"+
    "campanha eleitoral|urnas?|candidat(os?|as?)|politic(os?|as?)|parlament(ar|ares))\\b",
    Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
  public record Assessment(int score,int sampleCount,int politicalPosts,String confidence,List<String> signals,List<Integer> perPostScores,String method) {}
  public static Assessment assess(List<String> texts){
    if(texts==null||texts.isEmpty()||texts.size()>20)throw new IllegalArgumentException("Informe de 1 a 20 textos");
    var encountered=new LinkedHashSet<String>();var values=new ArrayList<Integer>();int politicalPosts=0;
    for(String raw:texts){
      if(raw==null||raw.isBlank()||raw.length()>2000)throw new IllegalArgumentException("Texto vazio ou acima de 2000 caracteres");
      String normalized=Normalizer.normalize(raw,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
      boolean relevant=POLITICAL_TOPIC.matcher(normalized).find();
      if(relevant)politicalPosts++;
      int score=0;
      for(Rule r:RULES){if(relevant&&r.pattern().matcher(normalized).find()){score+=r.weight();encountered.add(r.label());}}
      values.add(Math.min(100,score));
    }
    int average=(int)Math.round(values.stream().mapToInt(Integer::intValue).average().orElse(0));
    String confidence=texts.size()<3?"INSUFFICIENT":texts.size()<7?"LOW":texts.size()<10?"MEDIUM":"MODERATE";
    return new Assessment(average,texts.size(),politicalPosts,confidence,List.copyOf(encountered),values,
      "Heurística de conteúdo político e retórica confrontativa; termos isolados, ironia e citações podem produzir erros; NÃO identifica ideologia, nem julga o autor.");
  }
}
