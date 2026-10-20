/** Who is asking. Today this comes from the mock sign-in; later from the real session. */
export interface Actor {
  role: 'OWNER' | 'SITTER' | 'ADMIN'
  userId: string
}

export class ApiError extends Error {
  readonly status: number
  /** A stable reason screens can branch on, such as EMAIL_TAKEN. */
  readonly code?: string

  constructor(status: number, message: string, code?: string) {
    super(message)
    this.status = status
    this.code = code
  }
}
