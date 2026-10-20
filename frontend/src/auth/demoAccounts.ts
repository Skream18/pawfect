import type { AuthUser } from './types'

// TEMPORARY: the seeded people the demo lets you sign in as. Delete with the mock server.
export interface Persona extends AuthUser {
  note: string
}

/** Every demo account signs in with this password (and a code from the demo inbox). */
export const DEMO_PASSWORD = 'pawfect-demo'
const email = (userId: string) => `${userId}@demo.pawfect.hk`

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
].map((p) => ({ ...p, role: p.role as Persona['role'], email: email(p.userId) }))
