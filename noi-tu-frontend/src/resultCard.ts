const SIZE = 1080

export type ResultCardInput = {
  length: number
  /** e.g. 'Bạn thắng!' */
  resultLine: string
  modeLabel: string
  lastWord?: string
}

const FONT = '"Iowan Old Style", "Palatino Linotype", Palatino, Georgia, serif'

/** Breaks `text` into lines no wider than `maxWidth` using the current context font. A single over-long word is cut by characters. */
function wrap(ctx: CanvasRenderingContext2D, text: string, maxWidth: number): string[] {
  const lines: string[] = []
  let line = ''
  for (const word of text.split(/\s+/).filter(Boolean)) {
    const candidate = line ? `${line} ${word}` : word
    if (ctx.measureText(candidate).width <= maxWidth) {
      line = candidate
      continue
    }
    if (line) lines.push(line)
    let chunk = ''
    for (const char of word) {
      if (ctx.measureText(chunk + char).width > maxWidth && chunk) {
        lines.push(chunk)
        chunk = ''
      }
      chunk += char
    }
    line = chunk
  }
  if (line) lines.push(line)
  return lines
}

/** Draws the shareable 1080x1080 result image. Rejects if the canvas is unavailable. */
export async function renderResultCard(input: ResultCardInput): Promise<Blob> {
  const canvas = document.createElement('canvas')
  canvas.width = SIZE
  canvas.height = SIZE
  const ctx = canvas.getContext('2d')
  if (!ctx) throw new Error('canvas unavailable')

  const gradient = ctx.createLinearGradient(0, 0, SIZE, SIZE)
  gradient.addColorStop(0, '#c8412b')
  gradient.addColorStop(1, '#7d2616')
  ctx.fillStyle = gradient
  ctx.fillRect(0, 0, SIZE, SIZE)

  ctx.fillStyle = '#ffffff'
  ctx.textAlign = 'center'
  ctx.textBaseline = 'middle'

  ctx.font = `bold 130px ${FONT}`
  const headline = wrap(ctx, `Chuỗi ${input.length} từ!`, SIZE - 160)
  headline.forEach((line, i) => ctx.fillText(line, SIZE / 2, 250 + i * 150))

  ctx.font = `bold 84px ${FONT}`
  ctx.fillText(input.resultLine, SIZE / 2, 500)

  ctx.font = `48px ${FONT}`
  ctx.globalAlpha = 0.85
  ctx.fillText(input.modeLabel, SIZE / 2, 600)

  if (input.lastWord) {
    ctx.font = `56px ${FONT}`
    wrap(ctx, `Từ cuối: ${input.lastWord}`, SIZE - 200)
      .slice(0, 3)
      .forEach((line, i) => ctx.fillText(line, SIZE / 2, 700 + i * 70))
  }
  ctx.globalAlpha = 1

  ctx.font = `bold 72px ${FONT}`
  ctx.fillText('Nối Từ', SIZE / 2, 930)
  ctx.font = `38px ${FONT}`
  ctx.globalAlpha = 0.85
  ctx.fillText(window.location.origin, SIZE / 2, 1000)

  return new Promise((resolve, reject) => {
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('toBlob failed'))), 'image/png')
  })
}
