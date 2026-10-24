import type { EvidenceAttachment } from './types'
export function EvidenceList({ files, onRemove }: { files: EvidenceAttachment[]; onRemove?: (id: string) => void }) {
  if (!files.length) return null
  return <ul className="list" aria-label="Evidence attachments">{files.map(file => <li key={file.id} className="stack" style={{ gap: 'var(--s-2)', paddingBlock: 'var(--s-3)' }}>
    {file.type.startsWith('image/') && <img src={file.dataUrl} alt={`Evidence: ${file.name}`} loading="lazy" style={{ maxWidth: '100%', width: 240, maxHeight: 180, objectFit: 'contain', borderRadius: 'var(--s-2)' }} />}
    <a className="link" href={file.dataUrl} download={file.name}>Download {file.name} ({Math.ceil(file.size / 1024)} KB)</a>
    {onRemove && <button type="button" className="text-button link" onClick={() => onRemove(file.id)} aria-label={`Remove attachment ${file.name}`}>Remove attachment</button>}
  </li>)}</ul>
}
