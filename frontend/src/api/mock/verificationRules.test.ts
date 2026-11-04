import { describe, expect, it } from 'vitest'
import { ApiError, type Actor } from '../errors'
import type { BackgroundCheckView, VerificationAction } from '../types'
import { allowedApplicationActions, applyApplication, type ApplicationRecord } from './verificationRules'

const admin: Actor = { role: 'ADMIN', userId: 'sam' }
const sitter: Actor = { role: 'SITTER', userId: 'ivy' }
const otherAdmin: Actor = { role: 'ADMIN', userId: 'lee' }

const check = (status: BackgroundCheckView['status'], method: BackgroundCheckView['method'] = 'MANUAL'): BackgroundCheckView => ({
  id: 'check-1',
  method,
  startedAt: '2026-11-01T02:00:00Z',
  status,
})

const application = (overrides: Partial<ApplicationRecord> = {}): ApplicationRecord => ({
  id: 'va-1',
  sitterId: 'ivy',
  status: 'SUBMITTED',
  documents: ['hkid.pdf', 'address.pdf'],
  submittedAt: '2026-11-01T02:00:00Z',
  backgroundChecks: [],
  ...overrides,
})

describe('verification mock state rules', () => {
  it('only lets an admin start review for a submitted application', () => {
    expect(allowedApplicationActions(application(), admin)).toEqual(['START_REVIEW'])
    expect(allowedApplicationActions(application(), sitter)).toEqual([])
  })

  it('keeps review actions restricted to the claiming admin', () => {
    const underReview = application({ status: 'UNDER_REVIEW', claimedBy: 'sam' })

    expect(allowedApplicationActions(underReview, admin)).toContain('START_BACKGROUND_CHECK')
    expect(allowedApplicationActions(underReview, otherAdmin)).toEqual([])
  })

  it('requires a passed latest check before approval', () => {
    const underReview = application({ status: 'UNDER_REVIEW', claimedBy: 'sam' })
    expect(allowedApplicationActions(underReview, admin)).not.toContain('APPROVE')
    expect(allowedApplicationActions({ ...underReview, backgroundChecks: [check('PASSED')] }, admin))
      .toContain('APPROVE')
  })

  it('applies allowed transitions and reports invalid transitions explicitly', () => {
    const underReview = application({ status: 'UNDER_REVIEW', claimedBy: 'sam' })
    applyApplication(underReview, admin, 'REQUEST_REVISION')
    expect(underReview.status).toBe('REVISION_REQUESTED')

    expect(() => applyApplication(underReview, sitter, 'APPROVE' as VerificationAction))
      .toThrowError(ApiError)
  })

  it('allows the sitter to resubmit after a revision request', () => {
    const revision = application({ status: 'REVISION_REQUESTED' })
    applyApplication(revision, sitter, 'RESUBMIT')
    expect(revision.status).toBe('SUBMITTED')
  })
})
