import * as THREE from "three"
import { mergeGeometries } from "three/addons/utils/BufferGeometryUtils.js"

const UP = new THREE.Vector3(0, 1, 0)
const ONE = new THREE.Vector3(1, 1, 1)
const TAU = Math.PI * 2

// Strict palette: rich saturated Forest (#047857), Emerald (#16A34A), Lime (#84CC16)
const LEAF_BLADE_COLORS = [
  0x4d7c0f,
  0x14532d,
  0x065f46,
  0x15803d,
  0x16a34a,
  0x22c55e,
  0x65a30d,
  0x84cc16,
  0xa3e635,
]
const SPECK_COLORS = [0x65a30d, 0x84cc16, 0xa3e635, 0x4ade80, 0xbef264]

export const clamp = (value, min, max) => Math.min(max, Math.max(min, value))

function toNonIndexed(geometry) {
  if (!geometry.index) return geometry
  const result = geometry.toNonIndexed()
  geometry.dispose()
  return result
}

function addTaperedSegment(target, a, b, radiusA, radiusB, radialSegments) {
  const direction = new THREE.Vector3().subVectors(b, a)
  const length = direction.length()
  if (length < 1e-4) return

  let geometry = new THREE.CylinderGeometry(radiusB, radiusA, length, radialSegments, 1, true)
  geometry = toNonIndexed(geometry)

  const quaternion = new THREE.Quaternion().setFromUnitVectors(UP, direction.normalize())
  const mid = new THREE.Vector3().addVectors(a, b).multiplyScalar(0.5)
  geometry.applyMatrix4(new THREE.Matrix4().compose(mid, quaternion, ONE))
  target.push(geometry)
}

function addJoint(target, point, radius, detail = 1) {
  if (radius <= 0) return
  let geometry = new THREE.IcosahedronGeometry(radius, detail)
  geometry = toNonIndexed(geometry)
  geometry.translate(point.x, point.y, point.z)
  target.push(geometry)
}

function mergeParts(parts) {
  if (parts.length === 0) return null
  const merged = mergeGeometries(parts, false)
  parts.forEach((part) => part.dispose())
  return merged
}

export function createRng(seed) {
  let state = seed >>> 0
  return () => {
    state = (state + 0x6d2b79f5) >>> 0
    let t = state
    t = Math.imul(t ^ (t >>> 15), t | 1)
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61)
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

/** Smoothly sculpted thick flared trunk with multiple glowing sap vein channels. */
export function buildTrunk() {
  const points = [
    new THREE.Vector3(0, -2.02, 0),
    new THREE.Vector3(-0.07, -1.56, 0.04),
    new THREE.Vector3(-0.03, -0.96, 0.03),
    new THREE.Vector3(0.04, -0.34, -0.01),
    new THREE.Vector3(-0.02, 0.28, 0.02),
    new THREE.Vector3(0.02, 0.72, 0),
    new THREE.Vector3(0, 0.96, 0),
  ]
  const radii = [0.84, 0.62, 0.52, 0.46, 0.37, 0.25, 0.15]
  const parts = []

  for (let i = 0; i < points.length - 1; i += 1) {
    addTaperedSegment(parts, points[i], points[i + 1], radii[i], radii[i + 1], 18)
  }
  points.forEach((point, index) => addJoint(parts, point, radii[index] * 0.99, 1))

  // Buttress flutes flaring into the spreading roots
  const fluteAngles = [-2.2, -1.2, -0.35, 0.5, 1.45, 2.35]
  fluteAngles.forEach((angle) => {
    const ca = Math.cos(angle)
    const sa = Math.sin(angle)
    addTaperedSegment(
      parts,
      new THREE.Vector3(ca * 0.42, -0.9, sa * 0.42),
      new THREE.Vector3(ca * 0.92, -2.02, sa * 0.92),
      0.16,
      0.26,
      8
    )
  })

  const surfacePoints = points.map(
    (point, index) => new THREE.Vector3(point.x, point.y, point.z + radii[index] * 0.97)
  )
  const leftVein = points.map(
    (point, index) =>
      new THREE.Vector3(point.x - radii[index] * 0.72, point.y, point.z + radii[index] * 0.66)
  )
  const rightVein = points.map(
    (point, index) =>
      new THREE.Vector3(point.x + radii[index] * 0.72, point.y, point.z + radii[index] * 0.66)
  )
  const innerLeftVein = points.map(
    (point, index) =>
      new THREE.Vector3(point.x - radii[index] * 0.34, point.y, point.z + radii[index] * 0.9)
  )
  const innerRightVein = points.map(
    (point, index) =>
      new THREE.Vector3(point.x + radii[index] * 0.34, point.y, point.z + radii[index] * 0.9)
  )

  return {
    geometry: mergeParts(parts),
    surfaceCurve: new THREE.CatmullRomCurve3(surfacePoints),
    sideVeins: [
      new THREE.CatmullRomCurve3(leftVein),
      new THREE.CatmullRomCurve3(rightVein),
      new THREE.CatmullRomCurve3(innerLeftVein),
      new THREE.CatmullRomCurve3(innerRightVein),
    ],
  }
}

/** Dramatic gnarled roots radiating down onto the mossy circular learning platform. */
export function buildRoots(rng) {
  const parts = []
  const veinCurves = []
  const pulseCurves = []
  const angles = [0.1, 0.64, 1.18, 1.72, 2.26, 2.8, 3.34, 3.9, 4.46, 5.02, 5.58]

  angles.forEach((angle, index) => {
    const ca = Math.cos(angle)
    const sa = Math.sin(angle)
    const length = Math.min(1.62 + rng() * 0.48, 2.15)

    const p0 = new THREE.Vector3(ca * 0.34, -1.78, sa * 0.34)
    const p1 = new THREE.Vector3(ca * 0.78 - sa * 0.1, -1.98, sa * 0.78 + ca * 0.1)
    const p2 = new THREE.Vector3(ca * 1.3 + sa * 0.08, -2.06, sa * 1.3 - ca * 0.08)
    const p3 = new THREE.Vector3(ca * length, -2.09, sa * length)

    addTaperedSegment(parts, p0, p1, 0.23, 0.16, 9)
    addTaperedSegment(parts, p1, p2, 0.16, 0.095, 8)
    addTaperedSegment(parts, p2, p3, 0.095, 0.032, 6)
    addJoint(parts, p1, 0.15, 0)
    addJoint(parts, p2, 0.09, 0)

    const forkAngle = angle + (rng() > 0.5 ? 1 : -1) * (0.32 + rng() * 0.26)
    const forkLength = Math.min(1.58 + rng() * 0.4, 2.08)
    const forkEnd = new THREE.Vector3(
      Math.cos(forkAngle) * forkLength,
      -2.085,
      Math.sin(forkAngle) * forkLength
    )
    addTaperedSegment(parts, p2, forkEnd, 0.08, 0.026, 6)

    // Raised glowing sap line on the front-facing roots
    if (sa > -0.35 || index % 2 === 0) {
      const raised = [
        p3.clone().add(new THREE.Vector3(0, 0.05, 0)),
        p2.clone().add(new THREE.Vector3(0, 0.09, 0)),
        p1.clone().add(new THREE.Vector3(0, 0.14, 0)),
        p0.clone().add(new THREE.Vector3(0, 0.18, 0.05)),
      ]
      const curve = new THREE.CatmullRomCurve3(raised)
      veinCurves.push(curve)
      if (pulseCurves.length < 6) pulseCurves.push(curve)
    }
  })

  return { geometry: mergeParts(parts), veinCurves, pulseCurves }
}

/** Wide, stately spreading canopy branches curving outward like the reference oak. */
export function buildBranches(rng, { maxDepth, lowPower }) {
  const parts = []
  const branchCurves = []
  const forkPoints = []
  const tips = []

  const mains = [
    { start: [-0.08, 0.26, 0.02], dir: [-0.9, 0.38, 0.2], len: 2.38, r: 0.25 },
    { start: [0.08, 0.34, -0.02], dir: [0.92, 0.4, -0.14], len: 2.4, r: 0.25 },
    { start: [-0.04, 0.72, 0.02], dir: [-0.62, 0.68, 0.18], len: 2.1, r: 0.2 },
    { start: [0.04, 0.76, -0.02], dir: [0.64, 0.68, -0.12], len: 2.12, r: 0.2 },
    { start: [0, 1.12, -0.08], dir: [0.02, 0.96, -0.18], len: 1.96, r: 0.2 },
    { start: [-0.04, 0.86, -0.1], dir: [-0.46, 0.62, -0.58], len: 1.85, r: 0.16 },
    { start: [0.04, 0.82, 0.08], dir: [0.5, 0.54, 0.54], len: 1.82, r: 0.155 },
    { start: [-0.1, 0.06, 0.06], dir: [-0.94, 0.28, 0.34], len: 1.78, r: 0.15 },
    { start: [0.1, 0.1, -0.04], dir: [0.94, 0.3, -0.26], len: 1.78, r: 0.15 },
  ]

  const grow = (start, direction, length, radius, depth, isMain) => {
    const directionNorm = direction.clone().normalize()
    const bend = new THREE.Vector3(
      (rng() - 0.5) * 0.44,
      (rng() - 0.5) * 0.2 + 0.08,
      (rng() - 0.5) * 0.42
    )
    const mid = start.clone().addScaledVector(directionNorm, length * 0.5).addScaledVector(bend, 0.5)
    const end = start.clone().addScaledVector(directionNorm, length).add(bend)

    mid.x = clamp(mid.x, -3.28, 3.28)
    mid.y = clamp(mid.y, -0.05, 3.65)
    mid.z = clamp(mid.z, -1.85, 1.85)
    end.x = clamp(end.x, -3.28, 3.28)
    end.y = clamp(end.y, -0.05, 3.65)
    end.z = clamp(end.z, -1.85, 1.85)

    addTaperedSegment(parts, start, mid, radius, radius * 0.72, radius > 0.09 ? 10 : 6)
    addTaperedSegment(parts, mid, end, radius * 0.72, radius * 0.42, radius > 0.09 ? 8 : 5)
    addJoint(parts, start, radius * 1.01, 0)
    addJoint(parts, mid, radius * 0.72, 0)
    addJoint(parts, end, radius * 0.43, 0)

    if (isMain || (depth === 1 && !lowPower && branchCurves.length < 22)) {
      branchCurves.push({
        curve: new THREE.CatmullRomCurve3([start.clone(), mid.clone(), end.clone()]),
        depth,
      })
    }
    if (depth === 0) {
      forkPoints.push(end.clone())
    } else if (depth === 1 && forkPoints.length < 20 && rng() < 0.65) {
      forkPoints.push(end.clone())
    }

    if (depth >= maxDepth || radius < 0.028) {
      tips.push(end.clone())
      return
    }

    const childCount = lowPower ? 2 : rng() < 0.55 ? 3 : 2
    for (let i = 0; i < childCount; i += 1) {
      const angle = (i / childCount) * TAU + depth * 1.65 + (rng() - 0.5) * 0.85
      const side = new THREE.Vector3(
        Math.cos(angle),
        0.22 + rng() * 0.32,
        Math.sin(angle) * 0.82
      ).normalize()
      const childDir = directionNorm
        .clone()
        .multiplyScalar(0.54)
        .addScaledVector(side, 0.76 + rng() * 0.16)
      childDir.y = Math.max(Math.abs(childDir.y), 0.16)
      childDir.normalize()

      const childStart = end.clone().addScaledVector(directionNorm, -radius * 0.42)
      grow(
        childStart,
        childDir,
        length * (0.64 + rng() * 0.1),
        radius * (0.58 + rng() * 0.08),
        depth + 1,
        false
      )
    }
  }

  mains.forEach(({ start, dir, len, r }) => {
    grow(new THREE.Vector3(...start), new THREE.Vector3(...dir), len, r, 0, true)
  })

  return {
    geometry: mergeParts(parts),
    branchCurves,
    forkPoints,
    tips,
  }
}

/** Dense, vibrant multi-layered botanical foliage crown framing the glowing inner branches. */
export function buildFoliage(rng, tips, lowPower) {
  const blobs = []
  const blades = []
  const specks = []

  const pushBladeCluster = (position, heightRatio, dirHint, count) => {
    for (let l = 0; l < count; l += 1) {
      const theta = rng() * TAU
      const phi = Math.acos(clamp(1 - rng() * 1.85, -1, 1))
      const dir = dirHint
        ? dirHint.clone()
        : new THREE.Vector3(
            Math.sin(phi) * Math.cos(theta),
            Math.cos(phi) * 0.72 + 0.18,
            Math.sin(phi) * Math.sin(theta)
          ).normalize()

      const bladePos = position.clone().addScaledVector(dir, 0.14 + rng() * 0.48)
      bladePos.x = clamp(bladePos.x, -3.45, 3.45)
      bladePos.y = clamp(bladePos.y, 0.25, 3.72)
      bladePos.z = clamp(bladePos.z, -1.78, 1.5)

      // Keep the low central Y-fork subtly readable while filling upper crown seamlessly
      if (Math.abs(bladePos.x) < 0.56 && bladePos.y > 0.22 && bladePos.y < 0.82 && bladePos.z > 0.2) {
        bladePos.z -= 0.56
      }

      const bladeColor = new THREE.Color(
        LEAF_BLADE_COLORS[
          clamp(
            Math.floor(heightRatio * 5.0 + rng() * 4.0),
            0,
            LEAF_BLADE_COLORS.length - 1
          )
        ]
      )
      if (dir.y < -0.05) {
        bladeColor.lerp(new THREE.Color(0x022c22), 0.42)
      } else if (dir.y > 0.42 && heightRatio > 0.32) {
        bladeColor.lerp(new THREE.Color(0xa3e635), 0.36)
      }

      blades.push({
        position: bladePos,
        rotation: new THREE.Euler(
          (rng() - 0.5) * 0.8,
          (rng() - 0.5) * 1.35,
          rng() * TAU
        ),
        scale: 0.94 + rng() * 0.44 + heightRatio * 0.12,
        phase: rng() * TAU,
        speed: 0.75 + rng() * 0.65,
        color: bladeColor,
      })
    }
  }

  tips.forEach((tip) => {
    const heightRatio = clamp((tip.y - 0.2) / 3.4, 0, 1)
    const count = lowPower ? 2 : 3

    for (let b = 0; b < count; b += 1) {
      const position = tip.clone().add(
        new THREE.Vector3((rng() - 0.5) * 0.64, (rng() - 0.5) * 0.38 + 0.1, (rng() - 0.5) * 0.58)
      )
      position.x = clamp(position.x, -3.28, 3.28)
      position.y = clamp(position.y, 0.34, 3.55)
      position.z = clamp(position.z, -1.68, 1.42)

      if (Math.abs(position.x) < 0.52 && position.y > 0.26 && position.y < 0.8 && position.z > 0.14) {
        position.z = -0.46 - rng() * 0.25
      }

      const coreRadius = 0.2 + rng() * 0.14
      const baseColor = new THREE.Color(heightRatio > 0.55 ? 0x065f46 : 0x022c22)
      blobs.push({
        position,
        scale: new THREE.Vector3(coreRadius * 1.18, coreRadius * 0.84, coreRadius),
        rotation: new THREE.Euler(rng() * TAU, rng() * TAU, rng() * TAU),
        color: baseColor,
      })

      pushBladeCluster(position, heightRatio, null, lowPower ? 7 : 11)

      const speckCount = lowPower ? (rng() < 0.4 ? 1 : 0) : rng() < 0.65 ? 2 : 1
      for (let s = 0; s < speckCount; s += 1) {
        const speckPos = position.clone().add(
          new THREE.Vector3(
            (rng() - 0.5) * 0.92,
            (rng() - 0.5) * 0.62 + 0.16,
            (rng() - 0.5) * 0.82
          )
        )
        speckPos.x = clamp(speckPos.x, -3.28, 3.28)
        speckPos.y = clamp(speckPos.y, 0.25, 3.75)
        specks.push({
          position: speckPos,
          scale: 0.042 + rng() * 0.052,
          rotation: new THREE.Euler(rng() * TAU, rng() * TAU, rng() * TAU),
          color: new THREE.Color(SPECK_COLORS[Math.floor(rng() * SPECK_COLORS.length)]),
        })
      }
    }
  })

  // Lush mid-crown filler clusters hiding upper trunk seams cleanly
  const crownFillCenters = [
    [0, 1.32, 0.12],
    [-0.55, 1.22, 0.2],
    [0.55, 1.24, 0.18],
    [-1.08, 1.05, 0.12],
    [1.1, 1.08, 0.1],
    [0, 1.75, 0.22],
    [-0.65, 1.65, 0.2],
    [0.65, 1.65, 0.2],
  ]
  crownFillCenters.forEach(([x, y, z]) => {
    const center = new THREE.Vector3(x, y, z)
    blobs.push({
      position: center.clone(),
      scale: new THREE.Vector3(0.42, 0.28, 0.32),
      rotation: new THREE.Euler(rng() * TAU, rng() * TAU, rng() * TAU),
      color: new THREE.Color(0x064e3b),
    })
    pushBladeCluster(center, 0.58, null, lowPower ? 4 : 6)
  })

  return { blobs, blades, specks }
}
