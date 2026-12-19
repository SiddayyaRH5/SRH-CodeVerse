import * as THREE from "three"

function makeCanvasTexture(size, draw) {
  const canvas = document.createElement("canvas")
  canvas.width = size
  canvas.height = size
  const ctx = canvas.getContext("2d")
  if (ctx) draw(ctx, size)
  const texture = new THREE.CanvasTexture(canvas)
  texture.colorSpace = THREE.SRGBColorSpace
  texture.needsUpdate = true
  return texture
}

function traceRoundedRect(ctx, x, y, width, height, radius) {
  const r = Math.min(radius, width / 2, height / 2)
  ctx.beginPath()
  ctx.moveTo(x + r, y)
  ctx.lineTo(x + width - r, y)
  ctx.quadraticCurveTo(x + width, y, x + width, y + r)
  ctx.lineTo(x + width, y + height - r)
  ctx.quadraticCurveTo(x + width, y + height, x + width - r, y + height)
  ctx.lineTo(x + r, y + height)
  ctx.quadraticCurveTo(x, y + height, x, y + height - r)
  ctx.lineTo(x, y + r)
  ctx.quadraticCurveTo(x, y, x + r, y)
  ctx.closePath()
}

/** Soft radial halo used by node glows, pulses and ambient light sprites. */
export function makeGlowTexture() {
  return makeCanvasTexture(128, (ctx, size) => {
    const half = size / 2
    const gradient = ctx.createRadialGradient(half, half, 0, half, half, half)
    gradient.addColorStop(0, "rgba(255, 255, 255, 1)")
    gradient.addColorStop(0.22, "rgba(236, 253, 245, 0.9)")
    gradient.addColorStop(0.48, "rgba(134, 239, 172, 0.45)")
    gradient.addColorStop(0.75, "rgba(74, 222, 128, 0.12)")
    gradient.addColorStop(1, "rgba(74, 222, 128, 0)")
    ctx.fillStyle = gradient
    ctx.fillRect(0, 0, size, size)
  })
}

/** Emerald/lime glow pool projected under the roots. */
export function makePlatformGlowTexture() {
  return makeCanvasTexture(256, (ctx, size) => {
    const half = size / 2
    const gradient = ctx.createRadialGradient(half, half, size * 0.05, half, half, half)
    gradient.addColorStop(0, "rgba(190, 242, 100, 0.92)")
    gradient.addColorStop(0.28, "rgba(74, 222, 128, 0.58)")
    gradient.addColorStop(0.6, "rgba(22, 163, 74, 0.22)")
    gradient.addColorStop(1, "rgba(22, 163, 74, 0)")
    ctx.fillStyle = gradient
    ctx.fillRect(0, 0, size, size)
  })
}

/** Cheap baked contact shadow instead of an expensive real-time shadow map. */
export function makeContactShadowTexture() {
  return makeCanvasTexture(256, (ctx, size) => {
    const half = size / 2
    const gradient = ctx.createRadialGradient(half, half, size * 0.04, half, half, half)
    gradient.addColorStop(0, "rgba(5, 30, 17, 0.62)")
    gradient.addColorStop(0.55, "rgba(5, 30, 17, 0.28)")
    gradient.addColorStop(1, "rgba(5, 30, 17, 0)")
    ctx.fillStyle = gradient
    ctx.fillRect(0, 0, size, size)
  })
}

/** Luminous coding emblem integrated into the trunk. */
export function makeCodeBadgeTexture() {
  return makeCanvasTexture(256, (ctx, size) => {
    ctx.clearRect(0, 0, size, size)

    ctx.save()
    traceRoundedRect(ctx, 28, 62, 200, 132, 34)
    ctx.fillStyle = "rgba(4, 28, 16, 0.84)"
    ctx.fill()
    ctx.shadowColor = "rgba(163, 230, 53, 0.9)"
    ctx.shadowBlur = 22
    ctx.lineWidth = 6
    ctx.strokeStyle = "rgba(190, 242, 100, 0.95)"
    ctx.stroke()
    ctx.restore()

    ctx.save()
    ctx.font = "800 78px ui-monospace, SFMono-Regular, Menlo, Consolas, monospace"
    ctx.textAlign = "center"
    ctx.textBaseline = "middle"
    ctx.shadowColor = "rgba(132, 204, 22, 0.95)"
    ctx.shadowBlur = 20
    ctx.fillStyle = "#f7fee7"
    ctx.fillText("</>", size / 2, 131)
    ctx.restore()
  })
}

/** Small glowing code glyphs floating in the canopy. */
export function makeGlyphTexture(text) {
  return makeCanvasTexture(128, (ctx, size) => {
    ctx.clearRect(0, 0, size, size)
    ctx.font = "800 54px ui-monospace, SFMono-Regular, Menlo, Consolas, monospace"
    ctx.textAlign = "center"
    ctx.textBaseline = "middle"
    ctx.shadowColor = "rgba(132, 204, 22, 0.9)"
    ctx.shadowBlur = 16
    ctx.fillStyle = "#ecfdf5"
    ctx.fillText(text, size / 2, size / 2)
  })
}
