# Despolar — PRD consolidado v2

**Missão:** promover despolarização e saúde informacional nas redes sociais, apoiando decisões informadas do usuário por meio de verificações explicáveis e dashboards orientados à ação.

## Problema
Algoritmos e hábitos de consumo podem reforçar exposição repetitiva a alegações falsas, conteúdos hostis e baixa diversidade de fontes. O usuário não sabe quem está publicando alegações comprovadamente falsas, como isso evolui ou que ações têm efeito real sobre sua exposição.

## Proposta de valor
Análise individual das contas que o usuário segue, quando conteúdo está acessível legal e tecnicamente; checagem de alegações com agentes de IA e fontes rastreáveis; aviso configurável acima de 10%; diagnósticos de polarização separados de posicionamento político; ações voluntárias e dashboards efetivos. **Creator/viralização é auxiliar.**

## Persona e fluxo principal
Pessoa conecta uma fonte de dados autorizada, escolhe redes/período, acompanha qualidade e cobertura da análise, abre a taxa de um perfil, vê exatamente quais posts sustentam o alerta, contesta veredictos e escolhe diversificar fontes, silenciar ou deixar de seguir voluntariamente. O acompanhamento registra evolução de 7, 30 e 90 dias com comparabilidade.

## Regras
- `taxa_de_falsidade = posts_com_alegacao_refutada / posts_factuais_verificados × 100`.
- Disparar notificação de taxa observada `>10%`, nunca `>=10%`, identificando se alerta é **provisório** (pouca amostra, cobertura ou evidências não revisadas) ou **qualificado**.
- Para rótulo privado “hostil à integridade informacional observada”, sugerido `n>=20`, cobertura >=60% e evidências revisadas. Critérios são propostas de produto, devem ser calibrados contra erros e enviesamentos; nunca acusar publicamente indivíduos.
- Contar posts distintos, não número de afirmações. Alegações inconclusivas, sátira, opinião e mera discordância não são falsas.
- Permitir correções, revisão humana e reversão de alertas.
- Nunca executar unfollow automaticamente por taxa de falsidade.

## Dashboards (requisitos de MVP)
1. **Panorama**: perfis acompanhados, conteúdo acessível, posts factuais checados, cobertura, proporção de falsos, alertas qualificados/provisórios, comparativos históricos.
2. **Perfis seguidos**: lista, busca, status da amostra, taxa e tendência; abrir posts e provas.
3. **Verificação de fatos**: alegações, linha do tempo, fontes, vereditos, rechecagens e contestações.
4. **Despolarização**: exposição a linguagem de hostilidade e concentração de fontes, indicadores de diversidade de informação, sugestões não partidárias.
5. **Intervenções**: plano voluntário de redução de exposição, revisões, silenciar/unfollow com confirmação, impacto e reversão quando possível.
6. **Transparência**: fluxo dos agentes, modelos e versões, erros, limitações de acesso, direitos sobre dados, consentimentos e exportação.

## Agentes
Ingestão autorizada -> Extração de alegações -> Busca de evidências -> Checagem factual -> Revisão crítica -> Agregação por perfil -> Análise de polarização -> Recomendações -> Auditoria. Cada fase deve poder falhar de modo seguro e mostrar lacunas.

## Requisitos não funcionais
Dados pessoais privados isolados por usuário; senhas não são coletadas; acesso às plataformas em conformidade com APIs e consentimento; exclusão/portabilidade; auditoria, criptografia e RBAC; transparência nas falhas; versionamento de política; qualidade por testes de regressão e conjuntos rotulados; observabilidade e controle de custos.

## Arquitetura alvo
Java 21, Spring Boot, arquitetura hexagonal, PostgreSQL, Kafka, workers IA/OCR/ASR, React/TypeScript, dashboards, OpenTelemetry/Grafana; ver `skills/despolar-core/references/architecture.md`.

## Continuidade de funcionalidades já definidas
A gestão do relacionamento seguidores/seguindo, filas pendentes/em revisão/removidos, histórico de perfis, stories, controle de limites, reprocessamento de falhas, comparativos e revisão de posts pré-publicação permanecem no roadmap. Os mecanismos de automação dependerão das capacidades e regras de cada plataforma. Nunca contornar limitações ou bloqueios.

## Entregas sugeridas
- **MVP 0**: importação de CSV/dados autorizados e demonstração analítica; dashboard com indicadores determinísticos, fontes registradas, contestação manual.
- **MVP 1**: conectores que sejam oficialmente permitidos, ingestão incremental, agentes de checagem com fontes verificáveis e revisão humana.
- **MVP 2**: mapa de bolhas, alertas longitudinalmente, ações e comparação antes/depois, mensageria e auditoria robusta.
- **MVP 3**: módulos complementares de criação, pré-publicação, unfollow consentido, publicação e expansão multirrede dentro das regras oficiais.

## Critérios de aceite mínimos
Taxa calculada exatamente; 10% = não acima; 10,1% = acima; amostra <20 = provisória; cobertura <60% = provisória; evidências pendentes = não qualificada; acesso indisponível explicitado; cada insight explica fontes e incerteza; exclusão recompõe agregados; testes comparativos sem discriminação por ideologia. Nenhum perfil real rotulado sem evidência apropriada.
