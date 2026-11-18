# Despolar — Termômetro de linguagem polarizadora (MVP experimental v3)

## Escopo e limitações

Esta função mede **características textuais das publicações que o usuário fornece**, não a ideologia, filiação, voto, identidade política nem a personalidade dos autores. Não classifica pessoas como esquerda/direita/extrema-direita. Uma pontuação elevada é **um sinal de linguagem confrontativa nos exemplos**, não um julgamento sobre quem publicou. O resultado **não é diagnóstico científico** e não deve ser usado como único critério para excluir contatos.

A exportação `followers_1.json`/`following.json` informa as relações, **não traz as postagens de terceiros**. Esta versão não faz scraping, análise de imagens, OCR, coleta automática de perfis nem integração com IA externa. Textos fornecidos são processados localmente no backend; **o texto bruto não é persistido**. São armazenados apenas pontuação, quantidade, número de textos com tema político reconhecido, padrões acionados, aprovação humana e data.

## Fórmula transparente (regras heurísticas iniciais)

O motor primeiro procura marcadores de **assuntos públicos/políticos** (eleições, governo, parlamento, políticas públicas etc.) no texto. A pontuação confrontativa é calculada apenas nas postagens que mencionam esses assuntos; textos sem esses marcadores contam como 0. Detectar o assunto não identifica a posição ou filiação de quem escreveu.

Para cada uma das 1 a 20 postagens fornecidas (cada uma com no máximo 2.000 caracteres), o motor normaliza caixa e acentos e calcula uma soma de até 100 pontos quando encontra termos pré-definidos **em postagens com tema político reconhecido**:

| Dimensão da linguagem | Máximo por postagem | Exemplo do que a regra procura |
|---|---:|---|
| Desumanização e hostilidade | 30 | Expressões que retiram a humanidade de um grupo |
| Generalizações absolutas | 25 | Afirmações absolutas contra um grupo inteiro |
| Ataques e humilhação | 20 | Insultos diretos/generalizados |
| Sensacionalismo e confronto | 15 | Retórica de guerra, inimigos e traição |
| Silenciamento e exclusão | 10 | Expressões que buscam impedir participação/fala |

**Pontuação final**: média aritmética arredondada dos escores individuais das publicações. A mesma dimensão pontua uma única vez em cada postagem, evitando inflar um texto pela repetição da mesma palavra. Os padrões encontram-se em `PolarizationRules.java` e podem ser refinados com testes e revisão humana. **Não considera posicionamento político nem conteúdo de um partido/candidato**.

Faixas ilustrativas:
- 0–24: poucos padrões detectados.
- 25–49: alguma linguagem de confronto.
- 50–74: linguagem marcadamente confrontativa nos exemplos.
- 75–100: muitos padrões fortes no mesmo conjunto.

A pontuação 0 significa **nenhum sinal encontrado nessa lista limitada de padrões**, não ausência definitiva de polarização. Frases citadas para condenar ataques ou irônicas podem pontuar incorretamente. Amostras pequenas não representam a conta inteira.

Confiança informativa, por quantidade de amostras: 1–2 insuficiente, 3–6 baixa, 7–9 média, 10–20 moderada. Isso não é probabilidade estatística nem validação de acurácia.

## Filtro antes de operações

1. Abra **Termômetro de conteúdo** e ajuste a margem de 0 a 100 (inicialmente 60).
2. Informe o `@usuario` já importado e de 1 a 20 textos, separados por uma linha com `---`. Sugestão: forneça ao menos **3** textos, idealmente 10 ou mais.
3. Confira score, número de textos e padrões identificados.
4. Se o perfil não segue de volta e a amostra tiver pelo menos 3 textos, pressione **Aprovar para filtro**. Essa aprovação é individual e pode ser retirada. Nova análise revoga automaticamente a aprovação anterior.
5. Em **Configurar operação**, habilite **Aplicar filtro do termômetro**. A fila passa a conter apenas perfis que cumprem, simultaneamente: (a) não recíprocos, (b) Pendente ou Revisar, (c) score >= margem, (d) mínimo 3 textos e (e) aprovação humana explícita.
6. **Teste primeiro em simulação.** A execução real usa as mesmas proteções v2 de taxa, período permitido, retenção e pausa ao identificar recusa pelo Instagram.

Sem habilitar o filtro, as filas normais continuam com o comportamento habitual de não reciprocidade e status. O termômetro não muda o status de ninguém nem executa unfollows sozinho.

## API

- `GET /api/accounts/{id}/polarization?minimum=60`: resultados de conteúdo filtrados pelo score.
- `POST /api/accounts/{id}/polarization/analyze`: `{"username":"perfil","posts":["texto 1","texto 2", "texto 3"]}`.
- `POST /api/accounts/{id}/polarization/{username}/approve`: `{"approved":true}` ou `false`.
- `POST /api/accounts/{id}/operations`: campo opcional `minPolarization` (inteiro de 0 a 100); a fila usa exclusivamente resultados aprovados quando o campo é enviado.

## Privacidade e revisão

- Não armazenar textos integrais reduz exposição, mas a pontuação ainda pode ser equivocada ou causar rotulagem indevida. É possível retirar aprovação e reanalisar.
- Evite alimentar o algoritmo com textos privados de terceiros sem autorização.
- Para um produto público, será preciso obter permissão para qualquer coleta e efetuar avaliação de privacidade, validade metodológica, viés e mecanismos de contestação.
- Não utilizar a pontuação para avaliar pessoas em contextos de emprego, crédito, saúde, educação ou outros contextos sensíveis.
