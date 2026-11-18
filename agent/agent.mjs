import {chromium} from 'playwright-core';

// Executado no Windows do usuário. Não armazena credenciais/cookies nem cria novas abas.
// O Chrome precisa ter remote debugging habilitado em chrome://inspect/#remote-debugging.
const API = process.env.DESPOLAR_API || 'http://127.0.0.1:3000/api';
const CDP = process.env.DESPOLAR_CDP || 'http://127.0.0.1:9222';
const pollEveryMs = 5000;
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
const debug = process.argv.includes('--diagnose');
let running = true;
process.on('SIGINT', () => { running = false; console.log('\nEncerrando após a operação atual...'); });

async function request(path, method='GET', body) {
  const response = await fetch(API+path, {
    method,
    headers: {'content-type':'application/json','x-despolar-local':'1'},
    body: body === undefined ? undefined : JSON.stringify(body)
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.error || `${response.status} ${path}`);
  return data;
}
function isInstagram(page) {
  try { const url = new URL(page.url()); return url.hostname === 'instagram.com' || url.hostname === 'www.instagram.com'; }
  catch { return false; }
}
async function browserAndTab(username) {
  const browser = await chromium.connectOverCDP(CDP, {timeout: 15000});
  const contexts=browser.contexts();
  if(!contexts.length) throw new Error('Chrome não possui contexto de navegador acessível');
  const pages=contexts.flatMap(c => c.pages()).filter(isInstagram);
  const own=pages.find(p => {
    const pathname=new URL(p.url()).pathname.replace(/\/$/,'').toLowerCase();
    return pathname === '/' + username.toLowerCase();
  });
  if(!own) throw new Error(`Abra uma única aba em https://www.instagram.com/${username}/ antes de iniciar. Nenhuma aba será criada.`);
  if(pages.length>1) console.warn(`Atenção: existem ${pages.length} abas do Instagram. A operação usará somente a de @${username}.`);
  await own.goto(`https://www.instagram.com/${username}/`, {waitUntil:'domcontentloaded',timeout:30000});
  await own.waitForTimeout(1500);
  const ownButton=own.getByRole('button',{name:/^(Editar perfil|Edit profile)$/i});
  if(!(await ownButton.count()) && !(await own.getByText(/^(Editar perfil|Edit profile)$/i).count())) throw new Error(`Não foi possível validar login como @${username}. Verifique a aba e tente novamente.`);
  console.log(`Sessão validada: @${username}. Aba reutilizada; credenciais não são capturadas.`);
  return {browser,page:own};
}
function followingButton(page) {
  const role=page.getByRole('button',{name:/^(Seguindo|Following)$/i});
  const dom=page.locator('button, [role="button"]').filter({hasText:/^(Seguindo|Following)$/i});
  return {count: async()=> (await role.count())+(await dom.count()), click:async()=>{if(await role.count())await role.first().click({timeout:10000});else await dom.first().click({timeout:10000});}};
}
async function followState(page) {
  const body=(await page.locator('body').innerText({timeout:10000})).slice(0,7000);
  if(/Esta página não está disponível|Sorry, this page isn't available/i.test(body)) return 'UNAVAILABLE';
  if(/Tente novamente mais tarde|Try again later|Ação bloqueada|Action blocked|We restrict certain activity|Restringimos determinadas atividades|Confirme que você é humano/i.test(body)) return 'BLOCKED';
  if(/Entrar|Log in/i.test(body) && /Cadastre-se|Sign up/i.test(body) && !/Seguindo|Following/i.test(body)) return 'LOGIN';
  const following=followingButton(page);
  const follow=page.getByRole('button',{name:/^(Seguir|Follow)$/i});
  if(await following.count()) return 'FOLLOWING';
  if(await follow.count()) return 'NOT_FOLLOWING';
  return 'UNKNOWN';
}
async function operate(page,username,operationId) {
  await page.goto(`https://www.instagram.com/${username}/`,{waitUntil:'domcontentloaded',timeout:25000});
  await page.waitForTimeout(1100);
  let initial=await followState(page);
  if(initial==='BLOCKED') return {outcome:'SAFETY_HOLD',message:'Instagram indicou bloqueio ou verificação de atividade antes de clicar'};
  if(initial==='LOGIN') return {outcome:'SAFETY_STOP',message:'Sessão não autenticada; nenhuma ação executada'};
  if(initial==='UNAVAILABLE')return {outcome:'UNAVAILABLE',message:'Página indisponível, sem tentativa de remoção'};
  if(initial==='NOT_FOLLOWING')return {outcome:'REMOVED',message:'Já não segue (confirmado na sessão autenticada)'};
  if(initial!=='FOLLOWING')return {outcome:'REVIEW',message:'Estado não identificável; nenhuma ação executada'};
  // O backend conta e autoriza cada tentativa ATOMICAMENTE antes de qualquer clique.
  // Não há randomização, mudança de identidade nem forma de contornar limites do Instagram.
  const gate=await request(`/operations/${operationId}/safety/permit`,'POST',{username});
  if(!gate.allowed)return {outcome:'SAFETY_STOP',message:`Regra local: ${gate.reason}; próxima janela: ${gate.nextEligibleAt||'revisão manual'}`};
  await followingButton(page).click();
  const confirm=page.getByRole('button',{name:/^(Deixar de seguir|Unfollow)$/i});
  const fallback=page.locator('button, [role="button"]').filter({hasText:/^(Deixar de seguir|Unfollow)$/i});
  if(!(await confirm.count())&&!(await fallback.count()))return {outcome:'SAFETY_HOLD',message:'Após abrir Seguindo, o diálogo de confirmação não apareceu: resultado incerto'};
  if(await confirm.count())await confirm.first().click({timeout:10000}); else await fallback.first().click({timeout:10000});
  await page.waitForTimeout(1000);
  let after=await followState(page);
  if(after==='BLOCKED')return {outcome:'SAFETY_HOLD',message:'Instagram indicou bloqueio após a tentativa'};
  if(after==='LOGIN')return {outcome:'SAFETY_STOP',message:'Sessão expirada após a tentativa'};
  if(after==='NOT_FOLLOWING')return {outcome:'REMOVED',message:'Botão Seguir confirmado após remoção'};
  if(after==='FOLLOWING')return {outcome:'SAFETY_HOLD',message:'Tentativa não confirmada: botão Seguindo continua visível; possível restrição'};
  return {outcome:'SAFETY_HOLD',message:`Resultado incerto após tentativa de remoção: ${after}`};
}
async function runOperation(op) {
  const id=Number(op.id),mode=op.mode,accountId=Number(op.account_id);
  console.log(`\nOperação #${id} ${mode} — ${op.requested} perfis`);
  const summary=await request(`/accounts/${accountId}/summary`);
  const items=await request(`/operations/${id}/items`);
  let context=null;
  try {
    if(mode==='LIVE') context=await browserAndTab(summary.username);
    let unresolvedInRow=0;
    for(const item of items) {
      if(!running){await request(`/operations/${id}/finish`,'POST',{status:'PAUSED',message:'Operação interrompida pelo operador'});return;}
      const live=await request(`/operations/${id}`);
      if(live.status!=='RUNNING'){console.log('Operação pausada/encerrada no painel.');return;}
      if(live.pause_requested){await request(`/operations/${id}/finish`,'POST',{status:'PAUSED',message:'Pausado a pedido do painel'});return;}
      if(item.status!=='QUEUED')continue;
      let result;
      if(mode==='SIMULATE') result={outcome:'SIMULATED',message:'Simulação: nenhuma ação no Instagram'};
      else {
        try {result=await operate(context.page,item.username,id);}
        catch (e) {
          const message=String(e.message).slice(0,240);
          // Falha de API/validação não deve virar um simples REVIEW e permitir novos cliques.
          result=/safety|permit|fetch|HTTP|503|500|conexão|network|409/i.test(message)
            ?{outcome:'SAFETY_STOP',message:`Falha no controle de segurança: ${message}`}
            :{outcome:'REVIEW',message:`Erro de navegação ou botão: ${message}`};
        }
      }
      if(result.outcome==='SAFETY_STOP') {
        await request(`/operations/${id}/finish`,'POST',{status:'PAUSED',message:`Proteção: ${result.message}. Não haverá retomada automática.`});
        console.warn('Operação pausada sem clique adicional:',result.message);return;
      }
      if(result.outcome==='SAFETY_HOLD') {
        // Se a ação foi incerta, nunca contar como removida.
        await request(`/operations/${id}/report`,'POST',{username:item.username,outcome:'REVIEW',message:result.message});
        await request(`/operations/${id}/safety/hold`,'POST',{reason:result.message});
        await request(`/operations/${id}/finish`,'POST',{status:'PAUSED',message:`Proteção ativada: ${result.message}. Confira o Status da Conta no Instagram.`});
        console.error('Bloqueio preventivo persistido:',result.message);return;
      }
      await request(`/operations/${id}/report`,'POST',{username:item.username,...result});
      if(result.outcome==='REVIEW')unresolvedInRow++; else unresolvedInRow=0;
      console.log(`[${item.username}] ${result.outcome}: ${result.message}`);
      if(mode==='LIVE'&&unresolvedInRow>=3){
        await request(`/operations/${id}/finish`,'POST',{status:'PAUSED',message:'Três perfis com estado desconhecido em sequência. Revise a interface antes de continuar.'});
        return;
      }
      if(mode==='LIVE')await sleep(2500);
    }
    await request(`/operations/${id}/finish`,'POST',{status:'COMPLETED',message:'Fila processada. Verifique os perfis em revisão.'});
  } catch(e) {
    console.error('Falha durante a operação:',e.message);
    await request(`/operations/${id}/finish`,'POST',{status:'PAUSED',message:`Agente não conseguiu concluir: ${String(e.message).slice(0,240)}`}).catch(()=>{});
  } finally {
    if(context)await context.browser.close().catch(()=>{});
  }
}
async function main() {
  console.log('Despolar / Agente local. Não armazenamos login ou senha. API:',API);
  await request('/health');
  if(debug) {
    const accounts=await request('/accounts');
    if(!accounts.length)throw new Error('Importe um ZIP no painel antes de diagnosticar o Chrome');
    const username=accounts[0].username;
    const b=await browserAndTab(username);
    await b.browser.close();
    console.log('DIAGNÓSTICO APROVADO (sem remoções).');return;
  }
  console.log('Pronto para receber operações. Deixe este terminal aberto. Ctrl+C encerra com segurança.');
  while(running) {
    try {const op=await request('/agent/claim','POST');if(op.available!==false)await runOperation(op);}
    catch(e){console.error('Agente:',e.message);}
    await sleep(pollEveryMs);
  }
}
main().catch(e=>{console.error('Falha:',e.message);process.exitCode=1;});
