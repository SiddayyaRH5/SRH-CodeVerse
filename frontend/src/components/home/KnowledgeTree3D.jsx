import { useEffect, useRef } from "react"
import * as THREE from "three"
import {
  makeCodeBadgeTexture,
  makeContactShadowTexture,
  makeGlowTexture,
  makeGlyphTexture,
  makePlatformGlowTexture,
} from "./knowledgeTree/textures"
import {
  buildBranches,
  buildFoliage,
  buildRoots,
  buildTrunk,
  clamp,
  createRng,
} from "./knowledgeTree/treeGeometry"

const TAU = Math.PI * 2
const CAMERA_Y = 0.62
const CAMERA_Z = 12.1
const PLATFORM_Y = -2.36

const LEAF_COLORS = [0x86efac, 0xa3e635, 0x4ade80, 0x22c55e, 0xdcfce7]
const PARTICLE_COLORS = [0x86efac, 0xa3e635, 0x4ade80, 0xdcfce7, 0x84cc16]
const GLYPHS = [
  { text: "{ }", position: [-2.12, 2.95, 0.6], scale: 0.42, opacity: 0.5, speed: 0.9 },
  { text: "</>", position: [2.16, 2.62, 0.6], scale: 0.4, opacity: 0.52, speed: 1.15 },
  { text: ";", position: [-2.5, 1.35, 0.5], scale: 0.3, opacity: 0.44, speed: 0.8 },
  { text: "01", position: [2.52, 1.72, 0.5], scale: 0.34, opacity: 0.46, speed: 1.05 },
]

function samplePolyline(samples, u, target) {
  const scaled = clamp(u, 0, 1) * (samples.length - 1)
  const lower = Math.floor(scaled)
  const upper = Math.min(lower + 1, samples.length - 1)
  target.lerpVectors(samples[lower], samples[upper], scaled - lower)
  return target
}

/**
 * Procedural Three.js knowledge tree. Loaded lazily by KnowledgeTreeStage so
 * three.js never ships in the initial homepage bundle.
 */
export default function KnowledgeTree3D({ onReady, onError }) {
  const mountRef = useRef(null)

  useEffect(() => {
    const container = mountRef.current
    if (!container) return undefined

    const coarsePointer =
      typeof window.matchMedia === "function" && window.matchMedia("(pointer: coarse)").matches
    const cores = navigator.hardwareConcurrency || 8
    const lowPower = coarsePointer || window.innerWidth < 768 || cores <= 4

    let renderer
    try {
      renderer = new THREE.WebGLRenderer({
        antialias: !lowPower,
        alpha: true,
        powerPreference: "high-performance",
      })
    } catch (error) {
      onError?.(error)
      return undefined
    }

    const disposables = []
    const track = (resource) => {
      if (resource) disposables.push(resource)
      return resource
    }
    const rng = createRng(lowPower ? 91 : 7373)

    renderer.setClearColor(0x000000, 0)
    renderer.toneMapping = THREE.ACESFilmicToneMapping
    renderer.toneMappingExposure = 1.05
    renderer.outputColorSpace = THREE.SRGBColorSpace
    renderer.shadowMap.enabled = false

    const canvas = renderer.domElement
    canvas.setAttribute("aria-hidden", "true")
    canvas.style.display = "block"
    canvas.style.width = "100%"
    canvas.style.height = "100%"
    container.appendChild(canvas)

    const scene = new THREE.Scene()
    const camera = new THREE.PerspectiveCamera(35, 1, 0.1, 60)
    camera.position.set(0, CAMERA_Y, CAMERA_Z)
    camera.lookAt(0, 0.35, 0)

    /* ----------------------------- Lighting ----------------------------- */
    const hemiLight = new THREE.HemisphereLight(0xf0fdf4, 0x14532d, 1.15)
    scene.add(hemiLight)

    const keyLight = new THREE.DirectionalLight(0xecfdf5, 2.2)
    keyLight.position.set(4.5, 7.5, 6)
    scene.add(keyLight)

    const rimLight = new THREE.DirectionalLight(0x4ade80, 1.0)
    rimLight.position.set(-6, 3.5, 2)
    scene.add(rimLight)

    const crownLight = new THREE.PointLight(0xa3e635, 9, 10, 2)
    crownLight.position.set(0.6, 2.4, 2.2)
    scene.add(crownLight)

    const rootLight = new THREE.PointLight(0x22c55e, 7, 9, 2)
    rootLight.position.set(0, -1.6, 2.2)
    scene.add(rootLight)

    /* ----------------------------- Textures ----------------------------- */
    const glowTexture = track(makeGlowTexture())
    const platformGlowTexture = track(makePlatformGlowTexture())
    const contactShadowTexture = track(makeContactShadowTexture())
    const badgeTexture = track(makeCodeBadgeTexture())

    /* ------------------------------ Groups ------------------------------ */
    const world = new THREE.Group()
    scene.add(world)

    const treeGroup = new THREE.Group()
    world.add(treeGroup)

    const platformGroup = new THREE.Group()
    world.add(platformGroup)

    const ringPivotA = new THREE.Group()
    const ringPivotB = new THREE.Group()
    ringPivotA.position.y = 0.28
    ringPivotB.position.y = 1.05
    world.add(ringPivotA, ringPivotB)

    const backdropSprite = new THREE.Sprite(
      track(
        new THREE.SpriteMaterial({
          map: glowTexture,
          color: 0x22c55e,
          transparent: true,
          opacity: 0.16,
          depthWrite: false,
          blending: THREE.NormalBlending,
          toneMapped: false,
        })
      )
    )
    backdropSprite.position.set(0, 0.8, -2.6)
    backdropSprite.scale.set(8.4, 8.4, 1)
    world.add(backdropSprite)

    /* ----------------------------- Materials ---------------------------- */
    const barkMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0x14532d,
        roughness: 0.78,
        metalness: 0.1,
        emissive: 0x052e16,
        emissiveIntensity: 0.35,
      })
    )
    const branchMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0x166534,
        roughness: 0.74,
        metalness: 0.08,
        emissive: 0x065f46,
        emissiveIntensity: 0.35,
      })
    )
    const rootMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0x0f3d24,
        roughness: 0.82,
        metalness: 0.08,
        emissive: 0x052e16,
        emissiveIntensity: 0.3,
      })
    )
    const foliageMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0xffffff,
        roughness: 0.7,
        metalness: 0.03,
        flatShading: true,
        emissive: 0x15803d,
        emissiveIntensity: 0.3,
      })
    )
    const speckMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0xffffff,
        roughness: 0.5,
        metalness: 0.05,
        flatShading: true,
        emissive: 0x84cc16,
        emissiveIntensity: 0.4,
      })
    )

    /* --------------------------- Tree geometry -------------------------- */
    const trunk = buildTrunk()
    const roots = buildRoots(rng)
    const branches = buildBranches(rng, { maxDepth: lowPower ? 2 : 3, lowPower })
    const foliageData = buildFoliage(rng, branches.tips, lowPower)

    if (trunk.geometry) {
      treeGroup.add(new THREE.Mesh(track(trunk.geometry), barkMaterial))
    }
    if (roots.geometry) {
      treeGroup.add(new THREE.Mesh(track(roots.geometry), rootMaterial))
    }
    if (branches.geometry) {
      treeGroup.add(new THREE.Mesh(track(branches.geometry), branchMaterial))
    }

    /* ------------------------------ Foliage ----------------------------- */
    const dummy = new THREE.Object3D()
    const foliageGeometry = track(new THREE.IcosahedronGeometry(1, 1))
    const foliageMesh = new THREE.InstancedMesh(foliageGeometry, foliageMaterial, foliageData.blobs.length)
    foliageData.blobs.forEach((blob, index) => {
      dummy.position.copy(blob.position)
      dummy.rotation.copy(blob.rotation)
      dummy.scale.copy(blob.scale)
      dummy.updateMatrix()
      foliageMesh.setMatrixAt(index, dummy.matrix)
      foliageMesh.setColorAt(index, blob.color)
    })
    foliageMesh.instanceMatrix.needsUpdate = true
    if (foliageMesh.instanceColor) foliageMesh.instanceColor.needsUpdate = true
    treeGroup.add(foliageMesh)

    const speckGeometry = track(new THREE.OctahedronGeometry(1, 0))
    const speckMesh = new THREE.InstancedMesh(speckGeometry, speckMaterial, foliageData.specks.length)
    foliageData.specks.forEach((speck, index) => {
      dummy.position.copy(speck.position)
      dummy.rotation.copy(speck.rotation)
      dummy.scale.setScalar(speck.scale)
      dummy.updateMatrix()
      speckMesh.setMatrixAt(index, dummy.matrix)
      speckMesh.setColorAt(index, speck.color)
    })
    speckMesh.instanceMatrix.needsUpdate = true
    if (speckMesh.instanceColor) speckMesh.instanceColor.needsUpdate = true
    treeGroup.add(speckMesh)

    /* --------------------------- Glowing nodes -------------------------- */
    const nodePositions = branches.forkPoints.slice(0, lowPower ? 9 : 16).map((point) => point.clone())
    const maxNodes = lowPower ? 11 : 20
    const tipStep = Math.max(1, Math.floor(branches.tips.length / 6))
    for (let i = 0; i < branches.tips.length && nodePositions.length < maxNodes; i += tipStep) {
      nodePositions.push(branches.tips[i].clone())
    }

    const nodeGeometry = track(new THREE.SphereGeometry(1, 10, 8))
    const coreMaterial = track(
      new THREE.MeshBasicMaterial({
        color: 0xf7fee7,
        transparent: true,
        depthTest: false,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const nodes = nodePositions.map((position, index) => {
      const size = 0.036 + rng() * 0.022
      const core = new THREE.Mesh(nodeGeometry, coreMaterial)
      core.position.copy(position)
      core.scale.setScalar(size)
      core.renderOrder = 8
      treeGroup.add(core)

      const haloMaterial = track(
        new THREE.SpriteMaterial({
          map: glowTexture,
          color: index % 3 === 0 ? 0xa3e635 : 0x4ade80,
          transparent: true,
          opacity: 0.7,
          blending: THREE.AdditiveBlending,
          depthTest: false,
          depthWrite: false,
          toneMapped: false,
        })
      )
      const halo = new THREE.Sprite(haloMaterial)
      halo.position.copy(position)
      halo.renderOrder = 6
      const baseHalo = 0.62 + rng() * 0.32
      halo.scale.setScalar(baseHalo)
      treeGroup.add(halo)

      return {
        core,
        halo,
        haloMaterial,
        size,
        baseHalo,
        phase: rng() * TAU,
        speed: 1.1 + rng() * 1.5,
      }
    })

    /* ------------------------ Energy veins and pulses ------------------- */
    const veinMaterial = track(
      new THREE.MeshBasicMaterial({
        color: 0x4ade80,
        transparent: true,
        opacity: 0.4,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const trunkVein = new THREE.Mesh(
      track(new THREE.TubeGeometry(trunk.surfaceCurve, 44, 0.022, 5, false)),
      veinMaterial
    )
    treeGroup.add(trunkVein)
    branches.branchCurves.forEach((curve) => {
      const vein = new THREE.Mesh(
        track(new THREE.TubeGeometry(curve, 18, 0.014, 4, false)),
        veinMaterial
      )
      treeGroup.add(vein)
    })

    const pulseSpecs = []
    const addPulse = (curve, { color, scale, speed, offset, strength }) => {
      const samples = curve.getSpacedPoints(36)
      const material = track(
        new THREE.SpriteMaterial({
          map: glowTexture,
          color,
          transparent: true,
          opacity: 0,
          blending: THREE.AdditiveBlending,
          depthTest: false,
          depthWrite: false,
          toneMapped: false,
        })
      )
      const sprite = new THREE.Sprite(material)
      sprite.scale.setScalar(scale)
      sprite.renderOrder = 5
      treeGroup.add(sprite)
      pulseSpecs.push({ sprite, material, samples, speed, offset, scale, strength })
    }
    roots.pulseCurves.forEach((curve, index) => {
      addPulse(curve, {
        color: 0x86efac,
        scale: 0.34,
        speed: 0.2,
        offset: index * 0.34 + 0.08,
        strength: 0.8,
      })
    })
    addPulse(trunk.surfaceCurve, { color: 0xd9f99d, scale: 0.58, speed: 0.16, offset: 0.18, strength: 0.95 })
    addPulse(trunk.surfaceCurve, { color: 0x86efac, scale: 0.46, speed: 0.16, offset: 0.68, strength: 0.85 })
    branches.branchCurves.forEach((curve, index) => {
      addPulse(curve, {
        color: index % 2 === 0 ? 0xa3e635 : 0x86efac,
        scale: 0.42,
        speed: 0.25 + rng() * 0.1,
        offset: rng(),
        strength: 0.82,
      })
    })

    /* ------------------------- Coding emblem ---------------------------- */
    const badgeMaterial = track(
      new THREE.SpriteMaterial({
        map: badgeTexture,
        transparent: true,
        depthWrite: false,
        opacity: 0.96,
        toneMapped: false,
      })
    )
    const badge = new THREE.Sprite(badgeMaterial)
    badge.position.set(0.01, -0.78, 0.43)
    badge.scale.setScalar(0.66)
    badge.renderOrder = 3
    treeGroup.add(badge)

    const badgeGlowMaterial = track(
      new THREE.SpriteMaterial({
        map: badgeTexture,
        color: 0x84cc16,
        transparent: true,
        opacity: 0.32,
        blending: THREE.AdditiveBlending,
        depthTest: false,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const badgeGlow = new THREE.Sprite(badgeGlowMaterial)
    badgeGlow.position.copy(badge.position)
    badgeGlow.scale.setScalar(0.95)
    badgeGlow.renderOrder = 4
    treeGroup.add(badgeGlow)

    const glyphs = GLYPHS.map((glyph) => {
      const map = track(makeGlyphTexture(glyph.text))
      const material = track(
        new THREE.SpriteMaterial({
          map,
          transparent: true,
          opacity: glyph.opacity,
          depthTest: false,
          depthWrite: false,
          toneMapped: false,
        })
      )
      const sprite = new THREE.Sprite(material)
      sprite.position.set(...glyph.position)
      sprite.scale.setScalar(glyph.scale)
      sprite.renderOrder = 4
      treeGroup.add(sprite)
      return { sprite, material, baseOpacity: glyph.opacity, phase: rng() * TAU, speed: glyph.speed }
    })

    /* ------------------------- Glowing platform ------------------------- */
    const platformBaseMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0x0c3b22,
        roughness: 0.5,
        metalness: 0.35,
        emissive: 0x16a34a,
        emissiveIntensity: 0.28,
        transparent: true,
        opacity: 0.96,
      })
    )
    const platformBase = new THREE.Mesh(
      track(new THREE.CylinderGeometry(1.86, 1.98, 0.14, 56, 1, false)),
      platformBaseMaterial
    )
    platformBase.position.y = PLATFORM_Y - 0.07
    platformGroup.add(platformBase)

    const rimMaterial = track(
      new THREE.MeshBasicMaterial({
        color: 0x86efac,
        transparent: true,
        opacity: 0.85,
        toneMapped: false,
      })
    )
    const rim = new THREE.Mesh(track(new THREE.TorusGeometry(1.86, 0.016, 6, 96)), rimMaterial)
    rim.rotation.x = Math.PI / 2
    rim.position.y = PLATFORM_Y + 0.006
    platformGroup.add(rim)

    const outerRimMaterial = track(
      new THREE.MeshBasicMaterial({
        color: 0x84cc16,
        transparent: true,
        opacity: 0.5,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const outerRim = new THREE.Mesh(track(new THREE.TorusGeometry(2.18, 0.011, 6, 96)), outerRimMaterial)
    outerRim.rotation.x = Math.PI / 2
    outerRim.position.y = PLATFORM_Y - 0.012
    platformGroup.add(outerRim)

    const shadowPlane = new THREE.Mesh(
      track(new THREE.PlaneGeometry(3.4, 3.4)),
      track(
        new THREE.MeshBasicMaterial({
          map: contactShadowTexture,
          transparent: true,
          depthWrite: false,
          opacity: 0.9,
        })
      )
    )
    shadowPlane.rotation.x = -Math.PI / 2
    shadowPlane.scale.set(1, 0.68, 1)
    shadowPlane.position.y = PLATFORM_Y + 0.008
    platformGroup.add(shadowPlane)

    const platformHaloMaterial = track(
      new THREE.MeshBasicMaterial({
        map: platformGlowTexture,
        transparent: true,
        depthWrite: false,
        opacity: 0.6,
        toneMapped: false,
      })
    )
    const platformHalo = new THREE.Mesh(track(new THREE.PlaneGeometry(5.6, 5.6)), platformHaloMaterial)
    platformHalo.rotation.x = -Math.PI / 2
    platformHalo.scale.set(1, 0.64, 1)
    platformHalo.position.y = PLATFORM_Y - 0.016
    platformGroup.add(platformHalo)

    const topGlowMaterial = track(
      new THREE.MeshBasicMaterial({
        map: platformGlowTexture,
        color: 0x4ade80,
        transparent: true,
        depthWrite: false,
        opacity: 0.35,
        blending: THREE.AdditiveBlending,
        toneMapped: false,
      })
    )
    const topGlow = new THREE.Mesh(track(new THREE.PlaneGeometry(3.4, 3.4)), topGlowMaterial)
    topGlow.rotation.x = -Math.PI / 2
    topGlow.scale.set(1, 0.62, 1)
    topGlow.position.y = PLATFORM_Y + 0.012
    platformGroup.add(topGlow)

    /* --------------------------- Energy rings --------------------------- */
    const ringGeometryA = track(new THREE.TorusGeometry(2.72, 0.014, 6, lowPower ? 72 : 128))
    const ringMaterialA = track(
      new THREE.MeshBasicMaterial({
        color: 0x4ade80,
        transparent: true,
        opacity: 0.45,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const ringA = new THREE.Mesh(ringGeometryA, ringMaterialA)
    ringA.rotation.set(Math.PI / 2 + 0.16, 0.12, 0)
    ringPivotA.add(ringA)

    const ringGeometryB = track(new THREE.TorusGeometry(2.24, 0.011, 6, lowPower ? 64 : 112))
    const ringMaterialB = track(
      new THREE.MeshBasicMaterial({
        color: 0xa3e635,
        transparent: true,
        opacity: 0.34,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const ringB = new THREE.Mesh(ringGeometryB, ringMaterialB)
    ringB.rotation.set(Math.PI / 2 - 0.28, 0.2, 0.16)
    ringPivotB.add(ringB)

    const ringBeads = []
    const addRingBead = (parent, radius, angle) => {
      const material = track(
        new THREE.SpriteMaterial({
          map: glowTexture,
          color: 0xd9f99d,
          transparent: true,
          opacity: 0.8,
          blending: THREE.AdditiveBlending,
          depthTest: false,
          depthWrite: false,
          toneMapped: false,
        })
      )
      const bead = new THREE.Sprite(material)
      bead.position.set(Math.cos(angle) * radius, Math.sin(angle) * radius, 0)
      bead.scale.setScalar(0.42)
      bead.renderOrder = 5
      parent.add(bead)
      ringBeads.push({ bead, material, phase: rng() * TAU })
    }
    addRingBead(ringA, 2.72, 0.3)
    addRingBead(ringA, 2.72, 2.4)
    addRingBead(ringA, 2.72, 4.4)
    addRingBead(ringB, 2.24, 1.2)
    addRingBead(ringB, 2.24, 3.8)

    /* -------------------------- Floating leaves ------------------------- */
    const leafShape = new THREE.Shape()
    leafShape.moveTo(0, 0)
    leafShape.bezierCurveTo(0.16, 0.3, 0.62, 0.38, 0.98, 0)
    leafShape.bezierCurveTo(0.66, -0.34, 0.2, -0.28, 0, 0)
    const leafGeometry = track(new THREE.ShapeGeometry(leafShape, 10))
    const leafMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0xffffff,
        roughness: 0.55,
        metalness: 0.05,
        side: THREE.DoubleSide,
        emissive: 0x16a34a,
        emissiveIntensity: 0.35,
      })
    )
    const leafCount = lowPower ? 7 : 13
    const leafMesh = new THREE.InstancedMesh(leafGeometry, leafMaterial, leafCount)
    leafMesh.frustumCulled = false
    const leafSeeds = []
    for (let i = 0; i < leafCount; i += 1) {
      const seed = {
        angle: rng() * TAU,
        radius: 2.15 + rng() * 0.6,
        y: -1.2 + rng() * 4.1,
        phase: rng() * TAU,
        drift: (rng() < 0.5 ? -1 : 1) * (0.08 + rng() * 0.12),
        bob: 0.25 + rng() * 0.3,
        spin: (rng() < 0.5 ? -1 : 1) * (0.3 + rng() * 0.45),
        scale: 0.14 + rng() * 0.08,
      }
      leafSeeds.push(seed)
      leafMesh.setColorAt(i, new THREE.Color(LEAF_COLORS[i % LEAF_COLORS.length]))
    }
    if (leafMesh.instanceColor) leafMesh.instanceColor.needsUpdate = true
    world.add(leafMesh)

    /* ------------------------- Ambient particles ------------------------ */
    const particleCount = lowPower ? 42 : 110
    const particlePositions = new Float32Array(particleCount * 3)
    const particleColors = new Float32Array(particleCount * 3)
    const particleSeeds = []
    for (let i = 0; i < particleCount; i += 1) {
      const baseX = (rng() - 0.5) * 6.2
      const baseY = -2.3 + rng() * 6.1
      const baseZ = -1.8 + rng() * 4.2
      particlePositions[i * 3] = baseX
      particlePositions[i * 3 + 1] = baseY
      particlePositions[i * 3 + 2] = baseZ
      const color = new THREE.Color(PARTICLE_COLORS[i % PARTICLE_COLORS.length])
      particleColors[i * 3] = color.r
      particleColors[i * 3 + 1] = color.g
      particleColors[i * 3 + 2] = color.b
      particleSeeds.push({
        baseX,
        baseY,
        baseZ,
        phase: rng() * TAU,
        speed: 0.18 + rng() * 0.3,
        ampX: 0.16 + rng() * 0.3,
        ampY: 0.2 + rng() * 0.36,
        ampZ: 0.12 + rng() * 0.24,
      })
    }
    const particleGeometry = track(new THREE.BufferGeometry())
    particleGeometry.setAttribute("position", new THREE.BufferAttribute(particlePositions, 3))
    particleGeometry.setAttribute("color", new THREE.BufferAttribute(particleColors, 3))
    const particleMaterial = track(
      new THREE.PointsMaterial({
        size: lowPower ? 0.065 : 0.055,
        map: glowTexture,
        vertexColors: true,
        transparent: true,
        opacity: 0.85,
        depthWrite: false,
        blending: THREE.NormalBlending,
        sizeAttenuation: true,
        alphaTest: 0.02,
        toneMapped: false,
      })
    )
    const particles = new THREE.Points(particleGeometry, particleMaterial)
    particles.frustumCulled = false
    world.add(particles)

    /* --------------------------- Lifecycle ------------------------------ */
    let running = false
    let rafId = 0
    let lastTime = 0
    let elapsed = 0
    let inView = true
    let dark = document.documentElement.dataset.theme === "dark"
    let glowFactor = dark ? 1 : 0.68
    const motionQuery =
      typeof window.matchMedia === "function"
        ? window.matchMedia("(prefers-reduced-motion: reduce)")
        : null
    let reduced = Boolean(motionQuery?.matches)
    let targetX = 0
    let targetY = 0
    let mouseX = 0
    let mouseY = 0

    const tmpPoint = new THREE.Vector3()

    const update = (time, delta) => {
      treeGroup.position.y = reduced ? 0 : Math.sin(time * 0.55) * 0.06
      treeGroup.rotation.z = reduced ? 0 : Math.sin(time * 0.32) * 0.007

      if (delta > 0) {
        const ease = Math.min(1, delta * 3.2)
        mouseX += (targetX - mouseX) * ease
        mouseY += (targetY - mouseY) * ease
      }
      camera.position.x = reduced ? 0 : mouseX * 0.5
      camera.position.y = CAMERA_Y - (reduced ? 0 : mouseY * 0.24)
      camera.lookAt(0, 0.35, 0)

      const breathe = 0.5 + 0.5 * Math.sin(time * 0.9)
      barkMaterial.emissiveIntensity = (dark ? 0.42 : 0.22) + breathe * (dark ? 0.1 : 0.05)
      branchMaterial.emissiveIntensity = (dark ? 0.46 : 0.24) + breathe * (dark ? 0.12 : 0.06)
      rootMaterial.emissiveIntensity = (dark ? 0.36 : 0.18) + breathe * (dark ? 0.08 : 0.04)
      foliageMaterial.emissiveIntensity = (dark ? 0.4 : 0.19) + Math.sin(time * 0.6) * 0.04
      speckMaterial.emissiveIntensity = dark ? 0.78 : 0.36
      leafMaterial.emissiveIntensity = dark ? 0.5 : 0.28

      nodes.forEach((node) => {
        const pulse = 0.5 + 0.5 * Math.sin(time * node.speed + node.phase)
        node.core.scale.setScalar(node.size * (0.82 + 0.42 * pulse))
        node.halo.scale.setScalar(node.baseHalo * (0.84 + 0.34 * pulse))
        node.haloMaterial.opacity = (0.42 + 0.45 * pulse) * glowFactor
      })

      pulseSpecs.forEach((pulse) => {
        const u = (((time * pulse.speed + pulse.offset) % 1) + 1) % 1
        samplePolyline(pulse.samples, u, tmpPoint)
        pulse.sprite.position.copy(tmpPoint)
        const fade = Math.sin(Math.PI * u)
        pulse.material.opacity = fade * pulse.strength * glowFactor
        pulse.sprite.scale.setScalar(pulse.scale * (0.8 + 0.28 * fade))
      })

      ringPivotA.rotation.y = time * 0.16
      ringPivotB.rotation.y = -time * 0.12
      ringPivotA.rotation.z = Math.sin(time * 0.32) * 0.045
      ringPivotB.rotation.z = Math.sin(time * 0.27 + 1.2) * 0.05
      ringMaterialA.opacity = (dark ? 0.46 : 0.36) * (0.75 + 0.25 * Math.sin(time * 0.8))
      ringMaterialB.opacity = (dark ? 0.34 : 0.26) * (0.72 + 0.28 * Math.sin(time * 0.7 + 1.4))
      ringBeads.forEach(({ material, phase }) => {
        material.opacity = (0.55 + 0.35 * (0.5 + 0.5 * Math.sin(time * 1.3 + phase))) * glowFactor
      })

      platformHaloMaterial.opacity = (dark ? 0.76 : 0.48) * (0.78 + 0.18 * Math.sin(time * 1.1))
      topGlowMaterial.opacity = (dark ? 0.5 : 0.3) * (0.72 + 0.25 * Math.sin(time * 1.35))
      rimMaterial.opacity = (dark ? 0.92 : 0.78) * (0.82 + 0.18 * Math.sin(time * 1.2))
      outerRimMaterial.opacity = (dark ? 0.58 : 0.42) * (0.75 + 0.25 * Math.sin(time * 1.05 + 0.8))

      const badgePulse = 0.5 + 0.5 * Math.sin(time * 1.5)
      badge.scale.setScalar(0.64 + 0.035 * badgePulse)
      badgeMaterial.opacity = 0.88 + 0.08 * badgePulse
      badgeGlowMaterial.opacity = (0.26 + 0.22 * badgePulse) * glowFactor

      glyphs.forEach((glyph) => {
        glyph.material.opacity =
          glyph.baseOpacity *
          (0.68 + 0.32 * Math.sin(time * glyph.speed + glyph.phase)) *
          (dark ? 1 : 0.85)
      })

      for (let i = 0; i < leafSeeds.length; i += 1) {
        const seed = leafSeeds[i]
        const angle = seed.angle + (reduced ? 0 : time * seed.drift)
        dummy.position.set(
          Math.cos(angle) * seed.radius,
          seed.y + (reduced ? 0 : Math.sin(time * 0.6 + seed.phase) * seed.bob),
          Math.sin(angle) * seed.radius * 0.68
        )
        if (reduced) {
          dummy.rotation.set(seed.phase, seed.phase * 1.3, 0)
        } else {
          dummy.rotation.set(
            time * seed.spin + seed.phase,
            time * seed.spin * 0.7 + seed.phase * 1.3,
            Math.sin(time * 0.5 + seed.phase) * 0.9
          )
        }
        dummy.scale.setScalar(seed.scale)
        dummy.updateMatrix()
        leafMesh.setMatrixAt(i, dummy.matrix)
      }
      leafMesh.instanceMatrix.needsUpdate = true

      const positionAttribute = particleGeometry.getAttribute("position")
      for (let i = 0; i < particleSeeds.length; i += 1) {
        const seed = particleSeeds[i]
        const t = reduced ? 0 : time
        positionAttribute.array[i * 3] = seed.baseX + Math.sin(t * seed.speed + seed.phase) * seed.ampX
        positionAttribute.array[i * 3 + 1] =
          seed.baseY + Math.sin(t * seed.speed * 0.72 + seed.phase * 1.7) * seed.ampY
        positionAttribute.array[i * 3 + 2] =
          seed.baseZ + Math.cos(t * seed.speed * 0.6 + seed.phase) * seed.ampZ
      }
      positionAttribute.needsUpdate = true
    }

    const applyTheme = () => {
      dark = document.documentElement.dataset.theme === "dark"
      glowFactor = dark ? 1 : 0.68
      renderer.toneMappingExposure = dark ? 1.0 : 1.08
      hemiLight.intensity = dark ? 0.95 : 1.25
      keyLight.intensity = dark ? 2.0 : 2.35
      rimLight.intensity = dark ? 1.15 : 0.75
      crownLight.intensity = dark ? 11 : 8
      rootLight.intensity = dark ? 9 : 6
      backdropSprite.material.opacity = dark ? 0.26 : 0.14
      platformBaseMaterial.opacity = dark ? 0.97 : 0.94
      veinMaterial.opacity = dark ? 0.42 : 0.34
      if (!running) {
        update(elapsed, 0)
        renderer.render(scene, camera)
      }
    }

    const resize = () => {
      const width = Math.max(1, container.clientWidth)
      const height = Math.max(1, container.clientHeight)
      const aspect = width / height
      renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, lowPower ? 1.5 : 2))
      renderer.setSize(width, height, false)
      camera.aspect = aspect
      camera.position.z = CAMERA_Z * (aspect < 0.95 ? clamp(0.95 / aspect, 1, 1.22) : 1)
      camera.updateProjectionMatrix()
      if (!running) renderer.render(scene, camera)
    }

    const shouldRun = () => !reduced && inView && !document.hidden

    const tick = (now) => {
      if (!running) return
      rafId = requestAnimationFrame(tick)
      const delta = Math.min(0.05, Math.max(0.001, (now - lastTime) / 1000))
      lastTime = now
      elapsed += delta
      update(elapsed, delta)
      renderer.render(scene, camera)
    }

    const start = () => {
      if (running || !shouldRun()) return
      running = true
      lastTime = performance.now()
      rafId = requestAnimationFrame(tick)
    }

    const stop = () => {
      running = false
      if (rafId) {
        cancelAnimationFrame(rafId)
        rafId = 0
      }
    }

    const onPointerMove = (event) => {
      if (reduced || event.pointerType === "touch") return
      const rect = container.getBoundingClientRect()
      if (rect.width === 0 || rect.height === 0) return
      targetX = clamp(((event.clientX - rect.left) / rect.width) * 2 - 1, -1, 1)
      targetY = clamp(((event.clientY - rect.top) / rect.height) * 2 - 1, -1, 1)
    }
    const onPointerLeave = () => {
      targetX = 0
      targetY = 0
    }
    const onWindowResize = () => {
      resize()
    }
    const onVisibilityChange = () => {
      if (document.hidden) stop()
      else start()
    }
    const onMotionChange = (event) => {
      reduced = event.matches
      if (reduced) {
        stop()
        elapsed = 0
        targetX = 0
        targetY = 0
        mouseX = 0
        mouseY = 0
        update(0, 0)
        renderer.render(scene, camera)
      } else {
        start()
      }
    }
    const onContextLost = (event) => {
      event.preventDefault()
      stop()
      onError?.(new Error("WebGL context lost"))
    }

    window.addEventListener("pointermove", onPointerMove, { passive: true })
    container.addEventListener("pointerleave", onPointerLeave)
    window.addEventListener("resize", onWindowResize)
    document.addEventListener("visibilitychange", onVisibilityChange)
    canvas.addEventListener("webglcontextlost", onContextLost, false)
    if (motionQuery?.addEventListener) motionQuery.addEventListener("change", onMotionChange)
    else if (motionQuery?.addListener) motionQuery.addListener(onMotionChange)

    const themeObserver = new MutationObserver(() => applyTheme())
    themeObserver.observe(document.documentElement, {
      attributes: true,
      attributeFilter: ["data-theme"],
    })

    let intersectionObserver = null
    if (typeof IntersectionObserver !== "undefined") {
      intersectionObserver = new IntersectionObserver(
        (entries) => {
          inView = entries.some((entry) => entry.isIntersecting)
          if (inView) start()
          else stop()
        },
        { threshold: 0.02 }
      )
      intersectionObserver.observe(container)
    }

    let resizeObserver = null
    if (typeof ResizeObserver !== "undefined") {
      resizeObserver = new ResizeObserver(() => {
        resize()
        if (!running) {
          update(elapsed, 0)
          renderer.render(scene, camera)
        }
      })
      resizeObserver.observe(container)
    }

    resize()
    update(0, 0)
    applyTheme()
    renderer.render(scene, camera)
    onReady?.()
    start()

    return () => {
      stop()
      window.removeEventListener("pointermove", onPointerMove)
      container.removeEventListener("pointerleave", onPointerLeave)
      window.removeEventListener("resize", onWindowResize)
      document.removeEventListener("visibilitychange", onVisibilityChange)
      canvas.removeEventListener("webglcontextlost", onContextLost, false)
      if (motionQuery?.removeEventListener) motionQuery.removeEventListener("change", onMotionChange)
      else if (motionQuery?.removeListener) motionQuery.removeListener(onMotionChange)
      themeObserver.disconnect()
      intersectionObserver?.disconnect()
      resizeObserver?.disconnect()
      leafMesh.dispose?.()
      disposables.forEach((resource) => {
        try {
          resource.dispose?.()
        } catch {
          // Ignore cleanup errors from already-disposed GPU resources.
        }
      })
      try {
        renderer.dispose()
      } catch {
        // Ignore renderer disposal errors.
      }
      if (canvas.parentNode === container) container.removeChild(canvas)
    }
  }, [onError, onReady])

  return <div ref={mountRef} className="kt-tree-mount" aria-hidden="true" />
}
