import { useEffect, useRef } from "react"
import * as THREE from "three"
import { RoomEnvironment } from "three/addons/environments/RoomEnvironment.js"
import {
  makeBarkTexture,
  makeCodeBadgeTexture,
  makeContactShadowTexture,
  makeFloorReflectionTexture,
  makeGlowTexture,
  makeLeafClusterTexture,
  makeLeafTexture,
  makeMossGroundTexture,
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
const CAMERA_Y = 0.42
const CAMERA_Z = 13.0
const PLATFORM_Y = -2.12

// Strict Green + White palette
const LEAF_COLORS = [0x86efac, 0xa3e635, 0x4ade80, 0x22c55e, 0xdcfce7, 0x16a34a]
const PARTICLE_COLORS = [0x86efac, 0xa3e635, 0x4ade80, 0xecfdf5, 0x84cc16]

function samplePolyline(samples, u, target) {
  const scaled = clamp(u, 0, 1) * (samples.length - 1)
  const lower = Math.floor(scaled)
  const upper = Math.min(lower + 1, samples.length - 1)
  target.lerpVectors(samples[lower], samples[upper], scaled - lower)
  return target
}

function detectSoftwareWebGL() {
  if (typeof document === "undefined") return false
  try {
    const gl = document.createElement("canvas").getContext("webgl2")
    if (!gl) return true
    const ext = gl.getExtension("WEBGL_debug_renderer_info")
    const param = ext ? ext.UNMASKED_RENDERER_WEBGL : gl.RENDERER
    const gpu = String(gl.getParameter(param) || "")
    gl.getExtension("WEBGL_lose_context")?.loseContext()
    return /SwiftShader|llvmpipe|softpipe|Software|Basic Render/i.test(gpu)
  } catch {
    return false
  }
}

/** Builds a graceful helical curve wrapping up from the roots around the trunk front. */
function buildTrunkSpiralCurve() {
  const pts = []
  const steps = 42
  for (let i = 0; i <= steps; i += 1) {
    const t = i / steps
    const angle = -2.1 + t * Math.PI * 2.2
    const radius = 1.18 - t * 0.5 + Math.sin(t * Math.PI) * 0.08
    const y = -2.02 + t * 1.98
    pts.push(new THREE.Vector3(Math.cos(angle) * radius, y, Math.sin(angle) * radius + 0.04))
  }
  return new THREE.CatmullRomCurve3(pts)
}

/**
 * Procedural Three.js Knowledge Tree centerpiece featuring a lush wide emerald
 * canopy, sculpted gnarled trunk & roots nestled in mossy tufts and stones,
 * borderless glowing `</>` trunk mark, spiraling emerald-lime energy ribbon,
 * delicate orbital aura rings, and concentric glowing floor rings with reflection.
 */
export default function KnowledgeTree3D({ onReady, onError }) {
  const mountRef = useRef(null)

  useEffect(() => {
    const container = mountRef.current
    if (!container) return undefined

    const isSoftwareGl = detectSoftwareWebGL()
    const coarsePointer =
      typeof window.matchMedia === "function" && window.matchMedia("(pointer: coarse)").matches
    const cores = navigator.hardwareConcurrency || 8
    const lowPower = coarsePointer || window.innerWidth < 768 || cores <= 4

    let renderer
    try {
      renderer = new THREE.WebGLRenderer({
        antialias: !isSoftwareGl && !lowPower,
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
    const maxAnisotropy = Math.min(renderer.capabilities.getMaxAnisotropy?.() || 1, 8)
    const rng = createRng(lowPower ? 91 : 7373)

    renderer.setClearColor(0x000000, 0)
    renderer.toneMapping = THREE.ACESFilmicToneMapping
    renderer.toneMappingExposure = 0.96
    renderer.outputColorSpace = THREE.SRGBColorSpace
    renderer.shadowMap.enabled = false

    const canvas = renderer.domElement
    canvas.setAttribute("aria-hidden", "true")
    canvas.style.display = "block"
    canvas.style.width = "100%"
    canvas.style.height = "100%"
    container.appendChild(canvas)

    const scene = new THREE.Scene()

    // Studio environment map for crisp metallic/glass highlights on cap & tassel
    const pmrem = new THREE.PMREMGenerator(renderer)
    const envTarget = pmrem.fromScene(new RoomEnvironment(), 0.04)
    scene.environment = envTarget.texture
    track(envTarget)
    pmrem.dispose()

    const camera = new THREE.PerspectiveCamera(35, 1, 0.1, 60)
    camera.position.set(0, CAMERA_Y, CAMERA_Z)
    camera.lookAt(0, 0.24, 0)

    /* ----------------------------- Lighting ----------------------------- */
    const hemiLight = new THREE.HemisphereLight(0xecfdf5, 0x022c22, 0.82)
    scene.add(hemiLight)

    const keyLight = new THREE.DirectionalLight(0xf7fee7, 1.75)
    keyLight.position.set(4.8, 8.2, 6.4)
    scene.add(keyLight)

    const rimLight = new THREE.DirectionalLight(0x22c55e, 1.05)
    rimLight.position.set(-6.2, 4.0, 2.5)
    scene.add(rimLight)

    const crownLight = new THREE.PointLight(0x84cc16, 5.2, 11, 2)
    crownLight.position.set(0.4, 2.7, 2.8)
    scene.add(crownLight)

    const rootLight = new THREE.PointLight(0x16a34a, 5.4, 9, 2)
    rootLight.position.set(0, -1.5, 2.6)
    scene.add(rootLight)

    /* ----------------------------- Textures ----------------------------- */
    const glowTexture = track(makeGlowTexture(maxAnisotropy))
    const leafTexture = track(makeLeafTexture(maxAnisotropy))
    const leafClusterTexture = track(makeLeafClusterTexture(maxAnisotropy))
    const mossGroundTexture = track(makeMossGroundTexture(maxAnisotropy))
    const platformGlowTexture = track(makePlatformGlowTexture(maxAnisotropy))
    const contactShadowTexture = track(makeContactShadowTexture(maxAnisotropy))
    const floorReflectionTexture = track(makeFloorReflectionTexture(maxAnisotropy))
    const badgeTexture = track(makeCodeBadgeTexture(maxAnisotropy))
    const barkTexture = track(makeBarkTexture(maxAnisotropy))

    /* ------------------------------ Groups ------------------------------ */
    const world = new THREE.Group()
    world.position.y = -0.42
    scene.add(world)

    const treeGroup = new THREE.Group()
    world.add(treeGroup)

    const platformGroup = new THREE.Group()
    world.add(platformGroup)

    const ringPivotA = new THREE.Group()
    const ringPivotB = new THREE.Group()
    ringPivotA.position.y = 0.45
    ringPivotB.position.y = 1.25
    world.add(ringPivotA, ringPivotB)

    const backdropSprite = new THREE.Sprite(
      track(
        new THREE.SpriteMaterial({
          map: glowTexture,
          color: 0x4ade80,
          transparent: true,
          opacity: 0.2,
          depthWrite: false,
          blending: THREE.NormalBlending,
          toneMapped: false,
        })
      )
    )
    backdropSprite.position.set(0, 0.95, -2.8)
    backdropSprite.scale.set(9.8, 9.8, 1)
    world.add(backdropSprite)

    /* ----------------------------- Materials ---------------------------- */
    const barkMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0xffffff,
        map: barkTexture,
        roughness: 0.92,
        metalness: 0.02,
        emissive: 0x022c22,
        emissiveIntensity: 0.2,
        envMapIntensity: 0.22,
      })
    )
    const branchMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0x0d5c34,
        roughness: 0.86,
        metalness: 0.02,
        emissive: 0x052e16,
        emissiveIntensity: 0.18,
        envMapIntensity: 0.22,
      })
    )
    const rootMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0x083b22,
        roughness: 0.92,
        metalness: 0.02,
        emissive: 0x022c22,
        emissiveIntensity: 0.16,
        envMapIntensity: 0.2,
      })
    )
    const foliageMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0xffffff,
        roughness: 0.95,
        metalness: 0.0,
        flatShading: true,
        emissive: 0x022c22,
        emissiveIntensity: 0.14,
        envMapIntensity: 0.15,
      })
    )
    const canopyLeafMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0xffffff,
        map: leafClusterTexture,
        alphaTest: 0.36,
        side: THREE.DoubleSide,
        roughness: 0.72,
        metalness: 0.0,
        emissive: 0x064e3b,
        emissiveIntensity: 0.18,
        envMapIntensity: 0.2,
      })
    )
    const speckMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0xffffff,
        roughness: 0.45,
        metalness: 0.02,
        emissive: 0x65a30d,
        emissiveIntensity: 0.42,
        envMapIntensity: 0.25,
      })
    )

    /* --------------------------- Tree geometry -------------------------- */
    const trunk = buildTrunk()
    const roots = buildRoots(rng)
    const branches = buildBranches(rng, { maxDepth: lowPower ? 2 : 3, lowPower })
    const foliageData = buildFoliage(rng, branches.tips, lowPower)

    if (trunk.geometry) treeGroup.add(new THREE.Mesh(track(trunk.geometry), barkMaterial))
    if (roots.geometry) treeGroup.add(new THREE.Mesh(track(roots.geometry), rootMaterial))
    if (branches.geometry) treeGroup.add(new THREE.Mesh(track(branches.geometry), branchMaterial))

    // Soft feathered organic mossy ground pool cradling the spreading roots
    const mossMat = track(
      new THREE.MeshBasicMaterial({
        map: mossGroundTexture,
        transparent: true,
        depthWrite: false,
        opacity: 0.96,
      })
    )
    const mossMound = new THREE.Mesh(track(new THREE.PlaneGeometry(5.15, 5.15)), mossMat)
    mossMound.rotation.x = -Math.PI / 2
    mossMound.scale.set(1, 0.56, 1)
    mossMound.position.y = PLATFORM_Y + 0.014
    platformGroup.add(mossMound)

    const stoneMat = track(
      new THREE.MeshStandardMaterial({
        color: 0x064e3b,
        roughness: 0.72,
        metalness: 0.08,
        flatShading: true,
        envMapIntensity: 0.25,
      })
    )

    // Smooth dark-emerald stones nestled among the gnarled roots
    const stoneGeo = track(new THREE.DodecahedronGeometry(1, 0))
    const stoneCount = 12
    const stones = new THREE.InstancedMesh(stoneGeo, stoneMat, stoneCount)
    const stoneDummy = new THREE.Object3D()
    for (let i = 0; i < stoneCount; i += 1) {
      const a = (i / stoneCount) * TAU + rng() * 0.3
      const r = 1.05 + rng() * 0.85
      const s = 0.075 + rng() * 0.095
      stoneDummy.position.set(Math.cos(a) * r, PLATFORM_Y + s * 0.28, Math.sin(a) * r * 0.64)
      stoneDummy.rotation.set(rng() * 0.4, rng() * TAU, rng() * 0.4)
      stoneDummy.scale.set(s * (1 + rng() * 0.4), s * 0.56, s * (0.9 + rng() * 0.35))
      stoneDummy.updateMatrix()
      stones.setMatrixAt(i, stoneDummy.matrix)
    }
    stones.instanceMatrix.needsUpdate = true
    platformGroup.add(stones)

    // Soft botanical leafy bush tufts sprouting around the roots (instead of sharp cones)
    const tuftGeo = track(new THREE.PlaneGeometry(0.46, 0.46))
    const tuftMat = track(
      new THREE.MeshStandardMaterial({
        color: 0xffffff,
        map: leafClusterTexture,
        alphaTest: 0.36,
        side: THREE.DoubleSide,
        roughness: 0.78,
        metalness: 0.0,
        emissive: 0x052e16,
        emissiveIntensity: 0.16,
        envMapIntensity: 0.15,
      })
    )
    const tuftCount = lowPower ? 22 : 42
    const tufts = new THREE.InstancedMesh(tuftGeo, tuftMat, tuftCount)
    for (let i = 0; i < tuftCount; i += 1) {
      const a = rng() * TAU
      const r = 0.75 + rng() * 1.48
      const s = 0.62 + rng() * 0.68
      stoneDummy.position.set(Math.cos(a) * r, PLATFORM_Y + 0.14 * s, Math.sin(a) * r * 0.64)
      stoneDummy.rotation.set((rng() - 0.5) * 0.35, (rng() - 0.5) * 0.75, rng() * TAU)
      stoneDummy.scale.setScalar(s)
      stoneDummy.updateMatrix()
      tufts.setMatrixAt(i, stoneDummy.matrix)
      tufts.setColorAt(
        i,
        new THREE.Color(i % 4 === 0 ? 0xa3e635 : i % 3 === 0 ? 0x4ade80 : i % 2 === 0 ? 0x22c55e : 0x15803d)
      )
    }
    tufts.instanceMatrix.needsUpdate = true
    if (tufts.instanceColor) tufts.instanceColor.needsUpdate = true
    platformGroup.add(tufts)

    /* ------------------------------ Foliage ----------------------------- */
    const dummy = new THREE.Object3D()

    const foliageGeometry = track(new THREE.IcosahedronGeometry(1, 0))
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

    // Dense curved botanical multi-leaf cluster cards that sway naturally
    const clusterCardGeo = track(new THREE.PlaneGeometry(1, 1, 2, 2))
    const clusterPos = clusterCardGeo.attributes.position
    for (let i = 0; i < clusterPos.count; i += 1) {
      const x = clusterPos.getX(i)
      const y = clusterPos.getY(i)
      clusterPos.setZ(i, -(x * x + y * y) * 0.22)
    }
    clusterCardGeo.computeVertexNormals()

    const canopyLeafMesh = new THREE.InstancedMesh(
      clusterCardGeo,
      canopyLeafMaterial,
      foliageData.blades.length
    )
    canopyLeafMesh.frustumCulled = false
    foliageData.blades.forEach((blade, index) => {
      dummy.position.copy(blade.position)
      dummy.rotation.copy(blade.rotation)
      dummy.scale.setScalar(blade.scale)
      dummy.updateMatrix()
      canopyLeafMesh.setMatrixAt(index, dummy.matrix)
      canopyLeafMesh.setColorAt(index, blade.color)
    })
    canopyLeafMesh.instanceMatrix.needsUpdate = true
    if (canopyLeafMesh.instanceColor) canopyLeafMesh.instanceColor.needsUpdate = true
    treeGroup.add(canopyLeafMesh)

    const leafPlaneGeo = track(new THREE.PlaneGeometry(1, 0.72, 2, 1))
    const posAttr = leafPlaneGeo.attributes.position
    for (let i = 0; i < posAttr.count; i += 1) {
      const x = posAttr.getX(i)
      posAttr.setZ(i, -x * x * 0.24)
    }
    leafPlaneGeo.computeVertexNormals()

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

    /* ----------------- Spiraling Trunk Energy Ribbon -------------------- */
    const spiralCurve = buildTrunkSpiralCurve()
    const spiralGlowMat = track(
      new THREE.MeshBasicMaterial({
        color: 0x4ade80,
        transparent: true,
        opacity: 0.52,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const spiralCoreMat = track(
      new THREE.MeshBasicMaterial({
        color: 0xf7fee7,
        transparent: true,
        opacity: 0.88,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const spiralOuter = new THREE.Mesh(
      track(new THREE.TubeGeometry(spiralCurve, 84, 0.056, 8, false)),
      spiralGlowMat
    )
    const spiralInner = new THREE.Mesh(
      track(new THREE.TubeGeometry(spiralCurve, 84, 0.022, 6, false)),
      spiralCoreMat
    )
    treeGroup.add(spiralOuter, spiralInner)

    /* --------------------------- Glowing nodes -------------------------- */
    const nodePositions = branches.forkPoints.slice(0, lowPower ? 10 : 20).map((point) => point.clone())
    const maxNodes = lowPower ? 14 : 28
    const tipStep = Math.max(1, Math.floor(branches.tips.length / 9))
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
      const size = 0.035 + rng() * 0.022
      const core = new THREE.Mesh(nodeGeometry, coreMaterial)
      core.position.copy(position)
      core.scale.setScalar(size)
      core.renderOrder = 8
      treeGroup.add(core)

      const haloMaterial = track(
        new THREE.SpriteMaterial({
          map: glowTexture,
          color: index % 2 === 0 ? 0xa3e635 : 0x4ade80,
          transparent: true,
          opacity: 0.76,
          blending: THREE.AdditiveBlending,
          depthTest: false,
          depthWrite: false,
          toneMapped: false,
        })
      )
      const halo = new THREE.Sprite(haloMaterial)
      halo.position.copy(position)
      halo.renderOrder = 6
      const baseHalo = 0.6 + rng() * 0.32
      halo.scale.setScalar(baseHalo)
      treeGroup.add(halo)

      return {
        core,
        halo,
        haloMaterial,
        size,
        baseHalo,
        phase: rng() * TAU,
        speed: 1.25 + rng() * 1.35,
      }
    })

    /* ------------------------ Energy veins and pulses ------------------- */
    const trunkVeinMaterial = track(
      new THREE.MeshBasicMaterial({
        color: 0xbef264,
        transparent: true,
        opacity: 0.76,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        toneMapped: false,
      })
    )
    treeGroup.add(
      new THREE.Mesh(track(new THREE.TubeGeometry(trunk.surfaceCurve, 44, 0.028, 6, false)), trunkVeinMaterial)
    )
    trunk.sideVeins.forEach((curve, idx) => {
      treeGroup.add(
        new THREE.Mesh(
          track(new THREE.TubeGeometry(curve, 36, idx < 2 ? 0.02 : 0.014, 5, false)),
          trunkVeinMaterial
        )
      )
    })

    // Glowing roots veins wrapping down onto the platform
    roots.veinCurves.forEach((curve) => {
      treeGroup.add(
        new THREE.Mesh(track(new THREE.TubeGeometry(curve, 20, 0.018, 5, false)), trunkVeinMaterial)
      )
    })

    const branchVeinMaterials = branches.branchCurves.map(({ curve, depth }, index) => {
      const mat = track(
        new THREE.MeshBasicMaterial({
          color: index % 2 === 0 ? 0x4ade80 : 0xbef264,
          transparent: true,
          opacity: 0.62,
          blending: THREE.AdditiveBlending,
          depthWrite: false,
          toneMapped: false,
        })
      )
      const radius = depth === 0 ? 0.022 : 0.013
      treeGroup.add(new THREE.Mesh(track(new THREE.TubeGeometry(curve, 18, radius, 4, false)), mat))
      return { mat, depth, phase: index * 0.45 }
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
        color: 0xbef264,
        scale: 0.42,
        speed: 0.25,
        offset: index * 0.17,
        strength: 0.92,
      })
    })
    addPulse(trunk.surfaceCurve, { color: 0xd9f99d, scale: 0.72, speed: 0.22, offset: 0.14, strength: 0.98 })
    trunk.sideVeins.forEach((curve, i) => {
      addPulse(curve, { color: 0x86efac, scale: 0.46, speed: 0.24, offset: 0.2 + i * 0.26, strength: 0.86 })
    })
    addPulse(spiralCurve, { color: 0xf7fee7, scale: 0.62, speed: 0.28, offset: 0.08, strength: 1.0 })
    addPulse(spiralCurve, { color: 0x86efac, scale: 0.46, speed: 0.28, offset: 0.58, strength: 0.9 })
    branches.branchCurves.forEach(({ curve, depth }, index) => {
      addPulse(curve, {
        color: index % 2 === 0 ? 0xbef264 : 0x86efac,
        scale: depth === 0 ? 0.52 : 0.36,
        speed: depth === 0 ? 0.3 : 0.36,
        offset: (depth * 0.28 + index * 0.11) % 1,
        strength: depth === 0 ? 0.92 : 0.8,
      })
    })

    /* ---------------------- Glowing </> Trunk Emblem -------------------- */
    const badgeMaterial = track(
      new THREE.SpriteMaterial({
        map: badgeTexture,
        transparent: true,
        depthWrite: false,
        opacity: 1,
        toneMapped: false,
      })
    )
    const badge = new THREE.Sprite(badgeMaterial)
    badge.position.set(0.0, -0.58, 0.72)
    badge.scale.setScalar(1.04)
    badge.renderOrder = 6
    treeGroup.add(badge)

    const badgeGlowMaterial = track(
      new THREE.SpriteMaterial({
        map: glowTexture,
        color: 0x4ade80,
        transparent: true,
        opacity: 0.42,
        blending: THREE.AdditiveBlending,
        depthTest: false,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const badgeGlow = new THREE.Sprite(badgeGlowMaterial)
    badgeGlow.position.copy(badge.position)
    badgeGlow.scale.setScalar(1.65)
    badgeGlow.renderOrder = 5
    treeGroup.add(badgeGlow)

    // Warm lime-emerald core flare right at the front root base
    const rootCoreFlare = new THREE.Sprite(
      track(
        new THREE.SpriteMaterial({
          map: glowTexture,
          color: 0xd9f99d,
          transparent: true,
          opacity: 0.82,
          blending: THREE.AdditiveBlending,
          depthTest: false,
          depthWrite: false,
          toneMapped: false,
        })
      )
    )
    rootCoreFlare.position.set(0, PLATFORM_Y + 0.08, 0.92)
    rootCoreFlare.scale.set(2.1, 1.05, 1)
    rootCoreFlare.renderOrder = 4
    platformGroup.add(rootCoreFlare)

    /* ------------ Glowing Concentric Rings & Floor Reflection ----------- */
    const rimMaterial = track(
      new THREE.MeshBasicMaterial({
        color: 0x86efac,
        transparent: true,
        opacity: 0.96,
        toneMapped: false,
      })
    )
    const rim = new THREE.Mesh(track(new THREE.TorusGeometry(2.56, 0.028, 8, 96)), rimMaterial)
    rim.rotation.x = Math.PI / 2
    rim.position.y = PLATFORM_Y + 0.015
    platformGroup.add(rim)

    const outerRimMaterial = track(
      new THREE.MeshBasicMaterial({
        color: 0x4ade80,
        transparent: true,
        opacity: 0.68,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const outerRim = new THREE.Mesh(track(new THREE.TorusGeometry(3.08, 0.022, 8, 96)), outerRimMaterial)
    outerRim.rotation.x = Math.PI / 2
    outerRim.position.y = PLATFORM_Y - 0.02
    platformGroup.add(outerRim)

    const finestRim = new THREE.Mesh(
      track(new THREE.TorusGeometry(3.38, 0.012, 6, 96)),
      outerRimMaterial
    )
    finestRim.rotation.x = Math.PI / 2
    finestRim.position.y = PLATFORM_Y - 0.04
    platformGroup.add(finestRim)

    const shadowPlane = new THREE.Mesh(
      track(new THREE.PlaneGeometry(4.8, 4.8)),
      track(
        new THREE.MeshBasicMaterial({
          map: contactShadowTexture,
          transparent: true,
          depthWrite: false,
          opacity: 0.72,
        })
      )
    )
    shadowPlane.rotation.x = -Math.PI / 2
    shadowPlane.scale.set(1, 0.52, 1)
    shadowPlane.position.y = PLATFORM_Y + 0.008
    platformGroup.add(shadowPlane)

    const platformHaloMaterial = track(
      new THREE.MeshBasicMaterial({
        map: platformGlowTexture,
        transparent: true,
        depthWrite: false,
        opacity: 0.8,
        toneMapped: false,
      })
    )
    const platformHalo = new THREE.Mesh(track(new THREE.PlaneGeometry(7.2, 7.2)), platformHaloMaterial)
    platformHalo.rotation.x = -Math.PI / 2
    platformHalo.scale.set(1, 0.46, 1)
    platformHalo.position.y = PLATFORM_Y - 0.03
    platformGroup.add(platformHalo)

    // Subtle vertical glossy floor reflection beneath the glowing concentric rings
    const floorReflectionMat = track(
      new THREE.MeshBasicMaterial({
        map: floorReflectionTexture,
        transparent: true,
        opacity: 0.68,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const floorReflection = new THREE.Mesh(track(new THREE.PlaneGeometry(5.6, 1.35)), floorReflectionMat)
    floorReflection.position.set(0, PLATFORM_Y - 0.72, 0.45)
    floorReflection.renderOrder = 1
    platformGroup.add(floorReflection)

    /* --------------------------- Energy rings --------------------------- */
    const ringGeometryA = track(new THREE.TorusGeometry(3.45, 0.016, 6, lowPower ? 72 : 128))
    const ringMaterialA = track(
      new THREE.MeshBasicMaterial({
        color: 0x4ade80,
        transparent: true,
        opacity: 0.44,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
        toneMapped: false,
      })
    )
    const ringA = new THREE.Mesh(ringGeometryA, ringMaterialA)
    ringA.rotation.set(Math.PI / 2 + 0.14, 0.1, 0)
    ringPivotA.add(ringA)

    const ringGeometryB = track(new THREE.TorusGeometry(2.9, 0.013, 6, lowPower ? 64 : 112))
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
    ringB.rotation.set(Math.PI / 2 - 0.24, 0.22, 0.14)
    ringPivotB.add(ringB)

    const ringBeads = []
    const addRingBead = (parent, radius, angle) => {
      const material = track(
        new THREE.SpriteMaterial({
          map: glowTexture,
          color: 0xd9f99d,
          transparent: true,
          opacity: 0.88,
          blending: THREE.AdditiveBlending,
          depthTest: false,
          depthWrite: false,
          toneMapped: false,
        })
      )
      const bead = new THREE.Sprite(material)
      bead.position.set(Math.cos(angle) * radius, Math.sin(angle) * radius, 0)
      bead.scale.setScalar(0.5)
      bead.renderOrder = 5
      parent.add(bead)
      ringBeads.push({ bead, material, phase: rng() * TAU })
    }
    addRingBead(ringA, 3.45, 0.25)
    addRingBead(ringA, 3.45, 2.35)
    addRingBead(ringA, 3.45, 4.4)
    addRingBead(ringB, 2.9, 1.1)
    addRingBead(ringB, 2.9, 3.9)

    /* -------------------------- Floating leaves ------------------------- */
    const floatingLeafMaterial = track(
      new THREE.MeshStandardMaterial({
        color: 0xffffff,
        map: leafTexture,
        alphaTest: 0.38,
        side: THREE.DoubleSide,
        roughness: 0.44,
        metalness: 0.04,
        emissive: 0x22c55e,
        emissiveIntensity: 0.36,
      })
    )
    const leafCount = lowPower ? 10 : 20
    const leafMesh = new THREE.InstancedMesh(leafPlaneGeo, floatingLeafMaterial, leafCount)
    leafMesh.frustumCulled = false
    const leafSeeds = []
    for (let i = 0; i < leafCount; i += 1) {
      leafSeeds.push({
        angle: rng() * TAU,
        radius: 2.8 + rng() * 1.15,
        y: -0.9 + rng() * 4.4,
        phase: rng() * TAU,
        drift: (rng() < 0.5 ? -1 : 1) * (0.08 + rng() * 0.14),
        bob: 0.24 + rng() * 0.34,
        spin: (rng() < 0.5 ? -1 : 1) * (0.34 + rng() * 0.48),
        scale: 0.26 + rng() * 0.18,
      })
      leafMesh.setColorAt(i, new THREE.Color(LEAF_COLORS[i % LEAF_COLORS.length]))
    }
    if (leafMesh.instanceColor) leafMesh.instanceColor.needsUpdate = true
    world.add(leafMesh)

    /* ------------------------- Ambient particles ------------------------ */
    const particleCount = lowPower ? 52 : 140
    const particlePositions = new Float32Array(particleCount * 3)
    const particleColors = new Float32Array(particleCount * 3)
    const particleSeeds = []
    for (let i = 0; i < particleCount; i += 1) {
      const baseX = (rng() - 0.5) * 7.8
      const baseY = -2.2 + rng() * 6.4
      const baseZ = -2.0 + rng() * 4.4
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
        speed: 0.2 + rng() * 0.32,
        ampX: 0.18 + rng() * 0.32,
        ampY: 0.24 + rng() * 0.42,
        ampZ: 0.12 + rng() * 0.24,
      })
    }
    const particleGeometry = track(new THREE.BufferGeometry())
    particleGeometry.setAttribute("position", new THREE.BufferAttribute(particlePositions, 3))
    particleGeometry.setAttribute("color", new THREE.BufferAttribute(particleColors, 3))
    const particleMaterial = track(
      new THREE.PointsMaterial({
        size: lowPower ? 0.085 : 0.072,
        map: glowTexture,
        vertexColors: true,
        transparent: true,
        opacity: 0.9,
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
    let timeoutId = 0
    let lastTime = 0
    let elapsed = 0
    let inView = true
    let dark = document.documentElement.dataset.theme === "dark"
    let glowFactor = dark ? 1 : 0.8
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
    const canopyLeaves = foliageData.blades

    const update = (time, delta) => {
      treeGroup.position.y = reduced ? 0 : Math.sin(time * 0.6) * 0.055
      treeGroup.rotation.z = reduced ? 0 : Math.sin(time * 0.34) * 0.007

      const ribbonPulse = 0.78 + 0.22 * Math.sin(time * 1.45)
      spiralGlowMat.opacity = (dark ? 0.62 : 0.44) * ribbonPulse
      spiralCoreMat.opacity = (dark ? 0.94 : 0.82) * ribbonPulse
      rootCoreFlare.material.opacity = (dark ? 0.9 : 0.68) * (0.82 + 0.18 * Math.sin(time * 1.25))
      floorReflectionMat.opacity = (dark ? 0.76 : 0.56) * (0.86 + 0.14 * Math.sin(time * 1.15))

      if (delta > 0) {
        const ease = 1 - Math.exp(-3.4 * delta)
        mouseX += (targetX - mouseX) * ease
        mouseY += (targetY - mouseY) * ease
      }
      camera.position.x = reduced ? 0 : mouseX * 0.66
      camera.position.y = CAMERA_Y - (reduced ? 0 : mouseY * 0.28)
      camera.lookAt(0, 0.24, 0)

      const wave = 0.5 + 0.5 * Math.sin(time * 1.1)
      barkMaterial.emissiveIntensity = (dark ? 0.34 : 0.18) + wave * (dark ? 0.12 : 0.05)
      branchMaterial.emissiveIntensity =
        (dark ? 0.36 : 0.18) + (0.5 + 0.5 * Math.sin(time * 1.1 - 0.8)) * (dark ? 0.14 : 0.06)
      rootMaterial.emissiveIntensity =
        (dark ? 0.28 : 0.14) + (0.5 + 0.5 * Math.sin(time * 1.1 + 0.7)) * (dark ? 0.1 : 0.05)
      foliageMaterial.emissiveIntensity = (dark ? 0.28 : 0.14) + Math.sin(time * 0.65) * 0.03
      canopyLeafMaterial.emissiveIntensity = (dark ? 0.36 : 0.18) + Math.sin(time * 0.85) * 0.04

      trunkVeinMaterial.opacity = (dark ? 0.85 : 0.7) * (0.78 + 0.22 * Math.sin(time * 1.3))
      branchVeinMaterials.forEach(({ mat, depth, phase }) => {
        const illuminate = 0.5 + 0.5 * Math.sin(time * 1.25 - depth * 1.05 - phase)
        mat.opacity = (dark ? 0.76 : 0.58) * (0.55 + 0.45 * illuminate)
      })

      nodes.forEach((node) => {
        const pulse = 0.5 + 0.5 * Math.sin(time * node.speed + node.phase)
        node.core.scale.setScalar(node.size * (0.82 + 0.46 * pulse))
        node.halo.scale.setScalar(node.baseHalo * (0.84 + 0.38 * pulse))
        node.haloMaterial.opacity = (0.48 + 0.46 * pulse) * glowFactor
      })

      pulseSpecs.forEach((pulse) => {
        const u = (((time * pulse.speed + pulse.offset) % 1) + 1) % 1
        samplePolyline(pulse.samples, u, tmpPoint)
        pulse.sprite.position.copy(tmpPoint)
        const fade = Math.sin(Math.PI * u)
        pulse.material.opacity = fade * pulse.strength * glowFactor
        pulse.sprite.scale.setScalar(pulse.scale * (0.78 + 0.32 * fade))
      })

      if (!reduced) {
        for (let i = 0; i < canopyLeaves.length; i += 1) {
          const b = canopyLeaves[i]
          const sway = Math.sin(time * b.speed + b.phase) * 0.13
          dummy.position.set(
            b.position.x + Math.sin(time * 0.7 + b.phase) * 0.015,
            b.position.y + Math.cos(time * 0.8 + b.phase) * 0.01,
            b.position.z
          )
          dummy.rotation.set(b.rotation.x + sway * 0.5, b.rotation.y + sway * 0.4, b.rotation.z + sway)
          dummy.scale.setScalar(b.scale)
          dummy.updateMatrix()
          canopyLeafMesh.setMatrixAt(i, dummy.matrix)
        }
        canopyLeafMesh.instanceMatrix.needsUpdate = true
      }

      ringPivotA.rotation.y = time * 0.16
      ringPivotB.rotation.y = -time * 0.12
      ringPivotA.rotation.z = Math.sin(time * 0.32) * 0.045
      ringPivotB.rotation.z = Math.sin(time * 0.27 + 1.2) * 0.05
      ringBeads.forEach(({ material, phase }) => {
        material.opacity = (0.58 + 0.36 * (0.5 + 0.5 * Math.sin(time * 1.4 + phase))) * glowFactor
      })

      platformHaloMaterial.opacity = (dark ? 0.86 : 0.62) * (0.82 + 0.18 * Math.sin(time * 1.1))
      rimMaterial.opacity = (dark ? 0.96 : 0.88) * (0.84 + 0.16 * Math.sin(time * 1.2))
      outerRimMaterial.opacity = (dark ? 0.68 : 0.52) * (0.76 + 0.24 * Math.sin(time * 1.05 + 0.8))

      const badgePulse = 0.5 + 0.5 * Math.sin(time * 1.6)
      badge.scale.setScalar(1.02 + 0.05 * badgePulse)
      badgeGlowMaterial.opacity = (0.34 + 0.24 * badgePulse) * glowFactor

      for (let i = 0; i < leafSeeds.length; i += 1) {
        const seed = leafSeeds[i]
        const angle = seed.angle + (reduced ? 0 : time * seed.drift)
        dummy.position.set(
          Math.cos(angle) * seed.radius,
          seed.y + (reduced ? 0 : Math.sin(time * 0.65 + seed.phase) * seed.bob),
          Math.sin(angle) * seed.radius * 0.65
        )
        if (reduced) {
          dummy.rotation.set(seed.phase, seed.phase * 1.3, 0)
        } else {
          dummy.rotation.set(
            time * seed.spin + seed.phase,
            time * seed.spin * 0.72 + seed.phase * 1.3,
            Math.sin(time * 0.55 + seed.phase) * 0.9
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
      glowFactor = dark ? 1 : 0.82
      renderer.toneMappingExposure = dark ? 1.0 : 0.96
      hemiLight.intensity = dark ? 0.9 : 0.84
      keyLight.intensity = dark ? 1.85 : 1.75
      rimLight.intensity = dark ? 1.25 : 1.05
      crownLight.intensity = dark ? 8.5 : 5.2
      rootLight.intensity = dark ? 8.0 : 5.4
      backdropSprite.material.opacity = dark ? 0.28 : 0.16
      if (!running) {
        update(elapsed, 0)
        renderer.render(scene, camera)
      }
    }

    const resize = () => {
      const width = Math.max(1, container.clientWidth)
      const height = Math.max(1, container.clientHeight)
      const aspect = width / height
      renderer.setPixelRatio(isSoftwareGl ? 1 : Math.min(window.devicePixelRatio || 1, lowPower ? 1.5 : 2))
      renderer.setSize(width, height, false)
      camera.aspect = aspect
      camera.position.z = CAMERA_Z * (aspect < 1.12 ? clamp(1.12 / aspect, 1, 1.42) : 1)
      camera.updateProjectionMatrix()
      if (!running) renderer.render(scene, camera)
    }

    const shouldRun = () => !reduced && inView && !document.hidden

    const afterDraw = (cb) => {
      const gl = renderer.getContext()
      if (!gl || typeof gl.fenceSync !== "function") {
        timeoutId = window.setTimeout(cb, 120)
        return
      }
      const sync = gl.fenceSync(gl.SYNC_GPU_COMMANDS_COMPLETE, 0)
      gl.flush()
      const poll = () => {
        if (!running) {
          if (sync) gl.deleteSync(sync)
          return
        }
        const state = sync && gl.getSyncParameter(sync, gl.SYNC_STATUS)
        if (state === gl.UNSIGNALED) {
          timeoutId = window.setTimeout(poll, 8)
        } else {
          if (sync) gl.deleteSync(sync)
          timeoutId = window.setTimeout(cb, 85)
        }
      }
      timeoutId = window.setTimeout(poll, 8)
    }

    const tick = (now) => {
      if (!running) return
      const current = typeof now === "number" ? now : performance.now()
      const delta = Math.min(0.05, Math.max(0.001, (current - lastTime) / 1000))
      lastTime = current
      elapsed += delta
      update(elapsed, delta)
      renderer.render(scene, camera)
      if (isSoftwareGl) {
        afterDraw(() => tick(performance.now()))
      } else {
        rafId = requestAnimationFrame(tick)
      }
    }

    const start = () => {
      if (running || !shouldRun()) return
      running = true
      lastTime = performance.now()
      if (isSoftwareGl) {
        timeoutId = window.setTimeout(() => tick(performance.now()), 60)
      } else {
        rafId = requestAnimationFrame(tick)
      }
    }

    const stop = () => {
      running = false
      if (rafId) {
        cancelAnimationFrame(rafId)
        rafId = 0
      }
      if (timeoutId) {
        clearTimeout(timeoutId)
        timeoutId = 0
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
    const onWindowResize = () => resize()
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
    if (!isSoftwareGl) {
      renderer.compile(scene, camera)
    }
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
      canopyLeafMesh.dispose?.()
      leafMesh.dispose?.()
      stones.dispose?.()
      tufts.dispose?.()
      disposables.forEach((resource) => {
        try {
          resource.dispose?.()
        } catch {
          // Ignore already-disposed GPU resources.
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
