import React, {useEffect,useState} from 'react';
import {Activity, RefreshCw, CheckCircle2, AlertTriangle, Clock3} from 'lucide-react';

type Row=Record<string,any>;
async function api(url:string,options:RequestInit={}):Promise<any>{
 const res=await fetch('/api'+url,{...options,headers:{'X-Despolar-Local':'1',...(options.headers||{})}});
 const data=await res.json().catch(()=>({error:'Resposta inválida'}));
 if(!res.ok)throw new Error(data.error||data.message||`HTTP ${res.status}`);return data;
}
const fmt=(x:any)=>x?new Date(x).toLocaleString('pt-BR'):'—';
export default function MonitoringPanel({account}:{account:number}){
 const [enabled,setEnabled]=useState(false),[runs,setRuns]=useState<Row[]>([]);
 const [username,setUsername]=useState(''),[source,setSource]=useState('POST'),[text,setText]=useState('');
 const [history,setHistory]=useState<Row[]>([]),[status,setStatus]=useState(''),[busy,setBusy]=useState(false),[error,setError]=useState('');
 async function refresh(){const [c,r]=await Promise.all([api(`/accounts/${account}/monitor/config`),api(`/accounts/${account}/monitor/runs`)]);setEnabled(!!c.enabled);setRuns(r);}
 useEffect(()=>{void refresh().catch(e=>setError(String(e)));const t=setInterval(()=>void refresh().catch(()=>{}),30000);return ()=>clearInterval(t);},[account]);
 async function act(fn:()=>Promise<unknown>,msg:string){setBusy(true);setError('');try{await fn();setStatus(msg);await refresh();}catch(e){setError(e instanceof Error?e.message:String(e));}finally{setBusy(false);}}
 async function inspect(){if(!username)return;try{const v=await api(`/accounts/${account}/monitor/profiles/${encodeURIComponent(username)}`);setHistory(v.history||[]);}catch(e){setError(String(e));}}
 const stamp='Cada janela de 4h avalia somente evidências novas já autorizadas e enviadas. Não vasculha contas privadas, não captura Stories automaticamente e não classifica a ideologia de pessoas.';
 return <div className="monitor-page">
  <section className="panel" style={{padding:22,marginBottom:16}}><div className="panel-heading"><div><div className="kicker">ACOMPANHAMENTO DE CONTEÚDOS</div><h2><Activity size={19}/> Monitoramento de 4 em 4 horas</h2></div><Clock3 size={22}/></div>
   <p>{stamp}</p><p><strong>Situação:</strong> {enabled?'Monitoramento habilitado':'Desabilitado'} · Ambiente local</p>
   <div style={{display:'flex',gap:10,flexWrap:'wrap'}}><button className="button outline" disabled={busy} onClick={()=>void act(()=>api(`/accounts/${account}/monitor/config`,{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify({enabled:!enabled})}),enabled?'Monitoramento desabilitado':'Monitoramento habilitado')}>{enabled?'Desativar':'Ativar monitoramento'}</button>
   <button className="button primary" disabled={busy||!enabled} onClick={()=>void act(()=>api(`/accounts/${account}/monitor/run`,{method:'POST'}),'Ciclo registrado ou já processado nesta janela.')}><RefreshCw size={15}/> Executar ciclo agora</button></div>
   {status&&<p><CheckCircle2 size={14}/> {status}</p>}{error&&<p style={{color:'crimson'}}><AlertTriangle size={14}/> {error}</p>}
  </section>
  <section className="panel" style={{padding:22,marginBottom:16}}><div className="panel-heading"><h2>Adicionar evidências autorizadas</h2></div>
   <p>Cadastre até 20 textos de posts ou Stories de um perfil presente na importação. Cada texto deve ser separado por uma linha contendo <code>---</code>. O sistema grava somente pontuação e um fingerprint HMAC.</p>
   <label>Perfil importado</label><input placeholder="usuario_do_instagram" value={username} onChange={e=>setUsername(e.target.value.replace('@','').toLowerCase())}/>
   <label>Tipo de conteúdo</label><select value={source} onChange={e=>setSource(e.target.value)}><option value="POST">Postagem</option><option value="STORY">Story</option></select>
   <label>Conteúdo (sem inferir ideologia do autor)</label><textarea rows={5} value={text} onChange={e=>setText(e.target.value)} placeholder={'Texto recebido com autorização\n---\nOutro texto da mesma conta'}/>
   <div style={{display:'flex',gap:10,flexWrap:'wrap'}}><button className="button primary" disabled={busy||!username||!text.trim()} onClick={()=>void act(()=>api(`/accounts/${account}/monitor/evidence`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({username,type:source,texts:text.split(/\n\s*---\s*\n/).map(s=>s.trim()).filter(Boolean)})}),'Evidência processada sem armazenar texto bruto.')}>Analisar evidências</button>
    <button className="button outline" disabled={busy||!username} onClick={()=>void inspect()}>Ver histórico do perfil</button></div>
  </section>
  <section className="panel" style={{padding:22,marginBottom:16}}><div className="panel-heading"><h2>Últimos ciclos</h2></div>
   <div className="table-wrap"><table><thead><tr><th>Janela UTC</th><th>Início</th><th>Perfis</th><th>Status</th></tr></thead><tbody>{runs.length?runs.map((r:Row)=><tr key={r.id}><td>{fmt(r.bucket_at)}</td><td>{fmt(r.started_at)}</td><td>{r.profiles_scanned}</td><td>{r.status}</td></tr>):<tr><td colSpan={4}>Nenhum ciclo executado.</td></tr>}</tbody></table></div>
  </section>
  {history.length>0&&<section className="panel" style={{padding:22}}><div className="panel-heading"><h2>Histórico de @{username}</h2></div>
   <div className="table-wrap"><table><thead><tr><th>Quando</th><th>Polarização</th><th>Posts</th><th>Stories</th><th>Dados</th><th>Tendência</th><th>Alegações falsas verificadas*</th></tr></thead><tbody>{history.map((h:Row)=><tr key={h.id}><td>{fmt(h.bucket_at)}</td><td>{h.score==null?'—':`${h.score}/100`}</td><td>{h.post_count}</td><td>{h.story_count}</td><td>{h.coverage}</td><td>{h.trend}{h.delta!=null?` (${h.delta>0?'+':''}${h.delta})`:''}</td><td>{h.verified_false_claims}</td></tr>)}</tbody></table></div>
   <p className="content-disclaimer">* Apenas alegações com evidência registrada e checagem manual. Não constitui declaração de que a pessoa mente. Amostra insuficiente não produz tendência confiável.</p>
  </section>}
 </div>;
}
