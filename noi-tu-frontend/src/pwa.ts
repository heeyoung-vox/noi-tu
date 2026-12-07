// Captures the browser's install prompt so a button can trigger it later.
export interface BeforeInstallPromptEvent extends Event {
  prompt(): Promise<void>
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>
}

declare global {
  interface Window {
    __noituInstall?: BeforeInstallPromptEvent
  }
}

window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault()
  window.__noituInstall = e as BeforeInstallPromptEvent
  window.dispatchEvent(new Event('noitu:install-available'))
})
