import type { AuthUser } from './types'

// TEMPORARY: the seeded people the demo lets you sign in as. Delete with the mock server.
export interface Persona extends AuthUser {
  note: string
}

/** Every demo account signs in with this password (and a code from the demo inbox). */
export const DEMO_PASSWORD = 'pawfect-demo'
const email = (userId: string) => `${userId}@demo.pawfect.hk`
const testEmails: Record<string, string | undefined> = {
  revan: import.meta.env.VITE_REVAN_EMAIL,
  lin: import.meta.env.VITE_LIN_EMAIL,
  hudson: import.meta.env.VITE_HUDSON_EMAIL,
  shahmeer: import.meta.env.VITE_SHAHMEER_EMAIL,
}

export const PERSONAS: Persona[] = [
  { role: 'OWNER', userId: 'mei', name: 'Mei Lam', note: 'pet owner with bookings in every state' },
  { role: 'OWNER', userId: 'kit', name: 'Kit Wong', note: 'pet owner' },
  { role: 'OWNER', userId: 'ada', name: 'Ada Cheung', note: 'pet owner' },
  { role: 'OWNER', userId: 'revan', name: 'Revan', note: 'review and email test account' },
  { role: 'OWNER', userId: 'lin', name: 'Lin', note: 'review and email test account' },
  { role: 'OWNER', userId: 'hudson', name: 'Hudson', note: 'pet owner test account' },
  { role: 'SITTER', userId: 'shahmeer', name: 'Shahmeer', note: 'new sitter and email test account' },
  { role: 'SITTER', userId: 'ivy', name: 'Ivy Tsang', note: 'new sitter, not applied yet' },
  { role: 'SITTER', userId: 'tom', name: 'Tom Fung', note: 'applicant, documents submitted' },
  { role: 'SITTER', userId: 'joe', name: 'Joe Lau', note: 'applicant, under review' },
  { role: 'SITTER', userId: 'lena', name: 'Lena Kwok', note: 'applicant, revision requested' },
  { role: 'SITTER', userId: 'ravi', name: 'Ravi Menon', note: 'applicant, not approved' },
  { role: 'SITTER', userId: 'wing', name: 'Wing Chan', note: 'approved sitter with requests and stays' },
  { role: 'SITTER', userId: 'daniel', name: 'Daniel Ho', note: 'approved sitter' },
  { role: 'ADMIN', userId: 'sam', name: 'Sam Yip', note: 'Pawfect admin who verifies sitters' },
].map((p) => ({ ...p, role: p.role as Persona['role'], email: testEmails[p.userId] || email(p.userId) }))
