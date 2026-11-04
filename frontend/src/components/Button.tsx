import type { ButtonHTMLAttributes } from 'react'

type Variant = 'primary' | 'quiet' | 'inverse' | 'brand'

type Props = ButtonHTMLAttributes<HTMLButtonElement> & { variant?: Variant }

export function Button({ variant = 'primary', className = '', ...rest }: Props) {
  return <button className={`btn btn-${variant} ${className}`} {...rest} />
}
