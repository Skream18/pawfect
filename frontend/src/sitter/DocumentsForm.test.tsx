import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { DocumentsForm } from './DocumentsForm'

const file = (name: string, type: string, size = 1) => new File([new Uint8Array(size)], name, { type })

describe('DocumentsForm', () => {
  it('requires both document kinds for an initial submission', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn().mockResolvedValue(undefined)
    render(<DocumentsForm mode="submit" onSubmit={onSubmit} />)

    await user.upload(screen.getByLabelText(/Photo ID/), file('id.pdf', 'application/pdf'))
    expect(screen.getByRole('button', { name: 'Submit documents' })).toBeDisabled()

    await user.upload(
      screen.getByLabelText(/Proof of address/),
      file('address.png', 'image/png'),
    )
    expect(screen.getByRole('button', { name: 'Submit documents' })).toBeEnabled()
    await user.click(screen.getByRole('button', { name: 'Submit documents' }))
    expect(onSubmit).toHaveBeenCalledWith({
      governmentId: expect.any(File),
      proofOfAddress: expect.any(File),
    })
  })

  it('rejects unsupported and oversized files without submitting', async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined)
    render(<DocumentsForm mode="resubmit" onSubmit={onSubmit} />)

    fireEvent.change(screen.getByLabelText(/Photo ID/), { target: { files: [file('notes.txt', 'text/plain')] } })
    expect(screen.getByText('Upload a PDF, JPG or PNG file.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Resubmit documents' })).toBeDisabled()

    fireEvent.change(screen.getByLabelText(/Photo ID/), {
      target: { files: [file('large.pdf', 'application/pdf', 2 * 1024 * 1024 + 1)] },
    })
    expect(screen.getByText('That file is over 2 MB. Upload a smaller scan or a lower-resolution photo.')).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })
})
