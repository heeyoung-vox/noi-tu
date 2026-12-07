import { useEffect } from 'react'

export type Reason = 'NOT_IN_DICTIONARY' | 'WRONG_START' | 'ALREADY_PLAYED' | 'NOT_YOUR_TURN' | 'TOO_LATE' | 'GAME_OVER'

export type Rejection = { text: string; reason: Reason }

export const lastSyllable = (word: string | undefined) => word?.split(' ').at(-1)

export function rejectionText(rejection: Rejection, expected: string | undefined): string {
  const typed = `“${rejection.text}”`
  switch (rejection.reason) {
    case 'NOT_IN_DICTIONARY':
      return `${typed} không có trong từ điển.`
    case 'WRONG_START':
      return `${typed} phải bắt đầu bằng “${expected}”.`
    case 'ALREADY_PLAYED':
      return `${typed} đã được dùng trong ván này.`
    case 'NOT_YOUR_TURN':
      return 'Chưa đến lượt bạn.'
    case 'TOO_LATE':
      return 'Hết giờ rồi.'
    case 'GAME_OVER':
      return 'Ván đã kết thúc.'
  }
}

/**
 * Keeps the screen exactly as tall as the part of the page the player can see. On iPhone the on-screen keyboard
 * doesn't shrink `dvh` units, but it does shrink `visualViewport`, so the input stays above the keyboard.
 */
export function useVisibleHeight() {
  useEffect(() => {
    const viewport = window.visualViewport
    if (!viewport) return
    const update = () => {
      document.documentElement.style.setProperty('--app-height', `${viewport.height}px`)
      // iOS may scroll the page behind the keyboard; put it back so the header stays in view.
      window.scrollTo(0, 0)
    }
    update()
    viewport.addEventListener('resize', update)
    viewport.addEventListener('scroll', update)
    return () => {
      viewport.removeEventListener('resize', update)
      viewport.removeEventListener('scroll', update)
      document.documentElement.style.removeProperty('--app-height')
    }
  }, [])
}
