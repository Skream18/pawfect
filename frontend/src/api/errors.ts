/** Who is asking. Today this comes from the temporary viewAsRole stub; later from sign-in. */
export interface Actor {
  role: 'OWNER' | 'SITTER' | 'ADMIN'
  userId: string
}

export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}
