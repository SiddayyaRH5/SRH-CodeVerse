import * as THREE from "three"

function makeCanvasTexture(size, draw, maxAnisotropy = 4) {
  const canvas = document.createElement("canvas")
  canvas.width = size
  canvas.height = size
  const ctx = canvas.getContext("2d")
  if (ctx) draw(ctx, size)
  const texture = new THREE.CanvasTexture(canvas)
  texture.colorSpace = THREE.SRGBColorSpace
  texture.anisotropy = maxAnisotropy
  texture.needsUpdate = true
  return texture
}

/** Soft radial halo used by node glows, pulses and ambient light sprites. */
export function makeGlowTexture(maxAnisotropy = 4) {
  return makeCanvasTexture(128, (ctx, size) => {
    const half = size / 2
    const gradient = ctx.createRadialGradient(half, half, 0, half, half, half)
    gradient.addColorStop(0, "rgba(255, 255, 255, 1)")
    gradient.addColorStop(0.22, "rgba(240, 253, 244, 0.94)")
    gradient.addColorStop(0.46, "rgba(134, 239, 172, 0.52)")
    gradient.addColorStop(0.74, "rgba(74, 222, 128, 0.16)")
    gradient.addColorStop(1, "rgba(74, 222, 128, 0)")
    ctx.fillStyle = gradient
    ctx.fillRect(0, 0, size, size)
  }, maxAnisotropy)
}

/** Crisp botanical leaf texture with vein detail for floating leaves. */
export function makeLeafTexture(maxAnisotropy = 4) {
  return makeCanvasTexture(128, (ctx, size) => {
    ctx.clearRect(0, 0, size, size)
    ctx.save()

    ctx.beginPath()
    ctx.moveTo(12, size / 2)
    ctx.bezierCurveTo(30, 14, 86, 12, 118, size / 2)
    ctx.bezierCurveTo(86, size - 12, 30, size - 14, 12, size / 2)
    ctx.closePath()

    const fill = ctx.createLinearGradient(12, size / 2, 118, size / 2)
    fill.addColorStop(0, "#bbf7d0")
    fill.addColorStop(0.5, "#ffffff")
    fill.addColorStop(1, "#ecfccb")
    ctx.fillStyle = fill
    ctx.fill()

    ctx.lineWidth = 2.5
    ctx.strokeStyle = "rgba(247, 254, 231, 0.88)"
    ctx.stroke()

    ctx.strokeStyle = "rgba(4, 120, 87, 0.36)"
    ctx.lineWidth = 3
    ctx.lineCap = "round"
    ctx.beginPath()
    ctx.moveTo(10, size / 2)
    ctx.quadraticCurveTo(64, size / 2 - 4, 110, size / 2)
    ctx.stroke()

    ctx.lineWidth = 1.6
    ctx.strokeStyle = "rgba(4, 120, 87, 0.24)"
    const veins = [
      [36, 63, 52, 40],
      [36, 65, 52, 88],
      [58, 62, 74, 36],
      [58, 66, 74, 90],
      [78, 62, 92, 44],
      [78, 66, 92, 82],
    ]
    veins.forEach(([x1, y1, x2, y2]) => {
      ctx.beginPath()
      ctx.moveTo(x1, y1)
      ctx.lineTo(x2, y2)
      ctx.stroke()
    })

    ctx.restore()
  }, maxAnisotropy)
}

/** Lush multi-leaf botanical cluster texture with rich emerald depth and sunlit tips. */
export function makeLeafClusterTexture(maxAnisotropy = 4) {
  return makeCanvasTexture(256, (ctx, size) => {
    ctx.clearRect(0, 0, size, size)
    const cx = size / 2
    const cy = size / 2

    const leaves = [
      { angle: -2.4, dist: 38, rx: 56, ry: 29, base: "#14532d", mid: "#15803d", tip: "#4ade80" },
      { angle: -1.55, dist: 46, rx: 60, ry: 32, base: "#166534", mid: "#16a34a", tip: "#86efac" },
      { angle: -0.65, dist: 42, rx: 58, ry: 30, base: "#15803d", mid: "#22c55e", tip: "#bef264" },
      { angle: 0.15, dist: 44, rx: 56, ry: 29, base: "#065f46", mid: "#15803d", tip: "#4ade80" },
      { angle: 0.95, dist: 40, rx: 54, ry: 28, base: "#052e16", mid: "#14532d", tip: "#22c55e" },
      { angle: 1.85, dist: 38, rx: 56, ry: 28, base: "#064e3b", mid: "#15803d", tip: "#4ade80" },
      { angle: 2.65, dist: 40, rx: 54, ry: 28, base: "#14532d", mid: "#16a34a", tip: "#84cc16" },
      { angle: -0.2, dist: 14, rx: 56, ry: 31, base: "#166534", mid: "#22c55e", tip: "#a3e635" },
      { angle: 2.15, dist: 16, rx: 50, ry: 27, base: "#065f46", mid: "#16a34a", tip: "#4ade80" },
    ]

    leaves.forEach(({ angle, dist, rx, ry, base, mid, tip }) => {
      ctx.save()
      ctx.translate(cx + Math.cos(angle) * dist, cy + Math.sin(angle) * dist)
      ctx.rotate(angle)

      ctx.beginPath()
      ctx.moveTo(-rx * 0.88, 0)
      ctx.bezierCurveTo(-rx * 0.42, -ry * 1.12, rx * 0.46, -ry * 1.05, rx * 0.96, 0)
      ctx.bezierCurveTo(rx * 0.46, ry * 1.05, -rx * 0.42, ry * 1.12, -rx * 0.88, 0)
      ctx.closePath()

      const grad = ctx.createLinearGradient(-rx, 0, rx, 0)
      grad.addColorStop(0, base)
      grad.addColorStop(0.55, mid)
      grad.addColorStop(1, tip)
      ctx.fillStyle = grad
      ctx.fill()

      ctx.strokeStyle = "rgba(187, 247, 208, 0.34)"
      ctx.lineWidth = 2.2
      ctx.lineCap = "round"
      ctx.beginPath()
      ctx.moveTo(-rx * 0.72, 0)
      ctx.quadraticCurveTo(0, -2, rx * 0.76, 0)
      ctx.stroke()

      ctx.strokeStyle = "rgba(2, 44, 34, 0.35)"
      ctx.lineWidth = 1.6
      ctx.stroke()
      ctx.restore()
    })
  }, maxAnisotropy)
}

/** Feathered organic mossy ground patch texture cradling the tree roots. */
export function makeMossGroundTexture(maxAnisotropy = 4) {
  return makeCanvasTexture(256, (ctx, size) => {
    const half = size / 2
    ctx.clearRect(0, 0, size, size)

    const grad = ctx.createRadialGradient(half, half, size * 0.06, half, half, half * 0.96)
    grad.addColorStop(0, "rgba(20, 83, 45, 0.96)")
    grad.addColorStop(0.38, "rgba(22, 163, 74, 0.88)")
    grad.addColorStop(0.66, "rgba(74, 222, 128, 0.56)")
    grad.addColorStop(0.84, "rgba(134, 239, 172, 0.18)")
    grad.addColorStop(1, "rgba(134, 239, 172, 0)")
    ctx.fillStyle = grad
    ctx.fillRect(0, 0, size, size)

    // Soft mottled grass patches for organic depth
    for (let i = 0; i < 42; i += 1) {
      const a = (i / 42) * Math.PI * 2 + Math.sin(i * 3.1) * 0.4
      const r = size * (0.08 + ((i * 37) % 100) / 340)
      const x = half + Math.cos(a) * r
      const y = half + Math.sin(a) * r
      ctx.fillStyle = i % 3 === 0 ? "rgba(132, 204, 22, 0.24)" : "rgba(5, 46, 22, 0.22)"
      ctx.beginPath()
      ctx.ellipse(x, y, 10 + (i % 9), 7 + (i % 6), a, 0, Math.PI * 2)
      ctx.fill()
    }
  }, maxAnisotropy)
}

/** Emerald/lime holographic glow pool and concentric rings beneath the roots. */
export function makePlatformGlowTexture(maxAnisotropy = 4) {
  return makeCanvasTexture(512, (ctx, size) => {
    const half = size / 2
    const gradient = ctx.createRadialGradient(half, half, size * 0.04, half, half, half)
    gradient.addColorStop(0, "rgba(217, 249, 157, 0.96)")
    gradient.addColorStop(0.24, "rgba(74, 222, 128, 0.64)")
    gradient.addColorStop(0.56, "rgba(22, 163, 74, 0.22)")
    gradient.addColorStop(1, "rgba(22, 163, 74, 0)")
    ctx.fillStyle = gradient
    ctx.fillRect(0, 0, size, size)

    const rings = [
      { r: size * 0.21, width: 2.5, alpha: 0.45, dash: [] },
      { r: size * 0.31, width: 2, alpha: 0.58, dash: [18, 12] },
      { r: size * 0.39, width: 3.2, alpha: 0.68, dash: [] },
      { r: size * 0.45, width: 1.5, alpha: 0.38, dash: [8, 10] },
    ]
    rings.forEach(({ r, width, alpha, dash }) => {
      ctx.save()
      ctx.setLineDash(dash)
      ctx.lineWidth = width
      ctx.strokeStyle = `rgba(236, 253, 245, ${alpha})`
      ctx.beginPath()
      ctx.arc(half, half, r, 0, Math.PI * 2)
      ctx.stroke()
      ctx.restore()
    })

    ctx.save()
    ctx.strokeStyle = "rgba(190, 242, 100, 0.46)"
    ctx.lineWidth = 2
    for (let i = 0; i < 24; i += 1) {
      const a = (i / 24) * Math.PI * 2
      const r0 = size * (i % 3 === 0 ? 0.32 : 0.355)
      const r1 = size * 0.385
      ctx.beginPath()
      ctx.moveTo(half + Math.cos(a) * r0, half + Math.sin(a) * r0)
      ctx.lineTo(half + Math.cos(a) * r1, half + Math.sin(a) * r1)
      ctx.stroke()
    }
    ctx.restore()
  }, maxAnisotropy)
}

/** Cheap baked contact shadow instead of an expensive real-time shadow map. */
export function makeContactShadowTexture(maxAnisotropy = 4) {
  return makeCanvasTexture(256, (ctx, size) => {
    const half = size / 2
    const gradient = ctx.createRadialGradient(half, half, size * 0.04, half, half, half)
    gradient.addColorStop(0, "rgba(4, 52, 27, 0.72)")
    gradient.addColorStop(0.55, "rgba(4, 52, 27, 0.28)")
    gradient.addColorStop(1, "rgba(4, 52, 27, 0)")
    ctx.fillStyle = gradient
    ctx.fillRect(0, 0, size, size)
  }, maxAnisotropy)
}

/** Borderless luminous emerald/white `</>` mark glowing directly on the trunk. */
export function makeCodeBadgeTexture(maxAnisotropy = 4) {
  return makeCanvasTexture(256, (ctx, size) => {
    const half = size / 2
    ctx.clearRect(0, 0, size, size)

    // Soft emerald-lime ambient bloom behind the carved symbol
    const aura = ctx.createRadialGradient(half, half, 12, half, half, 108)
    aura.addColorStop(0, "rgba(74, 222, 128, 0.85)")
    aura.addColorStop(0.38, "rgba(22, 163, 74, 0.42)")
    aura.addColorStop(0.72, "rgba(16, 185, 129, 0.14)")
    aura.addColorStop(1, "rgba(16, 185, 129, 0)")
    ctx.fillStyle = aura
    ctx.beginPath()
    ctx.arc(half, half, 108, 0, Math.PI * 2)
    ctx.fill()

    // Crisp outer neon-emerald glow pass
    ctx.save()
    ctx.lineCap = "round"
    ctx.lineJoin = "round"

    const drawSymbol = () => {
      // Left chevron '<'
      ctx.beginPath()
      ctx.moveTo(half - 34, half - 32)
      ctx.lineTo(half - 68, half)
      ctx.lineTo(half - 34, half + 32)
      ctx.stroke()

      // Slash '/'
      ctx.beginPath()
      ctx.moveTo(half + 12, half - 46)
      ctx.lineTo(half - 12, half + 46)
      ctx.stroke()

      // Right chevron '>'
      ctx.beginPath()
      ctx.moveTo(half + 34, half - 32)
      ctx.lineTo(half + 68, half)
      ctx.lineTo(half + 34, half + 32)
      ctx.stroke()
    }

    ctx.strokeStyle = "rgba(34, 197, 94, 0.92)"
    ctx.lineWidth = 22
    ctx.shadowColor = "rgba(74, 222, 128, 1)"
    ctx.shadowBlur = 24
    drawSymbol()

    ctx.strokeStyle = "#86efac"
    ctx.lineWidth = 14
    ctx.shadowColor = "rgba(190, 242, 100, 0.95)"
    ctx.shadowBlur = 12
    drawSymbol()

    ctx.strokeStyle = "#ffffff"
    ctx.lineWidth = 7
    ctx.shadowBlur = 0
    drawSymbol()

    ctx.restore()
  }, maxAnisotropy)
}

/** Soft glossy vertical reflection texture beneath the concentric floor rings. */
export function makeFloorReflectionTexture(maxAnisotropy = 4) {
  return makeCanvasTexture(256, (ctx, size) => {
    ctx.clearRect(0, 0, size, size)
    const grad = ctx.createLinearGradient(0, 0, 0, size)
    grad.addColorStop(0, "rgba(74, 222, 128, 0.56)")
    grad.addColorStop(0.28, "rgba(22, 163, 74, 0.28)")
    grad.addColorStop(0.65, "rgba(16, 185, 129, 0.08)")
    grad.addColorStop(1, "rgba(16, 185, 129, 0)")
    ctx.fillStyle = grad

    ctx.beginPath()
    ctx.ellipse(size / 2, 0, size * 0.44, size * 0.92, 0, 0, Math.PI)
    ctx.fill()

    // Soft bright reflection flare right below trunk center
    const core = ctx.createRadialGradient(size / 2, 6, 4, size / 2, 24, size * 0.34)
    core.addColorStop(0, "rgba(217, 249, 157, 0.72)")
    core.addColorStop(0.45, "rgba(134, 239, 172, 0.3)")
    core.addColorStop(1, "rgba(134, 239, 172, 0)")
    ctx.fillStyle = core
    ctx.fillRect(0, 0, size, size)
  }, maxAnisotropy)
}

/** Subtle organic forest bark texture with soft grooves for trunk realism. */
export function makeBarkTexture(maxAnisotropy = 4) {
  return makeCanvasTexture(256, (ctx, size) => {
    const grad = ctx.createLinearGradient(0, 0, size, 0)
    grad.addColorStop(0, "#0b2b18")
    grad.addColorStop(0.25, "#193f22")
    grad.addColorStop(0.52, "#2f522a")
    grad.addColorStop(0.78, "#193f22")
    grad.addColorStop(1, "#0b2b18")
    ctx.fillStyle = grad
    ctx.fillRect(0, 0, size, size)

    for (let i = 0; i < 34; i += 1) {
      const x = (i / 34) * size + Math.sin(i * 2.4) * 5
      ctx.strokeStyle =
        i % 5 === 0
          ? "rgba(132, 204, 22, 0.14)"
          : i % 3 === 0
          ? "rgba(74, 222, 128, 0.08)"
          : "rgba(4, 28, 16, 0.38)"
      ctx.lineWidth = 2.5 + (i % 3)
      ctx.beginPath()
      ctx.moveTo(x, 0)
      ctx.bezierCurveTo(x + Math.sin(i) * 12, size * 0.35, x - Math.cos(i) * 10, size * 0.68, x, size)
      ctx.stroke()
    }
  }, maxAnisotropy)
}
