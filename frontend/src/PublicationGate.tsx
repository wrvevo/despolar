import React, {useState} from 'react';
import {ShieldCheck, UploadCloud, ScanText, AlertTriangle, CheckCircle2, RefreshCw, LockKeyhole, Video, Image as ImageIcon} from 'lucide-react';

type Signal={code:string,label:string,severity:string,scoreImpact:number};
type Review={analysisId:string,evaluatedAt:string,decision:'ALLOW'|'REVIEW',polarizationScore:number,
 policyRiskScore:number,signals:Signal[],unassessed:string[],reasons:string[],media:{imageType:string|null,videoType:string|null,
 framesInspected:number,videoDurationSeconds:number,videoHasAudio:boolean},policyVersion:string,contentStored:boolean,
 humanReviewRequired:boolean,ai?:{enabled:boolean,analyzed:boolean,polarizationScore:number|null,confidence:string,explanation:string,indicators:string[],factualClaims:string[],requiresFactCheck:boolean,modelVersion:string}};
const gaps:Record<string,string>={
 IMAGE_VISUAL_SEMANTICS_NOT_ANALYZED:'Interpretação visual da imagem ainda não disponível',
 IMAGE_OCR_UNAVAILABLE:'Não foi possível extrair texto da imagem',
 IMAGE_NO_READABLE_TEXT:'A imagem não contém texto reconhecível',
 VIDEO_AUDIO_NOT_TRANSCRIBED:'Áudio do vídeo ainda não transcrito',
 VIDEO_FRAMES_ONLY_SAMPLE:'Somente uma amostra dos quadros do vídeo foi analisada',
 VIDEO_VISUAL_SEMANTICS_NOT_ANALYZED:'Interpretação semântica das cenas ainda não disponível',
 VIDEO_NO_DECODABLE_FRAMES:'Não foi possível analisar quadros do vídeo',
 VIDEO_OCR_UNAVAILABLE:'Falha no reconhecimento de texto de quadros'
};
export default function PublicationGate(){
 const [description,setDescription]=useState('');
 const [image,setImage]=useState<File|null>(null);
 const [video,setVideo]=useState<File|null>(null);
 const [busy,setBusy]=useState(false);
 const [error,setError]=useState('');
 const [result,setResult]=useState<Review|null>(null);
 async function analyze(e:React.FormEvent){
  e.preventDefault();setError('');setResult(null);
  if(!description.trim()&&!image&&!video){setError('Informe uma descrição ou selecione uma mídia.');return;}
  if(image&&image.size>8*1024*1024){setError('Imagem acima de 8 MB.');return;}
  if(video&&video.size>48*1024*1024){setError('Vídeo acima de 48 MB.');return;}
  const form=new FormData();if(description.trim())form.set('description',description);if(image)form.set('image',image);if(video)form.set('video',video);
  setBusy(true);
  try{
   const r=await fetch('/engine/v1/analyze',{method:'POST',body:form,cache:'no-store'});
   const data=await r.json().catch(()=>({error:'A engine não respondeu corretamente.'}));
   if(!r.ok)throw new Error(data.error||`Falha HTTP ${r.status}`);
   setResult(data);
  }catch(e){setError(e instanceof Error?e.message:String(e));}
  finally{setBusy(false);}
 }
 return <div className="publication-gate">
  <div className="engine-mission"><ShieldCheck size={23}/><div><strong>API de avaliação pré-publicação</strong><p>Serviço independente da rede social. Analisa conteúdo enviado, responde e descarta as mídias após o processamento. Não publica nada.</p></div><span className="engine-chip"><LockKeyhole size={13}/> Sem persistência</span></div>
  <div className="engine-columns">
   <section className="panel engine-form-panel"><div className="panel-heading"><div><div className="kicker">ENTRADA MULTIMODAL</div><h2>Conteúdo para avaliação</h2></div><ScanText size={20}/></div>
    <form onSubmit={analyze} className="content-form">
     <label htmlFor="prepub-description">Descrição / legenda</label>
     <textarea id="prepub-description" value={description} onChange={e=>setDescription(e.target.value)} maxLength={8000} rows={6} placeholder="Digite o texto que será enviado para publicação..."/>
     <small className="engine-muted">{description.length}/8.000 caracteres. O texto não será gravado no banco.</small>
     <label className="engine-upload"><ImageIcon size={19}/><span><b>{image?image.name:'Selecionar imagem'}</b><small>JPEG, PNG ou WEBP · até 8 MB</small></span><UploadCloud size={18}/>
      <input type="file" accept="image/jpeg,image/png,image/webp" hidden onChange={e=>setImage(e.currentTarget.files?.[0]||null)}/></label>
     {image&&<button className="engine-clear" type="button" onClick={()=>setImage(null)}>Remover imagem</button>}
     <label className="engine-upload"><Video size={19}/><span><b>{video?video.name:'Selecionar vídeo'}</b><small>MP4 ou WEBM · até 48 MB · 60 segundos</small></span><UploadCloud size={18}/>
      <input type="file" accept="video/mp4,video/webm" hidden onChange={e=>setVideo(e.currentTarget.files?.[0]||null)}/></label>
     {video&&<button className="engine-clear" type="button" onClick={()=>setVideo(null)}>Remover vídeo</button>}
     {error&&<div className="engine-error"><AlertTriangle size={16}/>{error}</div>}
     <button type="submit" className="button primary engine-submit" disabled={busy}><RefreshCw size={17} className={busy?'engine-spin':''}/>{busy?'Analisando mídia...':'Analisar antes de publicar'}</button>
     <p className="engine-muted">Enviar para análise não envia o conteúdo para o Instagram ou para uma rede social. Nenhuma publicação é criada.</p>
    </form>
   </section>
   <section className="panel engine-result-panel"><div className="panel-heading"><div><div className="kicker">PARECER AUTOMATIZADO</div><h2>Decisão preliminar</h2></div><ShieldCheck size={20}/></div>
    {!result?<div className="engine-empty"><ShieldCheck size={45}/><strong>Aguardando análise</strong><p>Informe uma descrição, imagem ou vídeo e execute a engine para receber uma avaliação explicável.</p></div>:<>
     <div className={'engine-verdict '+(result.decision==='ALLOW'?'engine-allow':'engine-review')}>
      {result.decision==='ALLOW'?<CheckCircle2 size={23}/>:<AlertTriangle size={23}/>}
      <div><strong>{result.decision==='ALLOW'?'Sem alertas nas regras textuais':'Requer revisão humana'}</strong><small>{result.decision==='ALLOW'?'Não é uma certificação de segurança.':'Publicação não deve ser liberada automaticamente.'}</small></div>
     </div>
     <div className="engine-kpis"><div><span>Polarização textual</span><b>{result.polarizationScore}<small>/100</small></b></div><div><span>Risco detectado</span><b>{result.policyRiskScore}<small>/100</small></b></div></div>
     <div className="engine-meter"><div style={{width:`${result.polarizationScore}%`}}/></div>
     {result.ai?.enabled&&<div className="engine-ai-details"><h3>Interpretação semântica por IA</h3>
        <p><b>{result.ai.analyzed?'Analisado':'Não disponível'}</b> · Confiança: {result.ai.confidence} · Modelo: {result.ai.modelVersion}</p>
        <p>{result.ai.explanation}</p>
        {result.ai.indicators?.length>0&&<p><b>Sinais:</b> {result.ai.indicators.join(' · ')}</p>}
        {result.ai.factualClaims?.length>0&&<><b>Alegações a verificar (não são consideradas falsas):</b><ul>{result.ai.factualClaims.map((c,i)=><li key={i}>{c}</li>)}</ul></>}
       </div>}
     <h3>Justificativas</h3><ul className="engine-reasons">{result.reasons.map((reason,i)=><li key={i}>{reason}</li>)}</ul>
     {result.signals?.length>0&&<><h3>Indicadores</h3><div className="engine-signals">{result.signals.map(s=><span key={s.code}>{s.label}</span>)}</div></>}
     {result.unassessed?.length>0&&<><h3>Aspectos não analisados</h3><ul className="engine-reasons">{result.unassessed.map((g,i)=><li key={i}>{gaps[g]||g}</li>)}</ul></>}
     {result.media.framesInspected>0&&<p className="engine-muted">Vídeo: {result.media.framesInspected} quadro(s) amostrado(s), duração {result.media.videoDurationSeconds.toFixed(1)}s.</p>}
     <p className="engine-footnote">ID {result.analysisId} · Regra {result.policyVersion} · Não persistido</p>
    </>}
   </section>
  </div>
  <div className="engine-disclaimer"><AlertTriangle size={16}/><p><strong>Limites do MVP:</strong> OCR em imagens e quadros de vídeo não identifica imagens enganosas, deepfakes, cenas violentas nem fala no áudio. Esses casos seguem para revisão. Não classificamos filiação política do autor nem determinamos que uma alegação é falsa sem verificação independente. A integração de publicação deverá aplicar revisão e recurso humano.</p></div>
 </div>;
}
