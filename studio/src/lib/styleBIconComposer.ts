import type { ThemeColors } from '@/types/schemas'

export const ICON_SIZE = 36

export const SQUIRCLE_BASE_URLS = {
  body: '/mod-assets/textures/gui/buttons/base/squircle_body.png',
  sheen: '/mod-assets/textures/gui/buttons/base/squircle_sheen.png',
  border: '/mod-assets/textures/gui/buttons/base/squircle_border.png',
} as const

export const BUILTIN_GLYPH_STEMS = [
  'ae2',
  'app_store',
  'calculator',
  'calendar',
  'cloud',
  'cobbledollars',
  'crafting',
  'fishnav',
  'gps',
  'heal',
  'notes',
  'patchouli',
  'pc',
  'pokedex',
  'pokeinfo',
  'pokenav',
  'refinedstorage',
  'rotom',
  'social',
  'structure_compass',
  'toms_storage',
  'trainer',
  'waystone',
  'wireless',
] as const

export interface StyleBPaletteInput {
  header_navy: string
  primary: string
  primary_hover: string
  text_secondary: string
}

export interface StyleBComputedPalette {
  body: [number, number, number, number]
  sheen: [number, number, number, number]
  border: [number, number, number, number]
  glyph: [number, number, number, number]
}

export type GlyphTintMode = 'theme_monochrome' | 'theme_multiply' | 'original'
export type BaseLayerMode = 'squircle' | 'custom' | 'none'

export interface ComposeIconOptions {
  colors: StyleBPaletteInput | ThemeColors
  hovered: boolean
  baseMode?: BaseLayerMode
  customBaseImage?: HTMLImageElement | null
  customHoverBaseImage?: HTMLImageElement | null
  tintCustomBase?: boolean
  glyphImage: HTMLImageElement | null
  glyphSize: number // 8..36 px
  offsetX: number // -10..10 px
  offsetY: number // -10..10 px
  tintMode: GlyphTintMode
  pixelated: boolean
}

function parseHexRgb(hex: string): [number, number, number] {
  const clean = hex.trim().replace(/^#/, '')
  const rgb = clean.length === 8 ? clean.slice(2) : clean.padEnd(6, '0').slice(0, 6)
  const r = parseInt(rgb.slice(0, 2), 16)
  const g = parseInt(rgb.slice(2, 4), 16)
  const b = parseInt(rgb.slice(4, 6), 16)
  return [Number.isFinite(r) ? r : 0, Number.isFinite(g) ? g : 0, Number.isFinite(b) ? b : 0]
}

function mixRgb(
  c1: [number, number, number],
  c2: [number, number, number],
  t: number
): [number, number, number] {
  const clamped = Math.max(0, Math.min(1, t))
  return [
    Math.round(c1[0] + (c2[0] - c1[0]) * clamped),
    Math.round(c1[1] + (c2[1] - c1[1]) * clamped),
    Math.round(c1[2] + (c2[2] - c1[2]) * clamped),
  ]
}

/**
 * Mirrors SmartphoneAppIconRenderer.computePalette() in Kotlin 1:1.
 */
export function computeStyleBPalette(
  colors: StyleBPaletteInput,
  hovered: boolean,
  alphaScale = 1
): StyleBComputedPalette {
  const navy = parseHexRgb(colors.header_navy)
  const primary = parseHexRgb(colors.primary)
  const primaryHover = parseHexRgb(colors.primary_hover)
  const textSecondary = parseHexRgb(colors.text_secondary)
  const white: [number, number, number] = [255, 255, 255]

  const bodyRgb = mixRgb(navy, primary, hovered ? 0.28 : 0.14)
  const bodyAlpha = Math.max(0, Math.min(255, Math.round((hovered ? 212 : 188) * alphaScale)))

  const sheenAlpha = Math.max(0, Math.min(255, Math.round((hovered ? 255 : 185) * alphaScale)))

  const borderRgb = hovered ? mixRgb(primaryHover, white, 0.5) : mixRgb(navy, primary, 0.55)
  const borderAlpha = Math.max(0, Math.min(255, Math.round(238 * alphaScale)))

  const glyphRgb = hovered ? white : mixRgb(textSecondary, white, 0.35)
  const glyphAlpha = Math.max(0, Math.min(255, Math.round(255 * alphaScale)))

  return {
    body: [bodyRgb[0], bodyRgb[1], bodyRgb[2], bodyAlpha],
    sheen: [255, 255, 255, sheenAlpha],
    border: [borderRgb[0], borderRgb[1], borderRgb[2], borderAlpha],
    glyph: [glyphRgb[0], glyphRgb[1], glyphRgb[2], glyphAlpha],
  }
}

const imageCache = new Map<string, Promise<HTMLImageElement>>()

export function loadImage(src: string): Promise<HTMLImageElement> {
  const cached = imageCache.get(src)
  if (cached) return cached

  const promise = new Promise<HTMLImageElement>((resolve, reject) => {
    const img = new Image()
    img.crossOrigin = 'anonymous'
    img.onload = () => resolve(img)
    img.onerror = () => {
      imageCache.delete(src)
      reject(new Error(`Failed to load image: ${src}`))
    }
    img.src = src
  })
  imageCache.set(src, promise)
  return promise
}

export async function loadSquircleBaseImages(): Promise<{
  body: HTMLImageElement
  sheen: HTMLImageElement
  border: HTMLImageElement
}> {
  const [body, sheen, border] = await Promise.all([
    loadImage(SQUIRCLE_BASE_URLS.body),
    loadImage(SQUIRCLE_BASE_URLS.sheen),
    loadImage(SQUIRCLE_BASE_URLS.border),
  ])
  return { body, sheen, border }
}

/**
 * Renders a tinted texture layer using exact per-pixel multiplication
 * matching Minecraft's blitk(red, green, blue, alpha) shader modulation.
 */
function createTintedLayer(
  img: HTMLImageElement,
  rgba: [number, number, number, number],
  width: number,
  height: number,
  mode: 'multiply' | 'monochrome' = 'multiply',
  pixelated = true
): HTMLCanvasElement {
  const off = document.createElement('canvas')
  off.width = width
  off.height = height
  const ctx = off.getContext('2d')!
  ctx.imageSmoothingEnabled = !pixelated
  ctx.drawImage(img, 0, 0, width, height)

  const imgData = ctx.getImageData(0, 0, width, height)
  const d = imgData.data
  const tr = rgba[0] / 255
  const tg = rgba[1] / 255
  const tb = rgba[2] / 255
  const ta = rgba[3] / 255

  if (mode === 'monochrome') {
    for (let i = 0; i < d.length; i += 4) {
      if (d[i + 3] === 0) continue
      d[i] = rgba[0]
      d[i + 1] = rgba[1]
      d[i + 2] = rgba[2]
      d[i + 3] = Math.round(d[i + 3] * ta)
    }
  } else {
    for (let i = 0; i < d.length; i += 4) {
      if (d[i + 3] === 0) continue
      d[i] = Math.round(d[i] * tr)
      d[i + 1] = Math.round(d[i + 1] * tg)
      d[i + 2] = Math.round(d[i + 2] * tb)
      d[i + 3] = Math.round(d[i + 3] * ta)
    }
  }

  ctx.putImageData(imgData, 0, 0)
  return off
}

/**
 * Renders a 36x36 app icon (official Style B squircle base, custom base, or no base + glyph)
 * into an HTMLCanvasElement.
 */
export async function composeStyleBIconCanvas(
  options: ComposeIconOptions
): Promise<HTMLCanvasElement> {
  const baseMode = options.baseMode ?? 'squircle'
  const palette = computeStyleBPalette(options.colors, options.hovered)

  const canvas = document.createElement('canvas')
  canvas.width = ICON_SIZE
  canvas.height = ICON_SIZE
  const ctx = canvas.getContext('2d')!
  ctx.clearRect(0, 0, ICON_SIZE, ICON_SIZE)
  ctx.imageSmoothingEnabled = false

  if (baseMode === 'squircle') {
    const { body, sheen, border } = await loadSquircleBaseImages()
    // 1. Squircle body
    ctx.drawImage(createTintedLayer(body, palette.body, ICON_SIZE, ICON_SIZE, 'multiply', true), 0, 0)
    // 2. Top sheen + inner rim
    ctx.drawImage(createTintedLayer(sheen, palette.sheen, ICON_SIZE, ICON_SIZE, 'multiply', true), 0, 0)
    // 3. 1px squircle border
    ctx.drawImage(createTintedLayer(border, palette.border, ICON_SIZE, ICON_SIZE, 'multiply', true), 0, 0)
  } else if (baseMode === 'custom') {
    const baseImg =
      options.hovered && options.customHoverBaseImage
        ? options.customHoverBaseImage
        : options.customBaseImage ?? null
    if (baseImg) {
      if (options.tintCustomBase) {
        ctx.drawImage(
          createTintedLayer(baseImg, palette.body, ICON_SIZE, ICON_SIZE, 'multiply', options.pixelated),
          0,
          0
        )
      } else {
        ctx.imageSmoothingEnabled = !options.pixelated
        ctx.drawImage(baseImg, 0, 0, ICON_SIZE, ICON_SIZE)
        ctx.imageSmoothingEnabled = false
      }
    }
  }

  // 4. User glyph
  if (options.glyphImage) {
    const img = options.glyphImage
    const targetBox = Math.max(8, Math.min(ICON_SIZE, Math.round(options.glyphSize)))
    const aspect = img.naturalWidth > 0 && img.naturalHeight > 0 ? img.naturalWidth / img.naturalHeight : 1
    let drawW = targetBox
    let drawH = targetBox
    if (aspect > 1) {
      drawH = Math.max(1, Math.round(targetBox / aspect))
    } else if (aspect < 1) {
      drawW = Math.max(1, Math.round(targetBox * aspect))
    }

    const dx = Math.round((ICON_SIZE - drawW) / 2) + Math.round(options.offsetX)
    const dy = Math.round((ICON_SIZE - drawH) / 2) + Math.round(options.offsetY)

    if (options.tintMode === 'original') {
      ctx.imageSmoothingEnabled = !options.pixelated
      ctx.drawImage(img, dx, dy, drawW, drawH)
      ctx.imageSmoothingEnabled = false
    } else {
      const glyphLayer = createTintedLayer(
        img,
        palette.glyph,
        drawW,
        drawH,
        options.tintMode === 'theme_monochrome' ? 'monochrome' : 'multiply',
        options.pixelated
      )
      ctx.drawImage(glyphLayer, dx, dy)
    }
  }

  return canvas
}

export async function canvasToPngFile(canvas: HTMLCanvasElement, filename: string): Promise<File> {
  const blob = await new Promise<Blob>((resolve, reject) => {
    canvas.toBlob((b) => {
      if (b) resolve(b)
      else reject(new Error('Failed to encode PNG'))
    }, 'image/png')
  })
  return new File([blob], filename, { type: 'image/png' })
}
