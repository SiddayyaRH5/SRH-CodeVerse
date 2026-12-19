import * as THREE from "three"
import { mergeGeometries } from "three/addons/utils/BufferGeometryUtils.js"

const UP = new THREE.Vector3(0, 1, 0)
const ONE = new THREE.Vector3(1, 1, 1)
const TAU = Math.PI * 2

const FOLIAGE_COLORS = [0x15803d, 0x166534, 0x16a34a, 0x22c55e, 0x4ade80, 0x65a30d, 0x84cc16]
const SPECK_COLORS = [0x84cc16, 0xa3e635, 0x86efac, 0xdcfce7, 0x4ade80]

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

function addJoint(target, point, radius, detail = 0) {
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

/** Tapered, gently curved trunk with root flare and a front surface pulse curve. */
export function buildTrunk() {
  const points = [
    new THREE.Vector3(0, -2.26, 0),
    new THREE.Vector3(-0.07, -1.62, 0.05),
    new THREE.Vector3(0.05, -0.92, -0.04),
    new THREE.Vector3(-0.03, -0.18, 0.03),
    new THREE.Vector3(0.03, 0.48, 0),
    new THREE.Vector3(0, 1.12, 0),
  ]
  const radii = [0.52, 0.42, 0.35, 0.3, 0.25, 0.2]
  const parts = []

  for (let i = 0; i < points.length - 1; i += 1) {
    addTaperedSegment(parts, points[i], points[i + 1], radii[i], radii[i + 1], 14)
  }
  points.forEach((point, index) => addJoint(parts, point, radii[index] * 0.98, 1))

  const surfacePoints = points.map(
    (point, index) => new THREE.Vector3(point.x, point.y, point.z + radii[index] * 0.92)
  )

  return {
    geometry: mergeParts(parts),
    surfaceCurve: new THREE.CatmullRomCurve3(surfacePoints),
  }
}

/** Spreading surface roots; first two curves feed energy pulses toward the trunk. */
export function buildRoots(rng) {
  const parts = []
  const pulseCurves = []
  const angles = [0.18, 0.95, 1.68, 2.38, 3.05, 3.74, 4.46, 5.22]

  angles.forEach((angle, index) => {
    const ca = Math.cos(angle)
    const sa = Math.sin(angle)
    const length = Math.min(1.35 + rng() * 0.5, 1.8)

    const p0 = new THREE.Vector3(ca * 0.2, -2.2, sa * 0.2)
    const p1 = new THREE.Vector3(ca * 0.62 - sa * 0.06, -2.28, sa * 0.62 + ca * 0.06)
    const p2 = new THREE.Vector3(ca * 1.05 + sa * 0.05, -2.315, sa * 1.05 - ca * 0.05)
    const p3 = new THREE.Vector3(ca * length, -2.34, sa * length)

    addTaperedSegment(parts, p0, p1, 0.17, 0.12, 7)
    addTaperedSegment(parts, p1, p2, 0.12, 0.075, 6)
    addTaperedSegment(parts, p2, p3, 0.075, 0.028, 5)
    addJoint(parts, p1, 0.12, 0)
    addJoint(parts, p2, 0.075, 0)

    const forkAngle = angle + (rng() > 0.5 ? 1 : -1) * (0.42 + rng() * 0.32)
    const forkLength = Math.min(1.42 + rng() * 0.36, 1.82)
    const forkEnd = new THREE.Vector3(Math.cos(forkAngle) * forkLength, -2.335, Math.sin(forkAngle) * forkLength)
    addTaperedSegment(parts, p2, forkEnd, 0.07, 0.024, 5)

    if (index < 2) {
      pulseCurves.push(new THREE.CatmullRomCurve3([p3.clone(), p2.clone(), p1.clone(), p0.clone()]))
    }
  })

  return { geometry: mergeParts(parts), pulseCurves }
}

/** Recursive branch skeleton with merged tapered tubes for a single draw call. */
export function buildBranches(rng, { maxDepth, lowPower }) {
  const parts = []
  const branchCurves = []
  const forkPoints = []
  const tips = []

  const mains = [
    { start: [0, 0.35, 0], dir: [-0.78, 0.42, 0.16], len: 1.95, r: 0.19 },
    { start: [0.02, 0.58, 0], dir: [0.82, 0.46, -0.12], len: 1.95, r: 0.19 },
    { start: [0, 1.0, 0], dir: [0.04, 0.94, 0.02], len: 1.75, r: 0.2 },
    { start: [-0.02, 0.78, -0.02], dir: [-0.38, 0.62, -0.58], len: 1.55, r: 0.13 },
    { start: [0.02, 0.72, 0.03], dir: [0.42, 0.56, 0.62], len: 1.55, r: 0.13 },
    { start: [-0.04, 0.08, 0.04], dir: [-0.88, 0.3, 0.34], len: 1.5, r: 0.13 },
    { start: [0.05, 0.2, -0.03], dir: [0.9, 0.32, -0.3], len: 1.45, r: 0.12 },
  ]

  const grow = (start, direction, length, radius, depth, isMain) => {
    const directionNorm = direction.clone().normalize()
    const bend = new THREE.Vector3(
      (rng() - 0.5) * 0.44,
      (rng() - 0.5) * 0.26,
      (rng() - 0.5) * 0.44
    )
    const mid = start.clone().addScaledVector(directionNorm, length * 0.5).addScaledVector(bend, 0.5)
    const end = start.clone().addScaledVector(directionNorm, length).add(bend)

    mid.x = clamp(mid.x, -2.75, 2.75)
    mid.y = clamp(mid.y, -0.2, 3.35)
    mid.z = clamp(mid.z, -1.55, 1.55)
    end.x = clamp(end.x, -2.75, 2.75)
    end.y = clamp(end.y, -0.2, 3.35)
    end.z = clamp(end.z, -1.55, 1.55)

    addTaperedSegment(parts, start, mid, radius, radius * 0.72, radius > 0.09 ? 8 : 6)
    addTaperedSegment(parts, mid, end, radius * 0.72, radius * 0.42, radius > 0.09 ? 7 : 5)
    addJoint(parts, start, radius * 1.02, 0)
    addJoint(parts, mid, radius * 0.73, 0)
    addJoint(parts, end, radius * 0.44, 0)

    if (isMain) {
      branchCurves.push(new THREE.CatmullRomCurve3([start.clone(), mid.clone(), end.clone()]))
    }
    if (depth === 0) {
      forkPoints.push(end.clone())
    } else if (depth === 1 && forkPoints.length < 16 && rng() < 0.6) {
      forkPoints.push(end.clone())
    }

    if (depth >= maxDepth || radius < 0.024) {
      tips.push(end.clone())
      return
    }

    const childCount = lowPower ? 2 : rng() < 0.45 ? 3 : 2
    for (let i = 0; i < childCount; i += 1) {
      const angle = (i / childCount) * TAU + depth * 1.7 + (rng() - 0.5) * 0.9
      const side = new THREE.Vector3(
        Math.cos(angle),
        0.18 + rng() * 0.34,
        Math.sin(angle) * 0.9
      ).normalize()
      const childDir = directionNorm
        .clone()
        .multiplyScalar(0.5)
        .addScaledVector(side, 0.78 + rng() * 0.2)
      childDir.y = Math.max(Math.abs(childDir.y), 0.12)
      childDir.normalize()

      const childStart = end.clone().addScaledVector(directionNorm, -radius * 0.45)
      grow(
        childStart,
        childDir,
        length * (0.64 + rng() * 0.12),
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

/** Dense foliage blobs plus bright leaf specks clustered around branch tips. */
export function buildFoliage(rng, tips, lowPower) {
  const blobs = []
  const specks = []

  tips.forEach((tip) => {
    const count = lowPower ? 2 : rng() < 0.55 ? 3 : 2
    for (let b = 0; b < count; b += 1) {
      const position = tip.clone().add(
        new THREE.Vector3((rng() - 0.5) * 0.64, (rng() - 0.5) * 0.52 + 0.06, (rng() - 0.5) * 0.64)
      )
      position.x = clamp(position.x, -2.82, 2.82)
      position.y = clamp(position.y, 0.3, 3.4)
      position.z = clamp(position.z, -1.55, 1.55)

      const baseRadius = 0.3 + rng() * 0.24 + (tip.y > 2.6 ? 0.05 : 0)
      const color = new THREE.Color(FOLIAGE_COLORS[Math.floor(rng() * FOLIAGE_COLORS.length)])
      color.lerp(new THREE.Color(0x14532d), rng() * 0.2)

      blobs.push({
        position,
        scale: new THREE.Vector3(
          baseRadius * (0.9 + rng() * 0.24),
          baseRadius * (0.74 + rng() * 0.2),
          baseRadius * (0.9 + rng() * 0.24)
        ),
        rotation: new THREE.Euler(rng() * TAU, rng() * TAU, rng() * TAU),
        color,
      })

      const speckCount = lowPower ? (rng() < 0.45 ? 1 : 0) : 1 + Math.floor(rng() * 2)
      for (let s = 0; s < speckCount; s += 1) {
        const speckPos = position.clone().add(
          new THREE.Vector3(
            (rng() - 0.5) * baseRadius * 2.2,
            (rng() - 0.5) * baseRadius * 1.7 + baseRadius * 0.25,
            (rng() - 0.5) * baseRadius * 2.2
          )
        )
        speckPos.x = clamp(speckPos.x, -2.98, 2.98)
        speckPos.y = clamp(speckPos.y, 0.25, 3.5)
        specks.push({
          position: speckPos,
          scale: 0.09 + rng() * 0.11,
          rotation: new THREE.Euler(rng() * TAU, rng() * TAU, rng() * TAU),
          color: new THREE.Color(SPECK_COLORS[Math.floor(rng() * SPECK_COLORS.length)]),
        })
      }
    }
  })

  return { blobs, specks }
}
