import type { EvidenceAttachment } from './types'
export const MAX_EVIDENCE_FILES = 3
export const MAX_EVIDENCE_BYTES = 512 * 1024
const allowed = ['image/png', 'image/jpeg', 'image/webp', 'application/pdf']
function matchesType(bytes: Uint8Array, type: string) {
  const ascii = (start: number, end: number) => String.fromCharCode(...bytes.slice(start, end))
  if (type === 'image/png') return bytes.length >= 8 && [137,80,78,71,13,10,26,10].every((n,i) => bytes[i] === n)
  if (type === 'image/jpeg') return bytes.length >= 3 && bytes[0] === 255 && bytes[1] === 216 && bytes[2] === 255
  if (type === 'image/webp') return bytes.length >= 12 && ascii(0,4) === 'RIFF' && ascii(8,12) === 'WEBP'
  return type === 'application/pdf' && ascii(0,5) === '%PDF-'
}
export function validateEvidence(files: EvidenceAttachment[]) {
  if (!Array.isArray(files) || files.length > MAX_EVIDENCE_FILES) throw new Error('Attach up to 3 evidence files.')
  const ids = new Set<string>()
  for (const file of files) {
    if (!file || typeof file.name !== 'string' || !file.name.trim() || file.name.length > 200 || typeof file.id !== 'string' || ids.has(file.id)) throw new Error('Invalid attachment name or identifier.')
    ids.add(file.id)
    if (!allowed.includes(file.type)) throw new Error('Use PNG, JPEG, WebP, or PDF evidence files.')
    if (!Number.isInteger(file.size) || file.size < 1 || file.size > MAX_EVIDENCE_BYTES) throw new Error('Each evidence file must be non-empty and no larger than 512 KB.')
    const prefix = `data:${file.type};base64,`
    if (typeof file.dataUrl !== 'string' || !file.dataUrl.startsWith(prefix)) throw new Error('Invalid evidence file data.')
    const encoded = file.dataUrl.slice(prefix.length)
    if (encoded.length > Math.ceil(MAX_EVIDENCE_BYTES / 3) * 4 || !/^[A-Za-z0-9+/]+={0,2}$/.test(encoded)) throw new Error('Invalid evidence file data.')
    let decoded: string
    try { decoded = atob(encoded) } catch { throw new Error('Invalid evidence encoding.') }
    if (decoded.length !== file.size || !matchesType(Uint8Array.from(decoded, c => c.charCodeAt(0)), file.type)) throw new Error('The file content does not match its size or type.')
  }
}
export async function readEvidence(files: File[]): Promise<EvidenceAttachment[]> {
  if (files.length > MAX_EVIDENCE_FILES) throw new Error('Attach up to 3 evidence files.')
  const result = []
  for (const file of files) {
    if (!allowed.includes(file.type)) throw new Error('Use PNG, JPEG, WebP, or PDF evidence files.')
    if (file.size < 1 || file.size > MAX_EVIDENCE_BYTES) throw new Error('Each evidence file must be non-empty and no larger than 512 KB.')
    const bytes = new Uint8Array(await file.arrayBuffer())
    let binary = ''
    for (const byte of bytes) binary += String.fromCharCode(byte)
    result.push({ id: crypto.randomUUID(), name: file.name, type: file.type, size: file.size, dataUrl: `data:${file.type};base64,${btoa(binary)}` })
  }
  validateEvidence(result)
  return result
}
