import React, {useEffect, useState, useCallback, useRef} from 'react';
import {createRoot} from 'react-dom/client';
import {Activity, Archive, ArrowLeftRight, ArrowUpRight, CheckCircle2, ChevronDown, CircleAlert, CircleHelp, Clock3, Database, FileArchive, Filter, HeartHandshake, LayoutDashboard, LockKeyhole, MoreHorizontal, Play, RefreshCw, Search, ShieldCheck, SlidersHorizontal, UploadCloud, Users, X, Zap, BookOpen, ScanText, AlertTriangle} from 'lucide-react';
import './style.css';
import PublicationGate from './PublicationGate';
import MonitoringPanel from './MonitoringPanel';

type Obj = Record<string,any>;
const statusLabels: Record<string,string> = {
  PENDING:'Pendente', REVIEW:'Revisar', REMOVED:'Removido', PROTECTED:'Preservado', UNAVAILABLE:'Indisponível', MUTUAL:'Mútuo', FOLLOWER_ONLY:'Seguidor'
};
const targets:Record<string,string>={BOTH:'Pendentes e revisão',PENDING:'Somente pendentes',REVIEW:'Somente revisão'};
function showError(error:unknown) {return error instanceof Error?error.message:String(error);}
async function api(path:string, options:RequestInit={}):Promise<any> {
  const response=await fetch('/api'+path,{...options,headers:{'X-Despolar-Local':'1',...(options.headers||{})}});
  const data=await response.json().catch(()=>({error:'Servidor indisponível'}));
  if(!response.ok)throw new Error(data.error||`Erro HTTP ${response.status}`);
  return data;
}
function number(value:any){return Number(value||0).toLocaleString('pt-BR');}
function date(value:any){return value?new Date(value).toLocaleString('pt-BR'):'—';}
function Brand() {return <div className="brand"><div className="brand-icon"><HeartHandshake size={24}/></div><div><b>despolar<span>.</span></b><small>Conexões com propósito</small></div></div>;}
function StatePill({status}:{status:string}){return <span className={'pill '+(status||'').toLowerCase()}><span className="pill-dot"/>{statusLabels[status]||status}</span>;}
function App(){
  const [accounts,setAccounts]=useState<Obj[]>([]);
  const [account,setAccount]=useState<number|null>(null);
  const [summary,setSummary]=useState<Obj|null>(null);
  const [profiles,setProfiles]=useState<Obj[]>([]);
  const [safety,setSafety]=useState<Obj|null>(null);
  const [safetyDialog,setSafetyDialog]=useState(false);
  const [safetyLimits,setSafetyLimits]=useState({maxPerDay:'10',maxPerHour:'3',minGapSeconds:'900',startHour:'9',endHour:'21'});
  const [scores,setScores]=useState<Obj[]>([]);
  const [threshold,setThreshold]=useState(60);
  const [contentUser,setContentUser]=useState('');
  const [contentTexts,setContentTexts]=useState('');
  const [storyTexts,setStoryTexts]=useState('');
  const [ocrBusy,setOcrBusy]=useState(false);
  const [historyUser,setHistoryUser]=useState('');
  const [history,setHistory]=useState<Obj|null>(null);
  const [factUser,setFactUser]=useState('');
  const [factChecks,setFactChecks]=useState<Obj[]>([]);
  const [flagged,setFlagged]=useState<Obj[]>([]);
  const [factClaim,setFactClaim]=useState('');
  const [factType,setFactType]=useState('POST');
  const [factVerdict,setFactVerdict]=useState('UNVERIFIED');
  const [factEvidence,setFactEvidence]=useState('');
  const [factUrl,setFactUrl]=useState('');
  const [factNote,setFactNote]=useState('');
  const [contentResult,setContentResult]=useState<Obj|null>(null);
  const [useContentFilter,setUseContentFilter]=useState(false);

  const [events,setEvents]=useState<Obj[]>([]);
  const [filter,setFilter]=useState('ALL');
  const [search,setSearch]=useState('');
  const [page,setPage]=useState(0);
  const [tab,setTab]=useState<'dashboard'|'profiles'|'polarization'|'activity'|'engine'|'monitor'>('dashboard');
  const [importDialog,setImportDialog]=useState(false);
  const [operationDialog,setOperationDialog]=useState(false);
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState('');
  const [notice,setNotice]=useState('');
  const legacyInput=useRef<HTMLInputElement>(null);
  const [uploadName,setUploadName]=useState('wr.live');
  const [uploadFile,setUploadFile]=useState<File|null>(null);
  const [runMode,setRunMode]=useState('SIMULATE');
  const [runTargets,setRunTargets]=useState('BOTH');
  const [runCount,setRunCount]=useState('10');
  const [confirmLive,setConfirmLive]=useState(false);
  const selectAccount=useCallback(async (id:number)=>{
    try {
      const [s,e]=await Promise.all([api(`/accounts/${id}/summary`),api(`/accounts/${id}/events`)]);
      setSummary(s);setEvents(e);
    } catch(e){setError(showError(e));}
  },[]);
  const loadSafety=useCallback(async (id:number)=>{
    try{const result=await api(`/accounts/${id}/safety`);setSafety(result);setSafetyLimits({maxPerDay:String(result.maxPerDay),maxPerHour:String(result.maxPerHour),minGapSeconds:String(result.minGapSeconds),startHour:String(result.startHour),endHour:String(result.endHour)});}
    catch(e){setError(showError(e));}
  },[]);
  const loadScores=useCallback(async(id:number,minimum:number)=>{
    try{setScores(await api(`/accounts/${id}/polarization?minimum=${minimum}`));}
    catch(e){setError(showError(e));}
  },[]);
  const loadAccounts=useCallback(async ()=>{try{
    const list=await api('/accounts');setAccounts(list);
    setAccount(old=>old&&list.some((a:Obj)=>a.id===old)?old:(list[0]?.id||null));
  }catch(e){setError(showError(e));}},[]);
  useEffect(()=>{loadAccounts();},[loadAccounts]);
  useEffect(()=>{if(account){selectAccount(account);loadSafety(account);const timer=setInterval(()=>{selectAccount(account);loadSafety(account);},10000);return ()=>clearInterval(timer);}else {setSummary(null);setSafety(null);}},[account,selectAccount,loadSafety]);
  useEffect(()=>{if(account){loadScores(account,threshold);api(`/accounts/${account}/fact-checks/flagged`).then(setFlagged).catch(()=>setFlagged([]));}
    else {setScores([]);setFlagged([]);setHistory(null);setFactChecks([]);}},[account,threshold,loadScores]);
  useEffect(()=>{if(!account){setProfiles([]);return;}
    let valid=true;const load=()=>api(`/accounts/${account}/profiles?status=${encodeURIComponent(filter)}&search=${encodeURIComponent(search)}&page=${page}&size=50`).then(p=>{if(valid)setProfiles(p);}).catch(e=>{if(valid)setError(showError(e));});
    load();const timer=setInterval(load,6000);return ()=>{valid=false;clearInterval(timer);};
  },[account,filter,search,page]);
  async function importZip(ev:React.FormEvent){ev.preventDefault();if(!uploadFile)return;
    setBusy(true);setError('');setNotice('');
    try{const form=new FormData();form.append('username',uploadName.trim().replace('@',''));form.append('file',uploadFile);
      const result=await api('/imports',{method:'POST',body:form});setImportDialog(false);setUploadFile(null);await loadAccounts();setAccount(result.accountId);
      setNotice(`Importação concluída: ${number(result.nonreciprocal)} contas sem reciprocidade.`);setTab('dashboard');
    }catch(e){setError(showError(e));}finally{setBusy(false);}
  }
  async function importLegacy(file:File){if(!account)return;setBusy(true);setError('');try{
    const form=new FormData();form.append('file',file);
    const result=await api(`/accounts/${account}/legacy`,{method:'POST',body:form});
    setNotice(`Progresso anterior migrado: ${number(result.updated)} perfis. Revise as marcações antigas.`);
    await selectAccount(account);
  }catch(e){setError(showError(e));}finally{setBusy(false);if(legacyInput.current)legacyInput.current.value='';}}
  async function setStatus(username:string,status:string){setBusy(true);setError('');try{
    await api(`/accounts/${account}/profiles/${encodeURIComponent(username)}/status`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({status})});
    setProfiles(prev=>prev.map(p=>p.username===username?{...p,status}:p));if(account)await selectAccount(account);
  }catch(e){setError(showError(e));}finally{setBusy(false);}}
  async function saveSafety(){if(!account)return;setBusy(true);setError('');try{
    const settings=Object.fromEntries(Object.entries(safetyLimits).map(([k,v])=>[k,Number(v)]));
    const result=await api(`/accounts/${account}/safety`,{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify(settings)});
    setSafety(result);setSafetyDialog(false);setNotice('Regras conservadoras atualizadas. Não garantem ausência de restrições do Instagram.');
  }catch(e){setError(showError(e));}finally{setBusy(false);}}
  async function acknowledgeSafety(){if(!account)return;
    if(!window.confirm('Você conferiu o Status da Conta no Instagram e a restrição terminou?'))return;
    setBusy(true);try{setSafety(await api(`/accounts/${account}/safety/acknowledge`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({confirmation:'VERIFIQUEI_STATUS_DA_CONTA'})}));setNotice('Retenção de segurança liberada após sua confirmação.');}catch(e){setError(showError(e));}finally{setBusy(false);}}
  function parseSamples(value:string){return value.split(/\n\s*---\s*\n/).map(x=>x.trim()).filter(Boolean);}
  async function showHistory(username:string){if(!account)return;setError('');setHistoryUser(username);
    setHistory(null);try{setHistory(await api(`/accounts/${account}/polarization/${encodeURIComponent(username)}/history?limit=100`));}
    catch(e){setError(showError(e));}}
  async function showFactChecks(username:string){if(!account)return;setFactUser(username);setError('');
    try{setFactChecks(await api(`/accounts/${account}/fact-checks/${encodeURIComponent(username)}`));}
    catch(e){setError(showError(e));}}
  async function scanStory(file:File){if(!account)return;setOcrBusy(true);setError('');
    try{const form=new FormData();form.append('file',file);
      const result=await api(`/accounts/${account}/polarization/story/ocr`,{method:'POST',body:form});
      if(!result.text)throw new Error('Não foi identificado texto na captura. Informe manualmente.');
      setStoryTexts(old=>old.trim()?old.trim()+'\n---\n'+result.text:result.text);
      setNotice('Texto do Story reconhecido. Revise e corrija antes de reanalisar.');
    }catch(e){setError(showError(e));}finally{setOcrBusy(false);}}
  async function assessContent(ev:React.FormEvent){ev.preventDefault();if(!account)return;
    const posts=parseSamples(contentTexts),stories=parseSamples(storyTexts);
    if(posts.length+stories.length<1||posts.length+stories.length>20){setError('Informe de 1 a 20 textos entre posts e Stories, separados por ---');return;}
    setBusy(true);setError('');setContentResult(null);
    const username=contentUser.trim().replace('@','').toLowerCase();
    try{const result=await api(`/accounts/${account}/polarization/analyze-mixed`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({username,posts,stories})});
      setContentResult(result);await loadScores(account,threshold);await showHistory(username);
      setNotice('Reanálise registrada no histórico. Uma nova avaliação revoga aprovações anteriores.');
    }catch(e){setError(showError(e));}finally{setBusy(false);}}
  async function submitFactCheck(ev:React.FormEvent){ev.preventDefault();if(!account)return;setBusy(true);setError('');
    try{await api(`/accounts/${account}/fact-checks/${encodeURIComponent(factUser)}`,{method:'POST',headers:{'Content-Type':'application/json'},
      body:JSON.stringify({claim:factClaim,type:factType,verdict:factVerdict,evidenceUrl:factEvidence,contentUrl:factUrl,note:factNote})});
      setFactClaim('');setFactEvidence('');setFactUrl('');setFactNote('');setFactVerdict('UNVERIFIED');
      await showFactChecks(factUser);setFlagged(await api(`/accounts/${account}/fact-checks/flagged`));
      setNotice('Checagem manual registrada. Não é uma verificação automática de fatos.');
    }catch(e){setError(showError(e));}finally{setBusy(false);}}
  async function reviseFactCheck(id:number,verdict:string){if(!account)return;setBusy(true);setError('');
    try{await api(`/accounts/${account}/fact-checks/${id}`,{method:'PATCH',headers:{'Content-Type':'application/json'},body:JSON.stringify({verdict,note:'Revisão manual pelo usuário'})});
      await showFactChecks(factUser);setFlagged(await api(`/accounts/${account}/fact-checks/flagged`));setNotice('Veredicto atualizado e auditado.');
    }catch(e){setError(showError(e));}finally{setBusy(false);}}
  function reanalyze(username:string){setContentUser(username);setTab('polarization');
    document.getElementById('despolar-analysis-form')?.scrollIntoView({behavior:'smooth',block:'center'});}
  async function approveScore(username:string,approved:boolean){if(!account)return;setBusy(true);setError('');try{
    await api(`/accounts/${account}/polarization/${encodeURIComponent(username)}/approve`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({approved})});
    await loadScores(account,threshold);setNotice(approved?`@${username} aprovado manualmente para fila filtrada.`:`Aprovação de @${username} retirada.`);
  }catch(e){setError(showError(e));}finally{setBusy(false);}}
  async function startOperation(){setBusy(true);setError('');try{
    const count=Number(runCount);if(!Number.isInteger(count)||count<1||count>5000)throw new Error('Informe de 1 a 5.000 perfis');
    if(runMode==='LIVE'&&!confirmLive)throw new Error('Confirme que compreende o efeito da operação real.');
    const result=await api(`/accounts/${account}/operations`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({targets:runTargets,mode:runMode,count,...(useContentFilter?{minPolarization:threshold}:{})})});
    setOperationDialog(false);setNotice(`Operação #${result.id} enfileirada. ${runMode==='SIMULATE'?'Agente processará sem alterar o Instagram.':'Agente local precisa estar em execução.'}`);
    if(account)await selectAccount(account);
  }catch(e){setError(showError(e));}finally{setBusy(false);}}
  async function pauseOperation(){if(!summary?.latestOperation)return;setBusy(true);try{
    await api(`/operations/${summary.latestOperation.id}/pause`,{method:'POST'});
    if(account)await selectAccount(account);
  }catch(e){setError(showError(e));}finally{setBusy(false);}}
  function openProfiles(s:string){setFilter(s);setPage(0);setTab('profiles');}
  const op=summary?.latestOperation;const running=op&&['QUEUED','RUNNING'].includes(op.status);
  const metrics=summary?[{label:'Você segue',value:summary.following,icon:Users,change:'Exportação importada',class:'blue'},{label:'Seguem você',value:summary.followers,icon:HeartHandshake,change:'Exportação importada',class:'violet'},{label:'Sem reciprocidade',value:summary.nonreciprocal,icon:ArrowLeftRight,change:'Candidatos à limpeza',class:'coral'},{label:'Seguem mutuamente',value:summary.mutual,icon:ShieldCheck,change:'Protegidos por padrão',class:'green'}]:[];
  return <div className="shell">
    <aside className="sidebar"><Brand/><div className="sidebar-section">MENU PRINCIPAL</div>
      <button className={'nav '+(tab==='dashboard'?'active':'')} onClick={()=>setTab('dashboard')}><LayoutDashboard size={18}/> Visão geral</button>
      <button className={'nav '+(tab==='profiles'?'active':'')} onClick={()=>setTab('profiles')}><Users size={18}/> Relacionamentos <span className="nav-count">{summary?number(summary.nonreciprocal):'—'}</span></button>
      <button className={'nav '+(tab==='polarization'?'active':'')} onClick={()=>setTab('polarization')}><SlidersHorizontal size={18}/> Termômetro de conteúdo</button>
      <button className={'nav '+(tab==='engine'?'active':'')} onClick={()=>setTab('engine')}><ShieldCheck size={18}/> Pré-publicação</button>
      <button className={'nav '+(tab==='monitor'?'active':'')} onClick={()=>setTab('monitor')}><Activity size={18}/> Acompanhamento 4h</button>
      <button className={'nav '+(tab==='activity'?'active':'')} onClick={()=>setTab('activity')}><Activity size={18}/> Histórico</button>
      <div className="sidebar-section tools-label">FERRAMENTAS</div>
      <button className="nav" onClick={()=>setImportDialog(true)}><FileArchive size={18}/> Importar exportação</button>
      <button className="nav" onClick={()=>legacyInput.current?.click()} disabled={!account||busy}><Archive size={18}/> Migrar progresso v11</button>
      <input hidden ref={legacyInput} type="file" accept=".json,application/json" onChange={e=>{const file=e.target.files?.[0];if(file)void importLegacy(file);}}/>
      <button className="nav" onClick={()=>setOperationDialog(true)} disabled={!account}><SlidersHorizontal size={18}/> Configurar operação</button>
      <button className="nav" onClick={()=>setSafetyDialog(true)} disabled={!account}><ShieldCheck size={18}/> Proteção da conta</button>
      <div className="sidebar-bottom"><div className="local-tag"><span className="pulse"/> AMBIENTE LOCAL</div><small>Seus dados ficam no PostgreSQL da sua máquina. Nenhuma senha do Instagram é armazenada.</small></div>
    </aside>
    <main className="main"><header className="topbar"><div className="breadcrumb"><span>Workspace</span><span className="slash">/</span><b>{tab==='dashboard'?'Visão geral':tab==='profiles'?'Relacionamentos':tab==='polarization'?'Termômetro de conteúdo':tab==='engine'?'Pré-publicação':tab==='monitor'?'Monitoramento 4h':'Histórico de operações'}</b></div><div className="top-actions"><span className="local-desktop"><LockKeyhole size={14}/> Somente localhost</span><span className="avatar">D</span></div></header>
      <div className="content"><div className="headline"><div><div className="eyebrow">PAINEL DE CONTROLE <span>·</span> DESPOLAR</div><h1>{tab==='dashboard'?'Suas conexões, sob seu controle.':tab==='profiles'?'Gerenciar relacionamentos':tab==='polarization'?'Quanto confronto existe nos textos?':tab==='engine'?'Avaliação antes da publicação':tab==='monitor'?'Histórico de conteúdo observado':'Histórico e auditoria'}</h1><p>{tab==='dashboard'?'Menos ruído, mais autenticidade. Organize seus relacionamentos com transparência.':tab==='profiles'?'Revise contas e preserve as conexões que fazem sentido.':tab==='polarization'?'Analise o tom das publicações, sem inferir a ideologia ou o voto de pessoas.':tab==='engine'?'Envie texto, imagem ou vídeo para avaliação sem persistir o conteúdo.':tab==='monitor'?'Compare publicações e Stories autorizados a cada 4 horas, sem inferir crenças pessoais.':'Acompanhe importações, decisões e resultados sem perder o histórico.'}</p></div><div className="heading-buttons"><button className="button outline" onClick={()=>setImportDialog(true)}><UploadCloud size={17}/> Importar ZIP</button><button className="button primary" onClick={()=>setOperationDialog(true)} disabled={!account}><Play size={17}/> Nova operação</button></div></div>
      {error&&<div className="alert error"><CircleAlert size={18}/><span>{error}</span><button onClick={()=>setError('')}><X size={15}/></button></div>}
      {notice&&<div className="alert success"><CheckCircle2 size={18}/><span>{notice}</span><button onClick={()=>setNotice('')}><X size={15}/></button></div>}
      <div className="account-selector"><div className="account-select-text"><div className="account-badge">IG</div><div><span>Conta selecionada</span><strong>{summary?'@'+summary.username:'Nenhuma conta importada'}</strong></div></div><div className="selector-controls">{summary?.lastImport&&<span className="last-sync"><RefreshCw size={13}/> Exportação: {date(summary.lastImport.imported_at)}</span>}<div className="select-wrap"><select value={account??''} onChange={e=>setAccount(Number(e.target.value))}>{accounts.length?accounts.map(a=><option key={a.id} value={a.id}>@{a.username}</option>):<option value="">Sem contas</option>}</select><ChevronDown size={15}/></div></div></div>
      {!summary ? <div className="empty-page"><div className="empty-symbol"><FileArchive size={30}/></div><h2>Comece com a exportação do Instagram</h2><p>Envie o ZIP gerado no Instagram. Nós identificaremos seguidores, contas seguidas e relacionamentos mútuos, sem precisar de sua senha.</p><button className="button primary" onClick={()=>setImportDialog(true)}>Importar primeiro ZIP</button></div> : <>
      {tab==='engine'&&<PublicationGate/>}
      {tab==='monitor'&&account&&<MonitoringPanel account={account}/>}
      {tab==='dashboard' && <>
        {safety&&<section className={'panel safety-banner '+(safety.holdSince?'is-held':'')}>
          <div className="panel-heading"><div><div className="kicker">CONTROLE DE RISCO LOCAL</div><h2><ShieldCheck size={17}/> Proteção de ações</h2></div><button className="tiny-action" onClick={()=>setSafetyDialog(true)}>Configurar</button></div>
          <div className="safety-stats"><div><b>{number(safety.attemptsLast24h)} / {number(safety.maxPerDay)}</b><span>Tentativas nas últimas 24h</span></div><div><b>{number(safety.attemptsLastHour)} / {number(safety.maxPerHour)}</b><span>Última hora</span></div><div><b>{Math.round(Number(safety.minGapSeconds)/60)} min</b><span>Intervalo mínimo</span></div><div><b>{safety.holdSince?'Pausado':safety.allowed?'Liberado':'Aguardando'}</b><span>Estado de segurança</span></div></div>
          <div className="safety-message"><CircleAlert size={16}/><span>{safety.holdSince?`Restrição ativa: ${safety.holdReason}. Verifique o Status da Conta antes de liberar.`:safety.allowed?'Dentro dos limites definidos pelo aplicativo. Não significa aprovação oficial do Instagram.':`Próxima janela estimada: ${date(safety.nextEligibleAt)}`}</span>{safety.holdSince&&<button onClick={acknowledgeSafety} disabled={busy}>Já verifiquei no Instagram</button>}</div>
        </section>}

        <div className="stats-grid">{metrics.map(m=><div className="stat" key={m.label}><div className="stat-top"><span>{m.label}</span><div className={'stat-icon '+m.class}><m.icon size={19}/></div></div><div className="stat-value">{number(m.value)}</div><div className="stat-description">{m.change}</div></div>)}</div>
        <div className="two-columns"><section className="panel focus-panel"><div className="panel-heading"><div><div className="kicker">OPERAÇÕES</div><h2>Sua próxima limpeza</h2></div><MoreHorizontal size={18}/></div><div className="queue-cards"><button className="queue-tile" onClick={()=>openProfiles('PENDING')}><div className="queue-icon orange"><Clock3 size={18}/></div><div><b>{number(summary.pending)}</b><span>Pendentes</span></div><ArrowUpRight size={16}/></button><button className="queue-tile" onClick={()=>openProfiles('REVIEW')}><div className="queue-icon purple"><CircleHelp size={18}/></div><div><b>{number(summary.review)}</b><span>Em revisão</span></div><ArrowUpRight size={16}/></button><button className="queue-tile" onClick={()=>openProfiles('REMOVED')}><div className="queue-icon emerald"><CheckCircle2 size={18}/></div><div><b>{number(summary.removed)}</b><span>Removidos</span></div><ArrowUpRight size={16}/></button><button className="queue-tile" onClick={()=>openProfiles('PROTECTED')}><div className="queue-icon gray"><ShieldCheck size={18}/></div><div><b>{number(summary.protected)}</b><span>Preservados</span></div><ArrowUpRight size={16}/></button></div><button className="button primary wide" onClick={()=>setOperationDialog(true)}><Play size={16}/> Configurar novo processamento</button></section>
          <section className="panel balance-panel"><div className="panel-heading"><div><div className="kicker">RELACIONAMENTOS</div><h2>Panorama atual</h2></div><ArrowLeftRight size={18}/></div><div className="ratio-graphic"><div className="donut" style={{'--ratio':summary.following?Math.round(summary.mutual/summary.following*100):0} as React.CSSProperties}><div><b>{summary.following?Math.round(summary.mutual/summary.following*100):0}%</b><span>recíprocos</span></div></div><div className="legend"><div><i className="dot mint"/><span>Seguem mutuamente</span><b>{number(summary.mutual)}</b></div><div><i className="dot peach"/><span>Sem reciprocidade</span><b>{number(summary.nonreciprocal)}</b></div><div><i className="dot muted"/><span>Você não segue</span><b>{number(Math.max(0,Number(summary.followers)-Number(summary.mutual)))}</b></div></div></div><p className="subtle footnote">Números da última exportação, não da conta ao vivo.</p></section></div>
        <section className="panel operation-summary"><div className="panel-heading"><div><div className="kicker">MONITORAMENTO</div><h2>Última operação</h2></div><button className="tiny-action" onClick={()=>account&&selectAccount(account)}><RefreshCw size={14}/> Atualizar</button></div>{op?<><div className="operation-line"><div><span className="op-ref">#{op.id} · {op.mode==='LIVE'?'REAL':'SIMULAÇÃO'}</span><strong>{op.status==='QUEUED'?'Aguardando agente local':op.status==='RUNNING'?'Em andamento':op.status==='COMPLETED'?'Concluída':op.status==='PAUSED'?'Pausada':'Falhou'}</strong><p>{op.message||'—'}</p></div><div className="op-numbers"><b>{number(op.processed)} <span>/ {number(op.requested)}</span></b><small>perfis processados</small></div></div><div className="progress"><div style={{width:`${op.requested?Math.round(op.processed/op.requested*100):0}%`}}/></div>{running&&<button className="button outline stop" onClick={pauseOperation} disabled={busy}>Pausar operação</button>}</>:<div className="placeholder">Nenhuma operação criada. A primeira etapa recomendada é uma simulação.</div>}</section>
      </>}
      {tab==='profiles'&&<section className="panel profiles-panel"><div className="panel-heading"><div><div className="kicker">DADOS DA EXPORTAÇÃO</div><h2>Lista de relacionamentos</h2></div><span className="hint">50 perfis por página</span></div><div className="filters"><div className="search"><Search size={18}/><input placeholder="Buscar @usuário" value={search} onChange={e=>{setSearch(e.target.value);setPage(0);}}/></div><div className="select-wrap filter-select"><Filter size={15}/><select value={filter} onChange={e=>{setFilter(e.target.value);setPage(0);}}>{Object.entries({ALL:'Todos',PENDING:'Pendentes',REVIEW:'Revisar',REMOVED:'Removidos',PROTECTED:'Preservados',UNAVAILABLE:'Indisponíveis',MUTUAL:'Mútuos',FOLLOWER_ONLY:'Seguidores não seguidos'}).map(([value,label])=><option key={value} value={value}>{label}</option>)}</select><ChevronDown size={14}/></div></div><div className="table-wrap"><table><thead><tr><th>Perfil</th><th>Você segue</th><th>Segue você</th><th>Status</th><th>Ações</th></tr></thead><tbody>{profiles.length?profiles.map(row=><tr key={row.username}><td><div className="profile-name"><div className="mini-avatar">{row.username[0]?.toUpperCase()}</div><a href={`https://www.instagram.com/${row.username}/`} target="_blank" rel="noreferrer">@{row.username} <ArrowUpRight size={12}/></a></div>{Number(row.false_claims_verified||0)>0&&<div className="fact-flag"><AlertTriangle size={12}/> Fake news em conteúdo · checagem manual ({row.false_claims_verified})</div>}</td><td>{row.follows?'Sim':'Não'}</td><td>{row.followed_by?'Sim':'Não'}</td><td><StatePill status={row.status}/></td><td>{row.follows&&!row.followed_by?<div className="row-buttons"><button disabled={busy||!!running} onClick={()=>setStatus(row.username,row.status==='PROTECTED'?'PENDING':'PROTECTED')}>{row.status==='PROTECTED'?'Desproteger':'Preservar'}</button><button disabled={busy||!!running} onClick={()=>setStatus(row.username,'REVIEW')}>Revisar</button><button disabled={busy||!!running} onClick={()=>setStatus(row.username,'PENDING')}>Pendente</button></div>:<span className="locked"><LockKeyhole size={13}/> Preservado</span>}</td></tr>):<tr><td colSpan={5} className="no-data">Nenhum perfil encontrado com esses filtros.</td></tr>}</tbody></table></div><div className="pagination"><span>Página {page+1}</span><div><button onClick={()=>setPage(p=>Math.max(0,p-1))} disabled={page===0}>Anterior</button><button onClick={()=>setPage(p=>p+1)} disabled={profiles.length<50}>Próxima</button></div></div></section>}
      {tab==='polarization'&&<div className="polarization-layout">
        <section className="panel"><div className="panel-heading"><div><div className="kicker">TERMÔMETRO DE CONTEÚDO · V0.2</div><h2>Termômetro de polarização política no conteúdo (0–100)</h2></div><SlidersHorizontal size={18}/></div>
          <p className="content-disclaimer">A avaliação utiliza textos fornecidos por você, não identifica posicionamento político de pessoas, nem busca publicações automaticamente. É uma heurística experimental: ironia, citações e contexto podem alterar o sentido de uma frase.</p>
          <div className="thermometer"><span>0</span><div className="thermometer-gradient"><div className="thermometer-pointer" style={{left:`${threshold}%`}}/></div><span>100</span></div>
          <div className="threshold-heading"><strong>Margem mínima para candidatos à revisão</strong><b>{threshold}/100</b></div>
          <input className="threshold-slider" type="range" min="0" max="100" step="5" value={threshold} onChange={e=>setThreshold(Number(e.target.value))}/>
          <div className="thermometer-labels"><span>0–24 · Baixo</span><span>25–49 · Moderado</span><span>50–74 · Alto</span><span>75–100 · Muito alto</span></div>
          <p className="content-disclaimer">A margem apenas filtra resultados. Uma conta só será elegível para uma operação filtrada se você a aprovar individualmente, a amostra tiver ao menos três textos e ela não seguir você de volta.</p>
        </section>
        <section id="despolar-analysis-form" className="panel"><div className="panel-heading"><div><div className="kicker">PUBLICAÇÕES E STORIES · REANÁLISE</div><h2>Avaliar novamente e acompanhar a evolução</h2></div></div>
          <form onSubmit={assessContent} className="content-form"><label>Usuário já presente na exportação</label><input value={contentUser} onChange={e=>setContentUser(e.target.value)} placeholder="@perfil" required/>
            <label>Postagens (separe cada uma com uma linha contendo ---)</label><textarea value={contentTexts} onChange={e=>setContentTexts(e.target.value)} rows={5} placeholder={'Texto de uma postagem\n---\nTexto de outra postagem'}/>
            <label>Stories (separe por --- e corrija o OCR antes de salvar)</label>
            <textarea value={storyTexts} onChange={e=>setStoryTexts(e.target.value)} rows={5} placeholder={'Texto de um Story\n---\nTexto de outro Story'}/>
            <label className="story-upload"> <ScanText size={17}/> {ocrBusy?'Extraindo texto...':'Extrair texto de captura de Story (PNG/JPEG · OCR local)'}
              <input type="file" accept="image/png,image/jpeg" hidden disabled={ocrBusy||busy} onChange={e=>{const file=e.target.files?.[0];if(file)void scanStory(file);e.currentTarget.value='';}}/>
            </label>
            <p className="content-disclaimer">A captura deve ter sido obtida legitimamente. Não buscamos Stories automaticamente. O texto do OCR pode estar incorreto; revise-o antes de analisar.</p>
            <button className="button primary" disabled={busy||ocrBusy} type="submit">{busy?'Analisando...':'Reanalisar e registrar histórico'}</button></form>
          {contentResult&&<div className="content-result"><div><strong>{contentResult.score}/100</strong><small>Índice estimado · {contentResult.politicalPosts} de {contentResult.sampleCount} textos políticos · {contentResult.postCount} posts / {contentResult.storyCount} Stories · confiança {contentResult.confidence}</small></div><p>{contentResult.signals?.length?contentResult.signals.join(' · '):'Nenhum padrão do conjunto de regras foi encontrado.'}</p><small>Não é uma declaração sobre a identidade ou crenças do autor.</small></div>}
        </section>
        <section className="panel polarization-results"><div className="panel-heading"><div><div className="kicker">CONTROLE HUMANO</div><h2>Conteúdos na margem selecionada</h2></div><span className="hint">{scores.length} analisados nesta faixa</span></div>
          {scores.length?<div className="table-wrap"><table><thead><tr><th>Perfil</th><th>Termômetro</th><th>Amostra</th><th>Indícios textuais</th><th>Evolução</th><th>Decisão de revisão</th></tr></thead><tbody>{scores.map(x=><tr key={x.username}><td><strong>@{x.username}</strong><div className="muted-small">{statusLabels[x.status]||x.status}</div></td><td><div className="small-meter"><div style={{width:`${x.score}%`}}/></div><strong>{x.score}/100</strong></td><td>{x.sample_count} textos<div className="muted-small">{x.confidence==='INSUFFICIENT'?'Insuficiente':x.confidence==='LOW'?'Baixa':x.confidence==='MEDIUM'?'Média':'Moderada'}</div></td><td className="signals-cell">{x.signals||'Sem sinais detectados'}</td>
          <td><div className="row-buttons stacked-actions"><button onClick={()=>showHistory(x.username)}><BookOpen size={13}/> Ver histórico ({x.history_count||0})</button><button onClick={()=>reanalyze(x.username)}><RefreshCw size={13}/> Reanalisar</button><button onClick={()=>showFactChecks(x.username)}><AlertTriangle size={13}/> Checagens</button></div>
          {x.previous_score!=null&&<div className="muted-small">{Number(x.score)-Number(x.previous_score)>0?'↑':Number(x.score)-Number(x.previous_score)<0?'↓':'='} {Math.abs(Number(x.score)-Number(x.previous_score))} pontos</div>}</td><td>{x.follows&&!x.followed_by&&x.sample_count>=3&&['PENDING','REVIEW'].includes(x.status)?<button className="button outline" disabled={busy||!!running} onClick={()=>approveScore(x.username,!x.approved_for_review)}>{x.approved_for_review?'Retirar aprovação':'Aprovar para filtro'}</button>:<span className="locked">Não elegível / amostra insuficiente</span>}</td></tr>)}</tbody></table></div>:<p className="placeholder">Nenhuma análise corresponde à margem selecionada. Importe textos de publicações para começar.</p>}
        </section>
        {history&&<section className="panel history-panel"><div className="panel-heading"><div><div className="kicker">HISTÓRICO TEMPORAL</div><h2>Evolução de @{historyUser}</h2></div><button className="tiny-action" onClick={()=>setHistory(null)}>Fechar</button></div>
          <div className="trend-summary"><strong>{history.currentScore??'—'}/100</strong><span>{history.trend==='SAME_SAMPLE'?'Amostra repetida · sem tendência nova':history.trend==='UP'?'↑ Crescimento de '+history.delta+' pontos':history.trend==='DOWN'?'↓ Redução de '+Math.abs(history.delta)+' pontos':history.trend==='STABLE'?'Sem variação': 'Sem comparação anterior'}</span><small>{history.total} medições registradas</small></div>
          {history.entries?.length>1&&<svg className="history-graph" viewBox="0 0 650 180" role="img" aria-label="Evolução das pontuações de polarização"><line x1="28" y1="20" x2="28" y2="155" stroke="#9da3ad" strokeWidth="1"/><line x1="28" y1="155" x2="628" y2="155" stroke="#9da3ad" strokeWidth="1"/>
            <text x="1" y="25" fontSize="11" fill="currentColor">100</text><text x="8" y="157" fontSize="11" fill="currentColor">0</text>
            <polyline fill="none" stroke="#3f9c89" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" points={history.entries.slice().reverse().map((r:Obj,i:number,all:Obj[])=>`${28+(all.length===1?300:i*600/(all.length-1))},${155-Number(r.score)*1.3}`).join(' ')}/>
            {history.entries.slice().reverse().map((r:Obj,i:number,all:Obj[])=><circle key={r.id} cx={28+(all.length===1?300:i*600/(all.length-1))} cy={155-Number(r.score)*1.3} r="4" fill="#3f9c89"/>)}
          </svg>}
          <p className="content-disclaimer">{history.note}</p>
          <div className="table-wrap"><table><thead><tr><th>Quando</th><th>Índice</th><th>Posts</th><th>Stories</th><th>Confiança</th></tr></thead><tbody>{history.entries?.map((entry:Obj)=><tr key={entry.id}><td>{date(entry.recorded_at)}</td><td><strong>{entry.score}/100</strong></td><td>{entry.post_count??'—'}</td><td>{entry.story_count??'—'}</td><td>{entry.confidence}</td></tr>)}</tbody></table></div>
        </section>}
        <section className="panel fact-panel"><div className="panel-heading"><div><div className="kicker">CHECK-UP DE DESINFORMAÇÃO · REGISTRO MANUAL</div><h2>Evidências e verificações factuais</h2></div><AlertTriangle size={19}/></div>
          <p className="content-disclaimer">A flag se aplica a afirmações específicas com evidência de checagem, não determina que um perfil ou uma pessoa “mente”. Não há verificação automática de fatos nesta versão.</p>
          <div className="fact-selector"><label>Perfil para checagem</label><input placeholder="@perfil presente na exportação" value={factUser} onChange={e=>setFactUser(e.target.value.replace('@','').toLowerCase())}/><button className="button outline" disabled={!factUser||!account} onClick={()=>showFactChecks(factUser)}>Consultar histórico de checagens</button></div>
          {flagged.length>0&&<div className="flagged-profiles"><strong>Perfis com alegações marcadas como falsas (registro manual):</strong>{flagged.slice(0,12).map((x:Obj)=><button key={x.username} onClick={()=>showFactChecks(x.username)}>@{x.username} · {x.evidence_count} conteúdo(s)</button>)}</div>}
          <form onSubmit={submitFactCheck} className="fact-form"><label>Afirmação factual analisada</label><textarea value={factClaim} onChange={e=>setFactClaim(e.target.value)} rows={3} required minLength={10} placeholder="Descreva uma afirmação específica e verificável"/>
            <div className="fact-grid"><div><label>Formato</label><select value={factType} onChange={e=>setFactType(e.target.value)}><option value="POST">Postagem</option><option value="STORY">Story</option><option value="OTHER">Outro</option></select></div>
            <div><label>Resultado da checagem manual</label><select value={factVerdict} onChange={e=>setFactVerdict(e.target.value)}><option value="UNVERIFIED">Em verificação</option><option value="DISPUTED">Contestada / fora de contexto</option><option value="FALSE_VERIFIED">Falsa — evidência registrada</option><option value="TRUE_VERIFIED">Confirmada como verdadeira</option><option value="CORRECTED">Corrigida / retratada</option></select></div></div>
            <label>Link da publicação (opcional)</label><input type="url" placeholder="https://..." value={factUrl} onChange={e=>setFactUrl(e.target.value)}/>
            <label>Fonte de verificação (HTTPS; obrigatória para falso)</label><input type="url" placeholder="https://fonte-confiavel..." value={factEvidence} onChange={e=>setFactEvidence(e.target.value)} required={factVerdict==='FALSE_VERIFIED'}/>
            <label>Notas, contexto e justificativa</label><textarea rows={2} value={factNote} onChange={e=>setFactNote(e.target.value)}/>
            <button className="button primary" type="submit" disabled={!factUser||busy}>Registrar checagem com evidência</button></form>
          {factChecks.length>0&&<div className="table-wrap"><table><thead><tr><th>Afirmação</th><th>Resultado</th><th>Fonte</th><th>Atualizado</th><th>Correção</th></tr></thead><tbody>{factChecks.map((f:Obj)=><tr key={f.id}><td>{f.claim_text}</td><td><strong>{({UNVERIFIED:'Em verificação',DISPUTED:'Contestada',FALSE_VERIFIED:'Fake news · evidência registrada',TRUE_VERIFIED:'Verdadeira',CORRECTED:'Corrigida'} as Record<string,string>)[f.verdict]}</strong></td><td>{f.evidence_url?<a href={f.evidence_url} target="_blank" rel="noreferrer">Ver fonte <ArrowUpRight size={12}/></a>:'—'}</td><td>{date(f.reviewed_at)}</td><td>{f.verdict==='FALSE_VERIFIED'?<button disabled={busy} className="tiny-action" onClick={()=>reviseFactCheck(f.id,'CORRECTED')}>Marcar corrigida</button>:<button disabled={busy} className="tiny-action" onClick={()=>reviseFactCheck(f.id,'UNVERIFIED')}>Reabrir</button>}</td></tr>)}</tbody></table></div>}
        </section></div>}
      {tab==='activity'&&<section className="panel activity-panel"><div className="panel-heading"><div><div className="kicker">AUDITORIA</div><h2>Eventos recentes</h2></div><Database size={18}/></div>{events.length?events.map((e,i)=><div className="event" key={i}><div className="event-mark"><Activity size={15}/></div><div><b>{e.action.replaceAll('_',' ')}</b><p>{e.username?'@'+e.username+' · ':''}{e.details}</p></div><time>{date(e.occurred_at)}</time></div>):<div className="placeholder">Sem eventos ainda. Importe um ZIP para começar.</div>}</section>}
      </>}
      <footer><span>despolar. · Ambiente local de testes</span><span>Processos de remoção dependem da interface e dos limites do Instagram.</span></footer>
      </div></main>
      {safetyDialog&&<div className="overlay" onMouseDown={e=>{if(e.target===e.currentTarget)setSafetyDialog(false);}}><div className="modal safety-modal"><button className="close" onClick={()=>setSafetyDialog(false)}><X size={18}/></button><div className="modal-glyph"><ShieldCheck size={24}/></div><h2>Proteção da conta</h2><p>Limites locais conservadores, não oficiais. O Instagram pode impor restrições mesmo dentro desses limites. Uma restrição explícita interrompe as tentativas e exige revisão no Instagram.</p>
        <label>Tentativas por 24 horas (1–20)</label><input type="number" min={1} max={20} value={safetyLimits.maxPerDay} onChange={e=>setSafetyLimits(v=>({...v,maxPerDay:e.target.value}))}/>
        <label>Tentativas por hora (1–5)</label><input type="number" min={1} max={5} value={safetyLimits.maxPerHour} onChange={e=>setSafetyLimits(v=>({...v,maxPerHour:e.target.value}))}/>
        <label>Intervalo mínimo em segundos (300–3600)</label><input type="number" min={300} max={3600} step={60} value={safetyLimits.minGapSeconds} onChange={e=>setSafetyLimits(v=>({...v,minGapSeconds:e.target.value}))}/>
        <div className="safety-times"><div><label>Início (hora local)</label><input type="number" min={0} max={22} value={safetyLimits.startHour} onChange={e=>setSafetyLimits(v=>({...v,startHour:e.target.value}))}/></div><div><label>Fim (hora local)</label><input type="number" min={1} max={24} value={safetyLimits.endHour} onChange={e=>setSafetyLimits(v=>({...v,endHour:e.target.value}))}/></div></div>
        <div className="modal-actions"><button className="button outline" onClick={()=>setSafetyDialog(false)}>Cancelar</button><button className="button primary" onClick={saveSafety} disabled={busy}>Salvar regras</button></div></div></div>}
      {importDialog&&<div className="overlay" onMouseDown={e=>{if(e.target===e.currentTarget)setImportDialog(false);}}><form className="modal" onSubmit={importZip}><button className="close" type="button" onClick={()=>setImportDialog(false)}><X size={18}/></button><div className="modal-glyph"><UploadCloud size={24}/></div><h2>Importar exportação</h2><p>Selecione o ZIP original baixado do Instagram. A importação substitui o retrato anterior da conta, preservando decisões de revisão e proteção quando aplicável.</p><label>Usuário do Instagram</label><input value={uploadName} onChange={e=>setUploadName(e.target.value)} placeholder="wr.live" required/><label>Arquivo exportado (.zip)</label><label className="file-drop"><FileArchive size={22}/><span>{uploadFile?uploadFile.name:'Clique para escolher um ZIP'}</span><small>Até 25 MB · followers_1.json + following.json</small><input type="file" accept=".zip,application/zip" onChange={e=>setUploadFile(e.target.files?.[0]||null)} hidden required/></label><div className="modal-actions"><button className="button outline" type="button" onClick={()=>setImportDialog(false)}>Cancelar</button><button className="button primary" type="submit" disabled={busy||!uploadFile}>{busy?'Importando...':'Analisar ZIP'}</button></div></form></div>}
      {operationDialog&&<div className="overlay" onMouseDown={e=>{if(e.target===e.currentTarget)setOperationDialog(false);}}><div className="modal"><button className="close" onClick={()=>setOperationDialog(false)}><X size={18}/></button><div className="modal-glyph"><SlidersHorizontal size={24}/></div><h2>Configurar operação</h2><p>Selecione os estados e a quantidade máxima. O agente do Windows executa a fila; não armazenamos seu login.</p><label>Fila a processar</label><select className="form-select" value={runTargets} onChange={e=>setRunTargets(e.target.value)}>{Object.entries(targets).map(([key,value])=><option key={key} value={key}>{value}</option>)}</select><label>Quantidade de perfis</label><input type="number" min="1" max="5000" value={runCount} onChange={e=>setRunCount(e.target.value)}/><label className="filter-approval"><input type="checkbox" checked={useContentFilter} onChange={e=>setUseContentFilter(e.target.checked)}/> Aplicar filtro do termômetro ({threshold}/100 ou mais), apenas para perfis com amostra suficiente e aprovação manual</label><label>Tipo de execução</label><div className="mode-options"><button className={runMode==='SIMULATE'?'selected':''} onClick={()=>{setRunMode('SIMULATE');setConfirmLive(false);}}><CircleHelp size={18}/><b>Simulação</b><span>Sem alterar contas</span></button><button className={runMode==='LIVE'?'selected':''} onClick={()=>setRunMode('LIVE')}><Zap size={18}/><b>Execução real</b><span>Usa Chrome autenticado</span></button></div>{runMode==='LIVE'&&<label className="warning-confirm"><input type="checkbox" checked={confirmLive} onChange={e=>setConfirmLive(e.target.checked)}/> Autorizo deixar de seguir os perfis elegíveis. O Instagram pode limitar operações automatizadas.</label>}<div className="modal-actions"><button className="button outline" onClick={()=>setOperationDialog(false)}>Cancelar</button><button className="button primary" disabled={busy||!!running||(runMode==='LIVE'&&!confirmLive)} onClick={startOperation}>{busy?'Criando...':'Iniciar fila'}</button></div><div className="security-note"><LockKeyhole size={13}/> O agente não pede senha; a sessão existente precisa estar válida.</div></div></div>}
    </div>;
}
createRoot(document.getElementById('root')!).render(<React.StrictMode><App/></React.StrictMode>);
