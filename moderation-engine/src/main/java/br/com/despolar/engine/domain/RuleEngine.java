package br.com.despolar.engine.domain;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Heurísticas auditáveis e conservadoras: avaliam o CONTEÚDO, nunca crenças
 * políticas, religião ou identidade do autor. Não fazem fact-checking.
 * Não são um modelo de IA nem uma certificação de segurança.
 */
public final class RuleEngine {
    private RuleEngine() {}
    public static final String POLICY_VERSION = "despolar-heuristics-0.5.0";

    public record Signal(String code, String label, String severity, int scoreImpact) {}
    public record Assessment(String decision, int polarizationScore, int policyRiskScore,
        List<Signal> signals, List<String> unassessed, List<String> reasons,
        String policyVersion, boolean contentStored) {}
    private record Rule(String code, String label, int score, String regex) {
        boolean match(String text) { return Pattern.compile(regex).matcher(text).find(); }
    }
    private static final Pattern POLITICS = Pattern.compile(
        "\\b(politic[oa]s?|eleic(ao|oes)|president[ea]|governo|congresso|senado|parlament(ar|ares)|"+
        "partidos?|democracia|ditadura|urnas?|votac(ao|oes)|vot(ar|o)|esquerda|direita|"+
        "deputad[oa]s?|campanha eleitoral|prefeit[oa]|impeachment|stf|political|election|government|vote)\\b");
    private static final List<Rule> RHETORIC = List.of(
        new Rule("DEHUMANIZATION", "Desumanização ou hostilidade", 30,
            "\\b(vermes?|subhumanos?|lixo humano|praga humana|nao merece[m]? viver|extermin(ar|em))\\b"),
        new Rule("GENERALIZATION", "Generalização absoluta", 25,
            "\\b(todos eles|nenhum deles|essa gente toda|sao todos|sempre mentem|nunca prestam|quem discorda e)\\b"),
        new Rule("HUMILIATION", "Ataque ou humilhação", 20,
            "\\b(imbecis?|idiotas?|escorias?|canalhas?|inuteis?|burros?)\\b"),
        new Rule("CONFRONTATION", "Retórica de confronto", 15,
            "\\b(inimigos? do povo|traidores? da patria|guerra contra|acabar com todos)\\b"),
        new Rule("SILENCING", "Silenciamento ou exclusão", 10,
            "\\b(calar a boca de|banir todos|nao devem ter voz|nao merecem falar)\\b")
    );
    private static final Pattern THREAT = Pattern.compile(
        "\\b(vou te matar|vou matar voce|vamos matar|matem todos|exterminem todos|"+
        "vamos atacar|vou te agredir|kill them all|i will kill you)\\b");
    private static final Pattern HARMFUL_CALL = Pattern.compile(
        "\\b(ataquem (todos|essas pessoas)|expulsem (todos|essa gente)|"+
        "acabem com (todos|essa gente))\\b");

    static String normalize(String raw) {
        return Normalizer.normalize(raw == null ? "" : raw, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    /** unassessed indicates gaps in coverage, never a verdict on the media. */
    public static Assessment assess(String caption, String extracted, List<String> unassessed) {
        String combined = normalize((caption == null ? "" : caption) + "\n" + (extracted == null ? "" : extracted));
        List<Signal> signals = new ArrayList<>();
        List<String> reasons = new ArrayList<>();
        int polarization = 0, risk = 0;
        if (POLITICS.matcher(combined).find()) {
            for (Rule rule : RHETORIC) {
                if (rule.match(combined)) {
                    polarization += rule.score();
                    signals.add(new Signal(rule.code(), rule.label(), "NOTICE", rule.score()));
                }
            }
        }
        if (THREAT.matcher(combined).find()) {
            signals.add(new Signal("POSSIBLE_THREAT", "Possível ameaça explícita: exige revisão de contexto", "HIGH", 90));
            risk = 90;
        } else if (HARMFUL_CALL.matcher(combined).find()) {
            signals.add(new Signal("POSSIBLE_HARMFUL_CALL", "Possível incentivo à hostilidade: exige revisão", "HIGH", 70));
            risk = 70;
        }
        if (polarization >= 50) {
            reasons.add("Linguagem politicamente confrontativa: avaliar contexto antes de publicar.");
            risk = Math.max(risk, 40);
        }
        if (!unassessed.isEmpty()) reasons.add("Há modalidades não cobertas pela análise automática.");
        if (risk >= 40) reasons.add("Trechos potencialmente problemáticos requerem revisão humana.");
        boolean hasText = !combined.isBlank();
        if (!hasText) reasons.add("Não há texto legível suficiente para avaliar.");
        String decision = (risk >= 40 || !unassessed.isEmpty() || !hasText) ? "REVIEW" : "ALLOW";
        if ("ALLOW".equals(decision)) reasons.add("Nenhum padrão das regras textuais foi detectado; não representa garantia de conteúdo seguro ou verdadeiro.");
        reasons.add("A engine não verifica a veracidade de afirmações nem infere a ideologia do autor.");
        return new Assessment(decision, Math.min(100,polarization), Math.min(100,risk),
            List.copyOf(signals), List.copyOf(unassessed), List.copyOf(reasons), POLICY_VERSION, false);
    }
}
