// One-time grade so every photo reads as shot by one person: -12% saturation, slight warm shift, blacks lifted to ~ink.
import sharp from 'sharp'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'

const srcDir = path.resolve(process.argv[2] ?? '../Samples')
const outDir = path.resolve(process.argv[3] ?? 'public/photos')

// pic 4.jpg is excluded: it carries a visible Stocksy watermark (unlicensed).
const photos = {
  'pic 5.jpg': 'hand-and-cat',
  'pic 1.jpg': 'sitter-sofa',
  'pic 3.jpg': 'lap-cat-dog',
  'pic 2.jpg': 'park-retriever',
  'main image.jpg': 'cat-dog-nose',
  'side screen.jpg': 'side-screen',
}

const INK = [28, 26, 23]
const WARM = [1.01, 1, 0.97]
const scale = INK.map((ink, i) => ((255 - ink) / 255) * WARM[i])

await mkdir(outDir, { recursive: true })

for (const [file, name] of Object.entries(photos)) {
  const input = sharp(path.join(srcDir, file)).rotate()
  const { width } = await input.metadata()
  const graded = input.modulate({ saturation: 0.88 }).linear(scale, INK)

  // Up to 2560px so a full-screen photo (the hero background) stays sharp on large and high-density screens.
  const largest = Math.min(width, 2560)
  const widths = [...new Set([640, 1280, 1920, largest].filter((w) => w <= largest))]

  for (const w of widths) {
    const base = path.join(outDir, `${name}-${w}`)
    const resized = graded.clone().resize({ width: w, withoutEnlargement: true })
    await resized.clone().avif({ quality: 58 }).toFile(`${base}.avif`)
    await resized.clone().webp({ quality: 80 }).toFile(`${base}.webp`)
  }
  console.log(`${file} -> ${name} (source ${width}px)`)
}
