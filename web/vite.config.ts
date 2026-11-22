import react from '@vitejs/plugin-react'
import { defineConfig, type Plugin } from 'vite'
import { VitePWA } from 'vite-plugin-pwa'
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
          if (req.method !== 'POST' || !/^(library|brand|demo)\/[a-z0-9-]+\.(jpg|png|webp|json|wav)$/.test(path)) {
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
  plugins: [
    react(),
    devAssetSaver(),
    // Installable, and the app shell + picture library load with no connection,
    // so the on-device (Gemini Nano) path really works offline.
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['icons/*.png', 'brand/icon.jpg'],
      manifest: {
        name: 'WordLadder',
        short_name: 'WordLadder',
        description: 'Help finding words. Practice that remembers.',
        theme_color: '#1f6f5c',
        background_color: '#fbf8f3',
        display: 'standalone',
        start_url: '/',
        icons: [
          { src: '/icons/icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: '/icons/icon-512.png', sizes: '512x512', type: 'image/png' },
          { src: '/icons/icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
      },
      workbox: {
        globPatterns: ['**/*.{js,css,html,png}', 'library/index.json', 'library/tile-*.jpg', 'demo/deck.json'],
        navigateFallback: '/index.html',
        runtimeCaching: [
          {
            urlPattern: ({ url }) => url.pathname.startsWith('/library/') || url.pathname.startsWith('/demo/'),
            handler: 'CacheFirst',
            options: { cacheName: 'wl-library', expiration: { maxEntries: 400 } },
          },
          {
            urlPattern: ({ url }) => url.origin === 'https://fonts.googleapis.com' || url.origin === 'https://fonts.gstatic.com',
            handler: 'StaleWhileRevalidate',
            options: { cacheName: 'wl-fonts' },
          },
        ],
      },
    }),
  ],
})
