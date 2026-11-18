# Despolar v6 — Estudo de viabilidade da API oficial do Instagram

Data de referência: 30/10/2026. **Pesquisa arquitetural, não integração OAuth implementada.** A página fornecida pelo usuário (`https://developers.facebook.com/documentation/development/permissions#i`) apresentou HTTP 429 no acesso automatizado. Conferimos o material da Meta no workspace oficial do Postman e as referências de permissões indexadas. Permissões e versão do Graph API devem ser confirmadas novamente antes de solicitar App Review.

## Resumo executivo

A Meta permite integrações oficiais com **contas profissionais (Business/Creator)**, mas não fornece listagens nominais de `followers`/`following` e não disponibiliza endpoint oficial de follow/unfollow. Nenhuma combinação de permissões resolve isso. A API não permite acompanhar Stories de qualquer perfil seguido. O arquivo ZIP exportado pelo usuário continua sendo a fonte oficialmente fornecida pelo titular para cruzamento de relacionamentos. O login em Chrome não substitui OAuth nem representa autorização API.

| Caso de uso | Oficial | Restrições / como implementar |
|---|---|---|
| Autenticar conta profissional | Sim | Instagram Login sem Página Facebook; ou Facebook Login com Página vinculada; OAuth/consentimento |
| Perfil, bio e mídia própria | Sim | Conta profissional autorizada; scopes base |
| Insights e contagens de seguidores | Sim | Scopes de métricas; contagens, não usuários individuais |
| Seguir / deixar de seguir | **Não** | Sem endpoint oficial; não prometer gestão automática online |
| Seguindo / seguidores por usuário | **Não** | Comparar exportações ZIP de titular em versão estática; dados envelhecem |
| Posts/Reels de outras contas | Parcial | Business Discovery via Facebook Login, outras contas profissionais elegíveis; não contas pessoais/privadas; não livre varredura |
| Stories da conta conectada | Parcial | Story edge/insights da própria conta profissional sujeito a escopo e janela de disponibilidade |
| Stories de contatos em geral | **Não** | Apenas conteúdo legitimamente fornecido pelo usuário ou por autor autorizado; não rastrear Stories privados |
| Comentários e mensagens | Parcial | Gestão da própria conta, scopes dedicados, regras de negócio e App Review |
| Publicação na própria conta | Sim | Scopes dedicados e fluxo de mídia; Story publishing possui requisitos adicionais por tipo de conta |
| Pré-moderação da futura rede própria | Sim, Despolar | Não depende da API Meta: API interna `/v1/analyze` |

## Modos de autenticação

### Instagram API with Instagram Login

- Instagram profissional Business ou Creator.
- Sem exigência de Página do Facebook vinculada para essa modalidade.
- Exemplos de permissões: `instagram_business_basic`, `instagram_business_content_publish`, `instagram_business_manage_comments`, `instagram_business_manage_messages`. Para Insights, verificar `instagram_business_manage_insights` no catálogo da versão da API aplicável.
- Não fornece relacionamentos individuais ou unfollow.

### Instagram API with Facebook Login

- Instagram profissional vinculado a Página Facebook.
- `instagram_basic`, `pages_show_list`, `pages_read_engagement`; adicionar `instagram_manage_insights` para métricas e Business Discovery, `instagram_content_publish` para publicação, etc. Nunca solicitar permissões desnecessárias.
- Business Discovery pode fornecer determinadas informações e mídia de outros perfis **profissionais**, mas não perfis pessoais arbitrários.

## Segurança e aprovação de plataforma

- Registrar Meta App própria e autenticar por OAuth com consentimento, `state`, PKCE quando suportado pelo fluxo, armazenamento de tokens com criptografia e rotação; nunca coletar senha no Despolar.
- Permissões avançadas podem exigir App Review, business verification, casos de uso, screencasts, política de privacidade e fluxo de exclusão de dados.
- Respeitar limites e mudanças de versão; marcar explicitamente capacidades indisponíveis em respostas e UI (`UNSUPPORTED_BY_PROVIDER`).
- Não usar endpoints privados/não documentados ou scraping automatizado como dependência para produto público; não prometer ausência de restrições.
- Para medição de polarização, avaliar **linguagem de conteúdo disponibilizado legitimamente**, com histórico, fontes e revisão; não inferir automaticamente filiação política privada de indivíduos.
- Retenção e consentimento de dados de terceiros precisam de revisão jurídica/LGPD antes de produção.

## Backlog da integração (ainda não implementado)

1. `InstagramConnection` (tenantId, platformUserId, kind, scopes, tokenRef) com tokens em secret vault, não no banco em texto puro.
2. Porta `SocialPlatformPort`: `connect()`, `getOwnProfile()`, `getOwnMedia()`, `getOwnStories()`, `getInsights()`, `discoverProfessionalMedia()`; `listFollowers()` e `unfollow()` devem retornar `UNSUPPORTED_BY_PROVIDER` para Instagram.
3. Adaptadores `InstagramLoginAdapter` e `FacebookLoginInstagramAdapter` e teste de capabilities por tipo de conta.
4. Endpoint de upload ZIP e revisão manual de relacionamentos continuam disponíveis sem autenticação Meta.
5. Webhooks apenas para eventos efetivamente suportados por produto e escopo autorizados; nunca prometer atualização da lista de seguidores por webhook.

## Fontes consultadas

- Permissões Meta fornecidas pelo usuário: https://developers.facebook.com/documentation/development/permissions#i (429 durante consulta)
- Workspace oficial Meta no Postman: https://www.postman.com/meta/instagram/overview
- Documentação oficial Meta no Postman: https://www.postman.com/meta/instagram/documentation/6yqw8pt/instagram-api
- Instagram Login (oficial): https://www.postman.com/meta/instagram/folder/1z5vxzu/instagram-api-with-instagram-login
- Documentação oficial da API Meta para Facebook Login também está disponível na coleção acima.
- Histórico de remoção da API antiga: https://developers.facebook.com/blog/post/2018/01/30/instagram-graph-api-updates/

**Nota:** documentação da Meta evolui. Validar cada endpoint, produto, política e scope no dashboard da app de desenvolvimento antes de produção.
