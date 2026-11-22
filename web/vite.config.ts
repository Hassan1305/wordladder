import react from '@vitejs/plugin-react'
import { defineConfig, type Plugin } from 'vite'
import { mkdir, writeFile } from 'node:fs/promises'
import { dirname, resolve } from 'node:path'

/**
 * Dev-server only: lets the /?library generator page save generated pictures
 * into public/library and public/brand so they ship as static files.
 * Never part of a production build.
 */
function devAssetSaver(): Plugin {
  const publicDir = resolve(__dirname, 'public')
  return {
    name: 'dev-asset-saver',
    apply: 'serve',
    configureServer(server) {
      server.middlewares.use('/__dev/save', async (req, res) => {
        try {
          const path = new URL(req.url ?? '', 'http://x').searchParams.get('path') ?? ''
          if (req.method !== 'POST' || !/^(library|brand)\/[a-z0-9-]+\.(jpg|png|webp|json|wav)$/.test(path)) {
            res.statusCode = 400
            return res.end('bad request')
          }
          const chunks: Buffer[] = []
          for await (const c of req) chunks.push(c as Buffer)
          const target = resolve(publicDir, path)
          await mkdir(dirname(target), { recursive: true })
          await writeFile(target, Buffer.concat(chunks))
          res.end('ok')
        } catch (e) {
          res.statusCode = 500
          res.end(String(e))
        }
      })
    },
  }
}

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), devAssetSaver()],
})
