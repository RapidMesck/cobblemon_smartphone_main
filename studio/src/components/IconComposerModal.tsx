import { useEffect, useMemo, useRef, useState } from 'react'
import {
  Check,
  Download,
  Grid,
  Layers,
  Palette,
  RotateCcw,
  Sparkles,
  Upload,
  X,
} from 'lucide-react'
import {
  DARK_THEME_COLORS,
  DEFAULT_THEME_COLORS,
  ROTOM_THEME_COLORS,
  type StudioTheme,
  type ThemeColors,
} from '@/types/schemas'
import {
  BUILTIN_GLYPH_STEMS,
  ICON_SIZE,
  canvasToPngFile,
  composeStyleBIconCanvas,
  loadImage,
  type BaseLayerMode,
  type GlyphTintMode,
  type StyleBPaletteInput,
} from '@/lib/styleBIconComposer'
import { SMARTPHONE_COLORS, slugify, triggerDownload } from '@/lib/utils'

export interface IconComposerModalProps {
  open: boolean
  title: string
  filenameSlug: string
  initialColors?: StyleBPaletteInput | ThemeColors
  initialThemeLabel?: string
  initialGlyphUrl?: string
  projectThemes?: StudioTheme[]
  onClose: () => void
  onApply: (normalFile: File, hoverFile: File) => Promise<void> | void
}

function toPaletteInput(colors: StyleBPaletteInput | ThemeColors): StyleBPaletteInput {
  return {
    header_navy: colors.header_navy,
    primary: colors.primary,
    primary_hover: colors.primary_hover,
    text_secondary: colors.text_secondary,
  }
}

export function IconComposerModal({
  open,
  title,
  filenameSlug,
  initialColors,
  initialThemeLabel,
  initialGlyphUrl,
  projectThemes = [],
  onClose,
  onApply,
}: IconComposerModalProps) {
  const [palette, setPalette] = useState<StyleBPaletteInput>(() =>
    toPaletteInput(initialColors ?? DEFAULT_THEME_COLORS)
  )
  const [activePresetLabel, setActivePresetLabel] = useState<string>(
    initialThemeLabel ?? 'Default'
  )
  const [glyphSrc, setGlyphSrc] = useState<string | null>(initialGlyphUrl ?? null)
  const [glyphName, setGlyphName] = useState<string>(
    initialGlyphUrl ? initialGlyphUrl.split('/').pop() ?? 'glyph.png' : ''
  )
  const [glyphImage, setGlyphImage] = useState<HTMLImageElement | null>(null)
  const [glyphSize, setGlyphSize] = useState<number>(36)
  const [offsetX, setOffsetX] = useState<number>(0)
  const [offsetY, setOffsetY] = useState<number>(0)
  const [tintMode, setTintMode] = useState<GlyphTintMode>('theme_monochrome')
  const [pixelated, setPixelated] = useState<boolean>(true)
  const [baseMode, setBaseMode] = useState<BaseLayerMode>('squircle')
  const [customBaseSrc, setCustomBaseSrc] = useState<string | null>(null)
  const [customBaseName, setCustomBaseName] = useState<string>('')
  const [customBaseImage, setCustomBaseImage] = useState<HTMLImageElement | null>(null)
  const [customHoverBaseSrc, setCustomHoverBaseSrc] = useState<string | null>(null)
  const [customHoverBaseName, setCustomHoverBaseName] = useState<string>('')
  const [customHoverBaseImage, setCustomHoverBaseImage] = useState<HTMLImageElement | null>(null)
  const [tintCustomBase, setTintCustomBase] = useState<boolean>(false)
  const [showBuiltinGlyphs, setShowBuiltinGlyphs] = useState<boolean>(false)
  const [hoverInteractive, setHoverInteractive] = useState<boolean>(false)
  const [isDragging, setIsDragging] = useState<boolean>(false)
  const [applying, setApplying] = useState<boolean>(false)

  const [normalDataUrl, setNormalDataUrl] = useState<string>('')
  const [hoverDataUrl, setHoverDataUrl] = useState<string>('')
  const normalCanvasRef = useRef<HTMLCanvasElement | null>(null)
  const hoverCanvasRef = useRef<HTMLCanvasElement | null>(null)

  // Reset state whenever modal opens with new props
  useEffect(() => {
    if (!open) return
    setPalette(toPaletteInput(initialColors ?? DEFAULT_THEME_COLORS))
    setActivePresetLabel(initialThemeLabel ?? 'Default')
    setGlyphSrc(initialGlyphUrl ?? null)
    setGlyphName(initialGlyphUrl ? initialGlyphUrl.split('/').pop() ?? 'glyph.png' : '')
    setGlyphSize(36)
    setOffsetX(0)
    setOffsetY(0)
    setTintMode('theme_monochrome')
    setPixelated(true)
    setBaseMode('squircle')
    setCustomBaseSrc(null)
    setCustomBaseName('')
    setCustomHoverBaseSrc(null)
    setCustomHoverBaseName('')
    setTintCustomBase(false)
    setShowBuiltinGlyphs(false)
  }, [open, initialColors, initialThemeLabel, initialGlyphUrl])

  // Load glyph HTMLImageElement whenever glyphSrc changes
  useEffect(() => {
    if (!open || !glyphSrc) {
      setGlyphImage(null)
      return
    }
    let cancelled = false
    loadImage(glyphSrc)
      .then((img) => {
        if (!cancelled) setGlyphImage(img)
      })
      .catch(() => {
        if (!cancelled) setGlyphImage(null)
      })
    return () => {
      cancelled = true
    }
  }, [open, glyphSrc])

  // Load custom base images
  useEffect(() => {
    if (!open || !customBaseSrc) {
      setCustomBaseImage(null)
      return
    }
    let cancelled = false
    loadImage(customBaseSrc)
      .then((img) => {
        if (!cancelled) setCustomBaseImage(img)
      })
      .catch(() => {
        if (!cancelled) setCustomBaseImage(null)
      })
    return () => {
      cancelled = true
    }
  }, [open, customBaseSrc])

  useEffect(() => {
    if (!open || !customHoverBaseSrc) {
      setCustomHoverBaseImage(null)
      return
    }
    let cancelled = false
    loadImage(customHoverBaseSrc)
      .then((img) => {
        if (!cancelled) setCustomHoverBaseImage(img)
      })
      .catch(() => {
        if (!cancelled) setCustomHoverBaseImage(null)
      })
    return () => {
      cancelled = true
    }
  }, [open, customHoverBaseSrc])

  // Re-compose 36x36 Normal & Hover previews whenever any option changes
  useEffect(() => {
    if (!open) return
    let cancelled = false
    Promise.all([
      composeStyleBIconCanvas({
        colors: palette,
        hovered: false,
        baseMode,
        customBaseImage,
        customHoverBaseImage,
        tintCustomBase,
        glyphImage,
        glyphSize,
        offsetX,
        offsetY,
        tintMode,
        pixelated,
      }),
      composeStyleBIconCanvas({
        colors: palette,
        hovered: true,
        baseMode,
        customBaseImage,
        customHoverBaseImage,
        tintCustomBase,
        glyphImage,
        glyphSize,
        offsetX,
        offsetY,
        tintMode,
        pixelated,
      }),
    ])
      .then(([normalCanvas, hoverCanvas]) => {
        if (cancelled) return
        normalCanvasRef.current = normalCanvas
        hoverCanvasRef.current = hoverCanvas
        setNormalDataUrl(normalCanvas.toDataURL('image/png'))
        setHoverDataUrl(hoverCanvas.toDataURL('image/png'))
      })
      .catch(() => {
        // Ignore transient image load errors
      })
    return () => {
      cancelled = true
    }
  }, [
    open,
    palette,
    baseMode,
    customBaseImage,
    customHoverBaseImage,
    tintCustomBase,
    glyphImage,
    glyphSize,
    offsetX,
    offsetY,
    tintMode,
    pixelated,
  ])

  const cleanSlug = useMemo(() => slugify(filenameSlug || 'custom_app'), [filenameSlug])

  if (!open) return null

  const handleGlyphFile = (file: File | undefined) => {
    if (!file) return
    const reader = new FileReader()
    reader.onload = () => {
      const dataUrl = String(reader.result)
      setGlyphSrc(dataUrl)
      setGlyphName(file.name)
      const probe = new Image()
      probe.onload = () => {
        // Built-in 36x36 glyphs already include squircle margins; other sizes fit nicely at 22px
        if (probe.naturalWidth === ICON_SIZE && probe.naturalHeight === ICON_SIZE) {
          setGlyphSize(ICON_SIZE)
        } else {
          setGlyphSize(22)
        }
        setOffsetX(0)
        setOffsetY(0)
      }
      probe.src = dataUrl
    }
    reader.readAsDataURL(file)
  }

  const handleBaseFile = (file: File | undefined, slot: 'normal' | 'hover') => {
    if (!file) return
    const reader = new FileReader()
    reader.onload = () => {
      const dataUrl = String(reader.result)
      setBaseMode('custom')
      if (slot === 'normal') {
        setCustomBaseSrc(dataUrl)
        setCustomBaseName(file.name)
      } else {
        setCustomHoverBaseSrc(dataUrl)
        setCustomHoverBaseName(file.name)
      }
    }
    reader.readAsDataURL(file)
  }

  const handleSelectBuiltinColor = async (colorId: string, label: string) => {
    try {
      const res = await fetch(`/mod-assets/themes/${colorId}.json`)
      if (!res.ok) return
      const parsed = await res.json()
      if (parsed?.colors) {
        setPalette(
          toPaletteInput({
            ...DEFAULT_THEME_COLORS,
            ...parsed.colors,
          })
        )
        setActivePresetLabel(label)
      }
    } catch {
      // Ignore fetch failure
    }
  }

  const handleApply = async () => {
    if (!normalCanvasRef.current || !hoverCanvasRef.current) return
    setApplying(true)
    try {
      const [normalFile, hoverFile] = await Promise.all([
        canvasToPngFile(normalCanvasRef.current, `${cleanSlug}.png`),
        canvasToPngFile(hoverCanvasRef.current, `${cleanSlug}_hover.png`),
      ])
      await onApply(normalFile, hoverFile)
      onClose()
    } finally {
      setApplying(false)
    }
  }

  const handleDownloadBoth = async () => {
    if (!normalCanvasRef.current || !hoverCanvasRef.current) return
    const [normalFile, hoverFile] = await Promise.all([
      canvasToPngFile(normalCanvasRef.current, `${cleanSlug}.png`),
      canvasToPngFile(hoverCanvasRef.current, `${cleanSlug}_hover.png`),
    ])
    triggerDownload(normalFile, `${cleanSlug}.png`)
    setTimeout(() => triggerDownload(hoverFile, `${cleanSlug}_hover.png`), 180)
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm"
      onClick={onClose}
    >
      <div
        className="flex max-h-[90vh] w-full max-w-4xl flex-col overflow-hidden rounded-2xl border border-zinc-800 bg-zinc-950 text-zinc-100 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-center justify-between border-b border-zinc-800 px-5 py-3.5">
          <div className="flex items-center gap-2.5">
            <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-amber-500/15 text-amber-300">
              <Sparkles className="h-4 w-4" />
            </div>
            <div>
              <h2 className="text-sm font-semibold text-zinc-100">{title}</h2>
              <p className="text-[11px] text-zinc-400">
                Place your glyph onto the official 36×36 Style B squircle base to generate Normal &amp; Hover PNGs.
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="rounded-lg p-1.5 text-zinc-400 hover:bg-zinc-900 hover:text-zinc-100"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Body */}
        <div className="grid min-h-0 flex-1 grid-cols-1 overflow-auto md:grid-cols-[320px_1fr]">
          {/* Left: Live Preview & Glyph Source */}
          <div className="flex flex-col gap-4 border-b border-zinc-800 bg-zinc-950 p-5 md:border-r md:border-b-0">
            {/* Live Preview Cards */}
            <div className="space-y-3 rounded-xl border border-zinc-800 bg-zinc-900/60 p-4">
              <div className="flex items-center justify-between text-[11px]">
                <span className="font-semibold uppercase tracking-wider text-zinc-400">
                  Live 36×36 Preview
                </span>
                <span className="rounded bg-zinc-800 px-2 py-0.5 font-mono text-[10px] text-zinc-300">
                  {activePresetLabel}
                </span>
              </div>

              {/* Interactive Hover Test */}
              <div className="flex flex-col items-center gap-2 rounded-xl border border-zinc-800/80 bg-[linear-gradient(45deg,#18181b_25%,#27272a_25%,#27272a_50%,#18181b_50%,#18181b_75%,#27272a_75%,#27272a_100%)] [background-size:16px_16px] py-4">
                <button
                  type="button"
                  onMouseEnter={() => setHoverInteractive(true)}
                  onMouseLeave={() => setHoverInteractive(false)}
                  className="transition hover:scale-105"
                  title="Hover to test Normal → Hover state"
                >
                  {(hoverInteractive ? hoverDataUrl : normalDataUrl) && (
                    <img
                      src={hoverInteractive ? hoverDataUrl : normalDataUrl}
                      alt="Interactive preview"
                      className="pixelated h-28 w-28"
                    />
                  )}
                </button>
                <span className="rounded-full bg-zinc-950/85 px-2.5 py-0.5 text-[10px] text-zinc-300">
                  {hoverInteractive ? 'Hover state (3×)' : 'Hover icon to test (3×)'}
                </span>
              </div>

              {/* Side-by-side Normal & Hover at 2× and 1× */}
              <div className="grid grid-cols-2 gap-2.5">
                <div className="flex flex-col items-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-950/80 p-2.5">
                  <div className="flex items-end gap-2">
                    {normalDataUrl && (
                      <>
                        <img src={normalDataUrl} alt="Normal 2x" className="pixelated h-14 w-14" />
                        <img src={normalDataUrl} alt="Normal 1x" className="pixelated h-9 w-9" />
                      </>
                    )}
                  </div>
                  <span className="font-mono text-[10px] text-zinc-400">Normal</span>
                </div>
                <div className="flex flex-col items-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-950/80 p-2.5">
                  <div className="flex items-end gap-2">
                    {hoverDataUrl && (
                      <>
                        <img src={hoverDataUrl} alt="Hover 2x" className="pixelated h-14 w-14" />
                        <img src={hoverDataUrl} alt="Hover 1x" className="pixelated h-9 w-9" />
                      </>
                    )}
                  </div>
                  <span className="font-mono text-[10px] text-amber-300">Hover</span>
                </div>
              </div>
            </div>

            {/* Glyph Upload Dropzone */}
            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-[11px] font-semibold uppercase tracking-wider text-zinc-400">
                  1. Glyph Image
                </span>
                {glyphSrc && (
                  <button
                    type="button"
                    onClick={() => {
                      setGlyphSrc(null)
                      setGlyphName('')
                    }}
                    className="text-[10px] text-zinc-400 hover:text-red-400"
                  >
                    Clear glyph
                  </button>
                )}
              </div>

              <label
                onDragOver={(e) => {
                  e.preventDefault()
                  setIsDragging(true)
                }}
                onDragLeave={() => setIsDragging(false)}
                onDrop={(e) => {
                  e.preventDefault()
                  setIsDragging(false)
                  handleGlyphFile(e.dataTransfer.files?.[0])
                }}
                className={`flex cursor-pointer flex-col items-center justify-center gap-1.5 rounded-xl border border-dashed px-3 py-4 text-center transition ${
                  isDragging
                    ? 'border-amber-400 bg-amber-500/10 text-amber-200'
                    : 'border-zinc-700 bg-zinc-900/50 text-zinc-300 hover:border-amber-400/70 hover:bg-zinc-900'
                }`}
              >
                <Upload className="h-4 w-4 text-amber-300" />
                <div className="text-xs font-medium">
                  {glyphName ? glyphName : 'Upload Glyph PNG / SVG'}
                </div>
                <div className="text-[10px] text-zinc-500">
                  Transparent background recommended (36×36 or any square icon)
                </div>
                <input
                  type="file"
                  accept="image/png,image/svg+xml,image/webp"
                  onChange={(e) => {
                    handleGlyphFile(e.target.files?.[0])
                    e.target.value = ''
                  }}
                  className="hidden"
                />
              </label>

              {/* Built-in Glyph Picker Toggle */}
              <button
                type="button"
                onClick={() => setShowBuiltinGlyphs((v) => !v)}
                className="flex w-full items-center justify-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-900/70 py-1.5 text-[11px] text-zinc-300 hover:bg-zinc-800"
              >
                <Grid className="h-3.5 w-3.5" />
                {showBuiltinGlyphs ? 'Hide Built-in Mod Glyphs' : `Or Pick a Built-in Glyph (${BUILTIN_GLYPH_STEMS.length})`}
              </button>

              {showBuiltinGlyphs && (
                <div className="grid max-h-36 grid-cols-6 gap-1.5 overflow-auto rounded-xl border border-zinc-800 bg-zinc-900/60 p-2">
                  {BUILTIN_GLYPH_STEMS.map((stem) => {
                    const url = `/mod-assets/textures/gui/buttons/glyphs/${stem}.png`
                    const selected = glyphSrc === url
                    return (
                      <button
                        key={stem}
                        type="button"
                        title={stem}
                        onClick={() => {
                          setGlyphSrc(url)
                          setGlyphName(`${stem}.png`)
                          setGlyphSize(ICON_SIZE)
                          setOffsetX(0)
                          setOffsetY(0)
                        }}
                        className={`flex items-center justify-center rounded-lg border p-1 transition ${
                          selected
                            ? 'border-amber-400 bg-amber-500/20'
                            : 'border-zinc-800 bg-zinc-950 hover:border-zinc-600'
                        }`}
                      >
                        <img src={url} alt={stem} className="pixelated h-7 w-7" />
                      </button>
                    )
                  })}
                </div>
              )}
            </div>
          </div>

          {/* Right: Glyph Adjustments & Base Theme Palette */}
          <div className="space-y-5 overflow-auto p-5 text-xs">
            {/* Glyph Controls */}
            <div className="space-y-3 rounded-xl border border-zinc-800 bg-zinc-900/40 p-4">
              <div className="flex items-center justify-between">
                <span className="text-[11px] font-semibold uppercase tracking-wider text-zinc-400">
                  2. Glyph Placement &amp; Tinting
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setGlyphSize(
                      glyphImage &&
                        glyphImage.naturalWidth === ICON_SIZE &&
                        glyphImage.naturalHeight === ICON_SIZE
                        ? ICON_SIZE
                        : 22
                    )
                    setOffsetX(0)
                    setOffsetY(0)
                  }}
                  className="flex items-center gap-1 text-[10px] text-zinc-400 hover:text-zinc-200"
                >
                  <RotateCcw className="h-3 w-3" /> Reset
                </button>
              </div>

              {/* Tint Mode */}
              <div className="grid grid-cols-3 gap-1.5">
                {(
                  [
                    {
                      id: 'theme_monochrome',
                      label: 'Theme Glyph',
                      hint: 'Tint silhouette with theme (white on hover)',
                    },
                    {
                      id: 'theme_multiply',
                      label: 'Shaded Tint',
                      hint: 'Multiply grayscale shading by theme tint',
                    },
                    {
                      id: 'original',
                      label: 'Original Color',
                      hint: 'Keep glyph colors untouched on squircle base',
                    },
                  ] as const
                ).map((mode) => (
                  <button
                    key={mode.id}
                    type="button"
                    title={mode.hint}
                    onClick={() => setTintMode(mode.id)}
                    className={`rounded-lg border px-2 py-1.5 text-[11px] font-medium transition ${
                      tintMode === mode.id
                        ? 'border-amber-400/60 bg-amber-500/15 text-amber-200'
                        : 'border-zinc-800 bg-zinc-950 text-zinc-400 hover:text-zinc-200'
                    }`}
                  >
                    {mode.label}
                  </button>
                ))}
              </div>

              {/* Size Slider */}
              <div className="space-y-1">
                <div className="flex items-center justify-between text-[11px]">
                  <span className="text-zinc-400">Glyph Size</span>
                  <div className="flex items-center gap-1.5">
                    {[20, 24, 36].map((preset) => (
                      <button
                        key={preset}
                        type="button"
                        onClick={() => setGlyphSize(preset)}
                        className={`rounded px-1.5 py-0.5 font-mono text-[10px] ${
                          glyphSize === preset
                            ? 'bg-amber-500/20 text-amber-300'
                            : 'bg-zinc-800 text-zinc-400 hover:text-zinc-200'
                        }`}
                      >
                        {preset}px
                      </button>
                    ))}
                    <span className="w-9 text-right font-mono text-zinc-200">{glyphSize}px</span>
                  </div>
                </div>
                <input
                  type="range"
                  min={10}
                  max={36}
                  value={glyphSize}
                  onChange={(e) => setGlyphSize(Number(e.target.value))}
                  className="w-full accent-amber-400"
                />
              </div>

              {/* Offset X / Y */}
              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <div className="flex justify-between text-[11px] text-zinc-400">
                    <span>Offset X</span>
                    <span className="font-mono text-zinc-200">{offsetX}px</span>
                  </div>
                  <input
                    type="range"
                    min={-8}
                    max={8}
                    value={offsetX}
                    onChange={(e) => setOffsetX(Number(e.target.value))}
                    className="w-full accent-amber-400"
                  />
                </div>
                <div className="space-y-1">
                  <div className="flex justify-between text-[11px] text-zinc-400">
                    <span>Offset Y</span>
                    <span className="font-mono text-zinc-200">{offsetY}px</span>
                  </div>
                  <input
                    type="range"
                    min={-8}
                    max={8}
                    value={offsetY}
                    onChange={(e) => setOffsetY(Number(e.target.value))}
                    className="w-full accent-amber-400"
                  />
                </div>
              </div>

              {/* Pixelated Toggle */}
              <label className="flex cursor-pointer items-center justify-between rounded-lg border border-zinc-800/80 bg-zinc-950/60 px-3 py-2 text-[11px]">
                <span className="text-zinc-300">Crisp Pixel Art Scaling (Nearest-Neighbor)</span>
                <input
                  type="checkbox"
                  checked={pixelated}
                  onChange={(e) => setPixelated(e.target.checked)}
                  className="accent-amber-400"
                />
              </label>
            </div>

            {/* Icon Base Layer Selector */}
            <div className="space-y-3 rounded-xl border border-zinc-800 bg-zinc-900/40 p-4">
              <div className="flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wider text-zinc-400">
                <Layers className="h-3.5 w-3.5" />
                3. Icon Base
              </div>

              <div className="grid grid-cols-3 gap-1.5">
                {(
                  [
                    { id: 'squircle', label: 'Official Squircle' },
                    { id: 'custom', label: 'Custom Base' },
                    { id: 'none', label: 'No Base' },
                  ] as const
                ).map((mode) => (
                  <button
                    key={mode.id}
                    type="button"
                    onClick={() => setBaseMode(mode.id)}
                    className={`rounded-lg border px-2 py-1.5 text-[11px] font-medium transition ${
                      baseMode === mode.id
                        ? 'border-amber-400/60 bg-amber-500/15 text-amber-200'
                        : 'border-zinc-800 bg-zinc-950 text-zinc-400 hover:text-zinc-200'
                    }`}
                  >
                    {mode.label}
                  </button>
                ))}
              </div>

              {baseMode === 'custom' && (
                <div className="space-y-2.5 pt-1">
                  <div className="grid grid-cols-2 gap-2">
                    <div className="space-y-1">
                      <div className="flex items-center justify-between text-[10px] text-zinc-400">
                        <span>Base PNG (36×36)</span>
                        {customBaseSrc && (
                          <button
                            type="button"
                            onClick={() => {
                              setCustomBaseSrc(null)
                              setCustomBaseName('')
                            }}
                            className="text-zinc-500 hover:text-red-400"
                          >
                            Clear
                          </button>
                        )}
                      </div>
                      <label className="flex cursor-pointer items-center gap-2 rounded-lg border border-dashed border-zinc-700 bg-zinc-950 px-2.5 py-2 text-[11px] text-zinc-300 hover:border-amber-400">
                        {customBaseSrc ? (
                          <img src={customBaseSrc} alt="Custom base" className="pixelated h-6 w-6 shrink-0" />
                        ) : (
                          <Upload className="h-3.5 w-3.5 shrink-0 text-amber-300" />
                        )}
                        <span className="truncate">{customBaseName || 'Upload Base'}</span>
                        <input
                          type="file"
                          accept="image/png,image/webp,image/svg+xml"
                          onChange={(e) => {
                            handleBaseFile(e.target.files?.[0], 'normal')
                            e.target.value = ''
                          }}
                          className="hidden"
                        />
                      </label>
                    </div>

                    <div className="space-y-1">
                      <div className="flex items-center justify-between text-[10px] text-zinc-400">
                        <span>Hover Base (optional)</span>
                        {customHoverBaseSrc && (
                          <button
                            type="button"
                            onClick={() => {
                              setCustomHoverBaseSrc(null)
                              setCustomHoverBaseName('')
                            }}
                            className="text-zinc-500 hover:text-red-400"
                          >
                            Clear
                          </button>
                        )}
                      </div>
                      <label className="flex cursor-pointer items-center gap-2 rounded-lg border border-dashed border-zinc-700 bg-zinc-950 px-2.5 py-2 text-[11px] text-zinc-300 hover:border-amber-400">
                        {customHoverBaseSrc ? (
                          <img
                            src={customHoverBaseSrc}
                            alt="Custom hover base"
                            className="pixelated h-6 w-6 shrink-0"
                          />
                        ) : (
                          <Upload className="h-3.5 w-3.5 shrink-0 text-zinc-500" />
                        )}
                        <span className="truncate">{customHoverBaseName || 'Same as Normal'}</span>
                        <input
                          type="file"
                          accept="image/png,image/webp,image/svg+xml"
                          onChange={(e) => {
                            handleBaseFile(e.target.files?.[0], 'hover')
                            e.target.value = ''
                          }}
                          className="hidden"
                        />
                      </label>
                    </div>
                  </div>

                  <label className="flex cursor-pointer items-center justify-between rounded-lg border border-zinc-800/80 bg-zinc-950/60 px-3 py-2 text-[11px]">
                    <span className="text-zinc-300">Tint custom base with theme colors</span>
                    <input
                      type="checkbox"
                      checked={tintCustomBase}
                      onChange={(e) => setTintCustomBase(e.target.checked)}
                      className="accent-amber-400"
                    />
                  </label>
                </div>
              )}

              {baseMode === 'none' && (
                <p className="text-[11px] text-zinc-500">
                  Exports a transparent 36×36 PNG with only the positioned and tinted glyph.
                </p>
              )}
            </div>

            {/* Theme Palette Colors */}
            {(baseMode === 'squircle' || tintCustomBase || tintMode !== 'original') && (
              <div className="space-y-3 rounded-xl border border-zinc-800 bg-zinc-900/40 p-4">
                <div className="flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wider text-zinc-400">
                  <Palette className="h-3.5 w-3.5" />
                  4. Theme Colors
                </div>

              {/* Project Themes */}
              {projectThemes.length > 0 && (
                <div className="space-y-1.5">
                  <div className="text-[10px] text-zinc-500">Project Themes</div>
                  <div className="flex flex-wrap gap-1.5">
                    {projectThemes.map((t) => (
                      <button
                        key={t.uid}
                        type="button"
                        onClick={() => {
                          setPalette(toPaletteInput(t.colors))
                          setActivePresetLabel(t.name)
                        }}
                        className="flex items-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-950 px-2.5 py-1 text-[11px] text-zinc-200 hover:border-amber-400/60"
                      >
                        <span
                          className="h-2.5 w-2.5 rounded-full ring-1 ring-white/20"
                          style={{ background: t.colors.primary }}
                        />
                        {t.name}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {/* Core Presets */}
              <div className="space-y-1.5">
                <div className="text-[10px] text-zinc-500">Core Presets</div>
                <div className="grid grid-cols-3 gap-1.5">
                  {[
                    { label: 'Default', colors: DEFAULT_THEME_COLORS },
                    { label: 'Dark', colors: DARK_THEME_COLORS },
                    { label: 'Rotom', colors: ROTOM_THEME_COLORS },
                  ].map((p) => (
                    <button
                      key={p.label}
                      type="button"
                      onClick={() => {
                        setPalette(toPaletteInput(p.colors))
                        setActivePresetLabel(p.label)
                      }}
                      className="flex items-center justify-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-950 py-1.5 text-[11px] text-zinc-200 hover:border-amber-400/60"
                    >
                      <span
                        className="h-2.5 w-2.5 rounded-full"
                        style={{ background: p.colors.primary }}
                      />
                      {p.label}
                    </button>
                  ))}
                </div>
              </div>

              {/* 16 Built-in Mod Color Themes */}
              <div className="space-y-1.5">
                <div className="text-[10px] text-zinc-500">Built-in Mod Themes (16)</div>
                <div className="flex flex-wrap gap-1.5">
                  {SMARTPHONE_COLORS.map((c) => (
                    <button
                      key={c.id}
                      type="button"
                      title={c.label}
                      onClick={() => handleSelectBuiltinColor(c.id, c.label)}
                      className="h-5 w-5 rounded-full border border-zinc-700 transition hover:scale-110 hover:border-white"
                      style={{ backgroundColor: c.hex }}
                    />
                  ))}
                </div>
              </div>

              {/* Direct 4-color Style B fine-tuning */}
              <div className="grid grid-cols-2 gap-2 pt-1">
                {(
                  [
                    { key: 'header_navy', label: 'Base Body' },
                    { key: 'primary', label: 'Primary Accent' },
                    { key: 'primary_hover', label: 'Hover Border' },
                    { key: 'text_secondary', label: 'Glyph Tint' },
                  ] as const
                ).map(({ key, label }) => (
                  <div
                    key={key}
                    className="flex items-center justify-between rounded-lg border border-zinc-800 bg-zinc-950 px-2.5 py-1.5"
                  >
                    <span className="text-[11px] text-zinc-300">{label}</span>
                    <div className="flex items-center gap-1.5">
                      <span className="font-mono text-[10px] text-zinc-500">
                        {palette[key].slice(0, 7)}
                      </span>
                      <input
                        type="color"
                        value={
                          palette[key].length === 9
                            ? `#${palette[key].slice(3)}`
                            : palette[key].slice(0, 7)
                        }
                        onChange={(e) => {
                          setPalette((prev) => ({
                            ...prev,
                            [key]: e.target.value.toUpperCase(),
                          }))
                          setActivePresetLabel('Custom')
                        }}
                        className="h-5 w-5 cursor-pointer rounded border-0 bg-transparent"
                      />
                    </div>
                  </div>
                ))}
              </div>
              </div>
            )}
          </div>
        </div>

        {/* Footer */}
        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-zinc-800 bg-zinc-950 px-5 py-3">
          <button
            type="button"
            onClick={handleDownloadBoth}
            className="flex items-center gap-1.5 rounded-lg border border-zinc-700 bg-zinc-900 px-3 py-1.5 text-xs font-medium text-zinc-200 hover:bg-zinc-800"
          >
            <Download className="h-3.5 w-3.5" />
            Download PNGs
          </button>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-zinc-800 px-3 py-1.5 text-xs text-zinc-400 hover:bg-zinc-900 hover:text-zinc-200"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={applying}
              onClick={handleApply}
              className="flex items-center gap-1.5 rounded-lg bg-amber-400 px-4 py-1.5 text-xs font-semibold text-zinc-950 transition hover:bg-amber-300 disabled:opacity-50"
            >
              <Check className="h-3.5 w-3.5" />
              {applying ? 'Generating...' : 'Apply Normal + Hover (36×36)'}
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}
