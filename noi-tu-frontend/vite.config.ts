import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv, type Plugin } from 'vite'
import { VitePWA } from 'vite-plugin-pwa'

/** Makes og:image absolute when VITE_SITE_URL is set; otherwise keeps a relative image and drops og:url. */
function ogUrls(siteUrl: string | undefined): Plugin {
  const base = siteUrl?.replace(/\/+$/, '')
  return {
    name: 'noitu-og-urls',
    transformIndexHtml: {
      order: 'pre',
      handler: (html) =>
        base
          ? html.replaceAll('%VITE_SITE_URL%', base)
          : html.replace(/\s*<meta property="og:url"[^>]*>/, '').replaceAll('%VITE_SITE_URL%', ''),
    },
  }
}

// https://vite.dev/config/
export default defineConfig(({ mode }) => ({
  plugins: [
    ogUrls(loadEnv(mode, process.cwd(), 'VITE_').VITE_SITE_URL),
    react(),
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['icon.svg', 'apple-touch-icon.png'],
      manifest: {
        name: 'Nối Từ',
        short_name: 'Nối Từ',
        description: 'Trò chơi nối từ tiếng Việt trực tuyến',
        lang: 'vi',
        start_url: '/',
        scope: '/',
        display: 'standalone',
        orientation: 'portrait',
        theme_color: '#bd3a24',
        background_color: '#f6f1e7',
        icons: [
          { src: '/icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: '/icon-512.png', sizes: '512x512', type: 'image/png' },
          {
            src: '/icon-maskable-512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'maskable',
          },
        ],
      },
      workbox: {
        // Precache only the built app shell; no runtimeCaching, so API/WS/OAuth
        // requests (cross-origin to VITE_API_URL) are never intercepted or cached.
        globPatterns: ['**/*.{js,css,html,svg,png,webmanifest}'],
        navigateFallback: '/index.html',
        navigateFallbackDenylist: [/^\/oauth2/, /^\/login/, /^\/api/, /^\/ws/],
        cleanupOutdatedCaches: true,
        runtimeCaching: [],
      },
    }),
  ],
}))
