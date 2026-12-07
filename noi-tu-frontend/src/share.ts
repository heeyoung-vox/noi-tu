import { trackEvent } from './api'
import { renderResultCard } from './resultCard'

/** Shares through the phone's share sheet, else copies to the clipboard, else shows a prompt. Resolves 'copied' only for a copy. */
export async function shareContent(content: { text: string; url?: string }): Promise<'shared' | 'copied' | 'prompted'> {
  if (typeof navigator.share === 'function') {
    try {
      await navigator.share({ title: 'Nối Từ', ...content })
    } catch {
      // The player closed the share sheet.
    }
    return 'shared'
  }
  const clipboardText = content.url ? content.url : content.text
  try {
    await navigator.clipboard.writeText(clipboardText)
    return 'copied'
  } catch {
    window.prompt('Sao chép nội dung này:', clipboardText)
    return 'prompted'
  }
}

const MODE_LABEL: Record<string, string> = {
  solo: 'Chơi với máy',
  daily: 'Thử thách hôm nay',
  room: 'Phòng chơi',
}

/** Shares a finished game's result (PNG card when the browser can share files, else text) and records the click. */
export async function shareResult(
  mode: string,
  length: number,
  details: { resultLine: string; lastWord?: string },
): Promise<'shared' | 'copied' | 'prompted'> {
  const text = `Chuỗi ${length} từ! 🔥 Chơi Nối Từ: ${window.location.origin}`
  let file: File | undefined
  try {
    const blob = await renderResultCard({ length, modeLabel: MODE_LABEL[mode] ?? mode, ...details })
    const candidate = new File([blob], 'noi-tu.png', { type: 'image/png' })
    if (navigator.canShare?.({ files: [candidate] })) file = candidate
  } catch {
    file = undefined
  }
  trackEvent('share_clicked', { mode, withImage: file !== undefined })
  if (file) {
    try {
      await navigator.share({ title: 'Nối Từ', text, files: [file] })
    } catch {
      // The player closed the share sheet.
    }
    return 'shared'
  }
  return shareContent({ text })
}
