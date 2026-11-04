import { useState, type ChangeEvent, type FormEvent } from 'react'
import { useActor } from '../app/useActor'
import { useApi } from '../api/useApi'
import { Button } from '../components/Button'
import { EvidenceList } from './EvidenceList'
import { readEvidence } from './evidence'
import { moderation } from './client'
import type { EvidenceAttachment, Report } from './types'
import { moment } from '../lib/format'

export function ReportUpdates({report}:{report:Report}) {
 const actor=useActor()
 const [open,setOpen]=useState(false)
 if(actor.role!=='ADMIN' && report.reporterId!==actor.userId) return null
 return <section className="stack"><Button type="button" variant="brand" aria-expanded={open} onClick={()=>setOpen(!open)}><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" style={{transform:open?'rotate(90deg)':undefined,transition:'transform 160ms ease'}} aria-hidden="true"><path d="m9 5 7 7-7 7" /></svg><span>{open?'Hide additional information':'Additional information and evidence'}</span></Button>{open&&<UpdatesBody report={report}/>}</section>
}
function UpdatesBody({report}:{report:Report}) {
 const actor=useActor();const [page,setPage]=useState(0)
 const {data,error,reload}=useApi(()=>moderation.followups(actor,report.id,page),[actor.userId,report.id,page])
 const [text,setText]=useState('');const [files,setFiles]=useState<EvidenceAttachment[]>([])
 const [key,setKey]=useState(()=>crypto.randomUUID());const [busy,setBusy]=useState(false);const [reading,setReading]=useState(false);const [problem,setProblem]=useState('');const [sent,setSent]=useState(false)
 async function attach(e:ChangeEvent<HTMLInputElement>){const selected=Array.from(e.target.files??[]);e.target.value='';if(!selected.length||reading)return;setReading(true);setProblem('');try{const added=await readEvidence(selected);if((data?.evidenceCount??0)+files.length+added.length>3)throw new Error('Up to 3 evidence files are allowed across the entire report.');setFiles([...files,...added]);setKey(crypto.randomUUID())}catch(e){setProblem((e as Error).message)}finally{setReading(false)}}
 async function submit(e:FormEvent){e.preventDefault();if(busy||reading||!text.trim())return;setBusy(true);setProblem('');setSent(false);try{await moderation.addFollowup(actor,report.id,text,files,key);setText('');setFiles([]);setKey(crypto.randomUUID());setSent(true);reload()}catch(e){setProblem((e as Error).message)}finally{setBusy(false)}}
 return <div className="stack">
  {error&&<p className="error-text" role="alert">{error.message}</p>}
  {!data&&!error&&<p role="status">Loading additional information...</p>}
  {data?.items.map(u=><article key={u.id} className="panel panel-pad stack"><p className="t-small text-stone">Added {moment(u.createdAt)}</p><p style={{whiteSpace:'pre-wrap'}}>{u.text}</p><EvidenceList files={u.evidence}/></article>)}
  {data?.total===0&&<p className="t-small text-stone">No additional information yet.</p>}
  {data&&(page>0||data.hasNext)&&<div className="chips"><Button variant="quiet" disabled={page===0} onClick={()=>setPage(page-1)}>Previous updates</Button><Button variant="quiet" disabled={!data.hasNext} onClick={()=>setPage(page+1)}>Next updates</Button></div>}
  {actor.userId===report.reporterId&&report.status==='PENDING'&&data&&<form className="stack" onSubmit={submit} aria-label="Add report information">
   <label className="field">Add information<textarea className="textarea" required maxLength={3000} disabled={busy} value={text} onChange={e=>{setText(e.target.value);setKey(crypto.randomUUID());setSent(false)}}/></label>
   <label className="field">Additional evidence<input type="file" multiple accept="image/png,image/jpeg,image/webp,application/pdf" disabled={busy||reading||data.evidenceCount+files.length>=3} onChange={attach}/><span className="t-small text-stone">{data.evidenceCount+files.length} of 3 attachments used across this report; 512 KB each.</span></label>
   <EvidenceList files={files} onRemove={busy?undefined:id=>{setFiles(files.filter(f=>f.id!==id));setKey(crypto.randomUUID())}}/>
   <p className="t-small text-stone">Your original report stays unchanged. Added information and evidence are private to you and admins and cannot be edited after submission.</p>
   <Button type="submit" disabled={busy||reading||!text.trim()}>{busy?'Adding...':reading?'Reading attachments...':'Add information'}</Button>
  </form>}
  {problem&&<p className="error-text" role="alert">{problem}</p>}{sent&&<p role="status">Additional information saved.</p>}
 </div>
}
