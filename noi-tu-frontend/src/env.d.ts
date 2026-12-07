interface ImportMetaEnv {
  readonly VITE_API_URL?: string
  /** Public origin of the site, e.g. https://noitu.example.com. Used for og:image and og:url. */
  readonly VITE_SITE_URL?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
