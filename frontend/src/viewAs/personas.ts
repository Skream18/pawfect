import type { Actor } from '../api/client'

// TEMPORARY: who the demo lets you look around as. Delete with ViewAsProvider once real sign-in exists.
export interface Persona extends Actor {
  name: string
  note: string
}

export const PERSONAS: Persona[] = [
  { role: 'OWNER', userId: 'mei', name: 'Mei Lam', note: 'pet owner with bookings in every state' },
  { role: 'OWNER', userId: 'kit', name: 'Kit Wong', note: 'pet owner' },
  { role: 'OWNER', userId: 'ada', name: 'Ada Cheung', note: 'pet owner' },
  { role: 'SITTER', userId: 'ivy', name: 'Ivy Tsang', note: 'new sitter, not applied yet' },
  { role: 'SITTER', userId: 'tom', name: 'Tom Fung', note: 'applicant, documents submitted' },
  { role: 'SITTER', userId: 'joe', name: 'Joe Lau', note: 'applicant, under review' },
  { role: 'SITTER', userId: 'lena', name: 'Lena Kwok', note: 'applicant, revision requested' },
  { role: 'SITTER', userId: 'ravi', name: 'Ravi Menon', note: 'applicant, not approved' },
  { role: 'SITTER', userId: 'wing', name: 'Wing Chan', note: 'approved sitter with requests and stays' },
  { role: 'SITTER', userId: 'daniel', name: 'Daniel Ho', note: 'approved sitter' },
  { role: 'ADMIN', userId: 'sam', name: 'Sam Yip', note: 'Pawfect admin who verifies sitters' },
]

export const DEFAULT_OWNER = PERSONAS[0]
export const DEFAULT_SITTER = PERSONAS[3]
export const DEFAULT_ADMIN = PERSONAS[10]

export const ROLE_HOME: Record<Persona['role'], string> = {
  OWNER: '/owner',
  SITTER: '/sitter',
  ADMIN: '/admin',
}
