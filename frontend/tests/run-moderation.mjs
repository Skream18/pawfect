import { build } from 'vite'
import { spawnSync } from 'node:child_process'
import { fileURLToPath } from 'node:url'
const root = fileURLToPath(new URL('../', import.meta.url))
const outDir = fileURLToPath(new URL('../node_modules/.cache/moderation-tests/', import.meta.url))
for (const entry of ['moderation.test.ts','moderation-http.test.ts']) {
  await build({ root, configFile: false, logLevel: 'error', build: { ssr: `tests/${entry}`, outDir, emptyOutDir: false, minify: false } })
}
const result = spawnSync(process.execPath, ['--test', `${outDir}/moderation.test.js`, `${outDir}/moderation-http.test.js`], { stdio: 'inherit' })
process.exit(result.status ?? 1)
