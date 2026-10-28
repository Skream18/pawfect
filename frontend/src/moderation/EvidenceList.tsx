import { useEffect, useState } from 'react'
import type { EvidenceAttachment } from './types'
import { moderation } from './client'
import { useActor } from '../app/useActor'
function EvidenceItem({ file, onRemove }: {file: EvidenceAttachment; onRemove?: (id: string) => void}) {
  const { userId, role } = useActor()
  const { id, dataUrl } = file
  const key = `${role}:${userId}:${id}`
  const [remote, setRemote] = useState<{key: string; url: string}>()
  const url = dataUrl ?? (remote?.key === key ? remote.url : undefined)
  const [error, setError] = useState('')
  useEffect(() => {
    if (dataUrl) return
    let live = true; let objectUrl: string | undefined
    moderation.evidence({ userId, role }, { id }).then(blob => { if (live) { objectUrl = URL.createObjectURL(blob); setRemote({key, url: objectUrl}) } }, () => { if (live) setError('Evidence could not be loaded.') })
    return () => { live = false; if (objectUrl) URL.revokeObjectURL(objectUrl) }
  }, [userId, role, id, dataUrl, key])
  return <li className="stack" style={{gap:'var(--s-2)',paddingBlock:'var(--s-3)'}}>
    {url && file.type.startsWith('image/') && <img src={url} alt={`Evidence: ${file.name}`} loading="lazy" style={{maxWidth:'100%',width:240,maxHeight:180,objectFit:'contain'}} />}
    {url ? <a className="link" href={url} download={file.name}>Download {file.name} ({Math.ceil(file.size/1024)} KB)</a> : <p role="status">{error || `Loading ${file.name}...`}</p>}
    {onRemove && <button className="text-button link" type="button" onClick={() => onRemove(file.id)}>Remove attachment {file.name}</button>}
  </li>
}
export function EvidenceList({files,onRemove}:{files:EvidenceAttachment[];onRemove?:(id:string)=>void}) {
  return files.length ? <ul className="list" aria-label="Evidence attachments">{files.map(file => <EvidenceItem key={file.id} file={file} onRemove={onRemove} />)}</ul> : null
}
