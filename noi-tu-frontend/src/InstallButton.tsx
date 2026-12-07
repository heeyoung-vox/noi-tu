import { useEffect, useState } from 'react'
import { trackEvent } from './api'

const IOS_HINT_KEY = 'noitu.iosInstallHint.dismissed'

function isStandalone(): boolean {
  return (
    window.matchMedia('(display-mode: standalone)').matches ||
    (navigator as Navigator & { standalone?: boolean }).standalone === true
  )
}

function isIos(): boolean {
  return /iPhone|iPad|iPod/.test(navigator.userAgent)
}

/** A phone (not a tablet or a desktop). Android phones say "Mobile" in the user agent; tablets don't. */
function isPhone(): boolean {
  return /iPhone|iPod|Android.+Mobile|Mobile.+Android/.test(navigator.userAgent)
}

function hintDismissed(): boolean {
  try {
    return localStorage.getItem(IOS_HINT_KEY) === '1'
  } catch {
    return false
  }
}

export function InstallButton() {
  const [available, setAvailable] = useState(() => window.__noituInstall !== undefined)
  const [standalone] = useState(isStandalone)
  const [phone] = useState(isPhone)
  const [hintHidden, setHintHidden] = useState(hintDismissed)

  useEffect(() => {
    const onAvailable = () => setAvailable(true)
    window.addEventListener('noitu:install-available', onAvailable)
    return () => window.removeEventListener('noitu:install-available', onAvailable)
  }, [])

  if (standalone || !phone) return null

  if (available) {
    const install = async () => {
      const event = window.__noituInstall
      if (!event) return
      trackEvent('install_prompt_shown')
      await event.prompt()
      const { outcome } = await event.userChoice
      if (outcome === 'accepted') trackEvent('install_accepted')
      window.__noituInstall = undefined
      setAvailable(false)
    }
    return (
      <button type="button" className="install-button" onClick={() => void install()}>
        Cài đặt ứng dụng
      </button>
    )
  }

  if (isIos() && !hintHidden) {
    return (
      <p className="install-hint muted">
        Để cài đặt: bấm Chia sẻ rồi chọn "Thêm vào màn hình chính"{' '}
        <button
          type="button"
          className="link"
          onClick={() => {
            try {
              localStorage.setItem(IOS_HINT_KEY, '1')
            } catch {
              // Private mode: hide for this visit only.
            }
            setHintHidden(true)
          }}
        >
          Đóng
        </button>
      </p>
    )
  }

  return null
}
