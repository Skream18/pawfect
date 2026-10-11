type Ratio = '4/5' | '1/1' | '3/2' | '16/9' | 'auto'

type Props = {
  name?: string
  widths?: number[]
  alt: string
  ratio?: Ratio
  sizes?: string
  initial?: string
  priority?: boolean
  className?: string
}

const srcset = (name: string, widths: number[], ext: string) =>
  widths.map((w) => `/photos/${name}-${w}.${ext} ${w}w`).join(', ')

export function Photo({ name, widths = [640], alt, ratio = 'auto', sizes = '100vw', initial, priority, className = '' }: Props) {
  const style = ratio === 'auto' ? undefined : { aspectRatio: ratio }

  if (!name) {
    return (
      <div
        className={`photo photo-empty ${className}`}
        style={style}
        {...(alt ? { role: 'img', 'aria-label': alt } : { 'aria-hidden': true })}
      >
        <span aria-hidden="true">{initial}</span>
      </div>
    )
  }

  return (
    <picture className={`photo ${className}`} style={style}>
      <source type="image/avif" srcSet={srcset(name, widths, 'avif')} sizes={sizes} />
      <img
        src={`/photos/${name}-${widths[widths.length - 1]}.webp`}
        srcSet={srcset(name, widths, 'webp')}
        sizes={sizes}
        alt={alt}
        loading={priority ? 'eager' : 'lazy'}
        fetchPriority={priority ? 'high' : undefined}
        decoding="async"
      />
    </picture>
  )
}
