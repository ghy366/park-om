<template>
  <canvas ref="cv" class="brand-canvas"></canvas>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import * as THREE from 'three'
import { EffectComposer } from 'three/examples/jsm/postprocessing/EffectComposer.js'
import { RenderPass } from 'three/examples/jsm/postprocessing/RenderPass.js'
import { UnrealBloomPass } from 'three/examples/jsm/postprocessing/UnrealBloomPass.js'
import { OutputPass } from 'three/examples/jsm/postprocessing/OutputPass.js'

/**
 * 登录页全屏 3D 场景：园区网络神经中枢
 *
 * 构图分七层，由远及近：
 *   L0 渐变天穹（GLSL，fog 不作用）
 *   L1 星点 + 悬浮尘埃
 *   L2 体积光锥（从上方斜切进园区）
 *   L3 楼宇群（标准材质 + 自发光窗贴图 + 描边 + 楼顶光柱）
 *   L4 中心装置（Fresnel 能量壳 + 反向旋转线框 + 三道倾斜能量环 + 地面投影环）
 *   L5 网络链路（核心 → 各楼顶的 CatmullRom 曲线 + 多相位能量包）
 *   L6 地面网格 + 雷达扫描环
 *   L7 UnrealBloom 泛光后期（移动端自动关闭，改用叠加光斑）
 *
 * 技法参考 .workbuddy/skills/3d-frontend（GitHub: zyliu0/3d-frontend）：
 * Pattern 2B 叠加泛光、2C 雾与大气、2E 材质、2F 粒子、2G 天穹 shader、2H Fresnel 辉光、
 * 3A 性能分级、5A CatmullRom 曲线、7B 呼吸、7E 鼠标视差、9B 体积光锥。
 */
const emit = defineEmits(['fallback'])
const cv = ref(null)

let renderer = null
let scene = null
let camera = null
let composer = null
let raf = 0
let disposed = false
let started = false
let cancelled = false

const spin = []        // 需要逐帧旋转的对象 { obj, sx, sy, sz }
const pulse = []       // 呼吸缩放 { obj, base, amp, speed, phase }
const packets = []     // 链路能量包 { sprite, curve, t, speed, size }
const beacons = []     // 楼顶光柱 { sprite, phase }
const scans = []       // 雷达扫描环 { mesh, phase, speed }
const shaderUniforms = []
const mouse = { x: 0, y: 0, tx: 0, ty: 0 }
const listeners = []

// ---------- 工具 ----------

function mulberry(seed) {
  let s = seed >>> 0
  return () => {
    s = (s * 1103515245 + 12345) & 0x7fffffff
    return s / 0x7fffffff
  }
}

function canvasTexture(w, h, draw) {
  const c = document.createElement('canvas')
  c.width = w
  c.height = h
  draw(c.getContext('2d'))
  const t = new THREE.CanvasTexture(c)
  t.colorSpace = THREE.SRGBColorSpace
  return t
}

/** 楼体贴图：暗色楼身 + 随机亮窗 */
function windowTexture(seed) {
  return canvasTexture(96, 192, (ctx) => {
    ctx.fillStyle = '#07101f'
    ctx.fillRect(0, 0, 96, 192)
    const rnd = mulberry(seed)
    const cols = 10
    const rows = 20
    const cell = 96 / cols
    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < cols; c++) {
        const q = rnd()
        ctx.fillStyle =
          q > 0.845 ? 'rgba(160,220,255,0.95)'
          : q > 0.72 ? 'rgba(255,205,140,0.78)'
          : q > 0.62 ? 'rgba(46,92,150,0.8)'
          : 'rgba(7,15,29,0.98)'
        ctx.fillRect(c * cell + 1.4, r * (192 / rows) + 1.4, cell - 2.8, (192 / rows) - 2.8)
      }
    }
  })
}

/** 圆形光斑（Sprite 用） */
function glowTexture(inner = 'rgba(190,235,255,1)') {
  return canvasTexture(128, 128, (ctx) => {
    const g = ctx.createRadialGradient(64, 64, 0, 64, 64, 64)
    g.addColorStop(0, inner)
    g.addColorStop(0.28, 'rgba(110,190,255,0.55)')
    g.addColorStop(0.62, 'rgba(40,110,220,0.16)')
    g.addColorStop(1, 'rgba(0,10,40,0)')
    ctx.fillStyle = g
    ctx.fillRect(0, 0, 128, 128)
  })
}

/** 竖直光束（楼顶光柱用） */
function beamTexture() {
  return canvasTexture(32, 256, (ctx) => {
    const g = ctx.createLinearGradient(0, 256, 0, 0)
    g.addColorStop(0, 'rgba(120,200,255,0.55)')
    g.addColorStop(0.35, 'rgba(70,150,255,0.22)')
    g.addColorStop(1, 'rgba(30,90,200,0)')
    ctx.fillStyle = g
    ctx.fillRect(0, 0, 32, 256)
    // 两侧收边，避免出现硬矩形边界
    const side = ctx.createLinearGradient(0, 0, 32, 0)
    side.addColorStop(0, 'rgba(0,0,0,0.85)')
    side.addColorStop(0.5, 'rgba(0,0,0,0)')
    side.addColorStop(1, 'rgba(0,0,0,0.85)')
    ctx.globalCompositeOperation = 'destination-out'
    ctx.fillStyle = side
    ctx.fillRect(0, 0, 32, 256)
  })
}

/** 地面柔光 */
function groundGlowTexture() {
  return canvasTexture(256, 256, (ctx) => {
    const g = ctx.createRadialGradient(128, 128, 8, 128, 128, 126)
    g.addColorStop(0, 'rgba(52,130,255,0.4)')
    g.addColorStop(0.45, 'rgba(26,76,160,0.16)')
    g.addColorStop(1, 'rgba(4,12,28,0)')
    ctx.fillStyle = g
    ctx.fillRect(0, 0, 256, 256)
  })
}

const RESOURCES = []
const track = (o) => { RESOURCES.push(o); return o }

function disposeAll() {
  RESOURCES.forEach((o) => { try { o.dispose?.() } catch (e) { /* ignore */ } })
  RESOURCES.length = 0
}

// ---------- 场景搭建 ----------

function buildSky(scene) {
  const geo = track(new THREE.SphereGeometry(300, 32, 24))
  const mat = track(new THREE.ShaderMaterial({
    side: THREE.BackSide,
    depthWrite: false,
    fog: false,
    uniforms: {
      uTop: { value: new THREE.Color(0x05101f) },
      uHorizon: { value: new THREE.Color(0x0c2a52) },
      uBottom: { value: new THREE.Color(0x040b16) }
    },
    vertexShader: `
      varying vec3 vPos;
      void main() {
        vPos = position;
        gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
      }
    `,
    fragmentShader: `
      uniform vec3 uTop;
      uniform vec3 uHorizon;
      uniform vec3 uBottom;
      varying vec3 vPos;
      void main() {
        float h = normalize(vPos).y;
        vec3 col = mix(uBottom, uHorizon, smoothstep(-0.55, 0.08, h));
        col = mix(col, uTop, smoothstep(0.05, 0.72, h));
        gl_FragColor = vec4(col, 1.0);
      }
    `
  }))
  const sky = new THREE.Mesh(geo, mat)
  scene.add(sky)
  return sky
}

/** Fresnel 边缘辉光壳：法线与视线夹角越大越亮，形成能量球轮廓 */
function fresnelShell(radius, color, power, intensity) {
  const geo = track(new THREE.IcosahedronGeometry(radius, 4))
  const mat = track(new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    blending: THREE.AdditiveBlending,
    side: THREE.FrontSide,
    uniforms: {
      uColor: { value: new THREE.Color(color) },
      uPower: { value: power },
      uIntensity: { value: intensity },
      uTime: { value: 0 }
    },
    vertexShader: `
      varying vec3 vNormal;
      varying vec3 vView;
      void main() {
        vNormal = normalize(normalMatrix * normal);
        vec4 mv = modelViewMatrix * vec4(position, 1.0);
        vView = normalize(-mv.xyz);
        gl_Position = projectionMatrix * mv;
      }
    `,
    fragmentShader: `
      uniform vec3 uColor;
      uniform float uPower;
      uniform float uIntensity;
      uniform float uTime;
      varying vec3 vNormal;
      varying vec3 vView;
      void main() {
        float f = pow(1.0 - abs(dot(normalize(vNormal), normalize(vView))), uPower);
        float breathe = 0.86 + 0.14 * sin(uTime * 1.6);
        gl_FragColor = vec4(uColor * f * uIntensity * breathe, f * 0.9);
      }
    `
  }))
  shaderUniforms.push({ mat, key: 'uTime' })
  return new THREE.Mesh(geo, mat)
}

function buildCore(scene, center) {
  const group = new THREE.Group()
  group.position.copy(center)
  scene.add(group)

  // 内核：小而亮的实心球，靠 bloom 化开成光团
  const coreGeo = track(new THREE.IcosahedronGeometry(1.0, 2))
  const coreMat = track(new THREE.MeshBasicMaterial({ color: 0xc7e9ff }))
  const core = new THREE.Mesh(coreGeo, coreMat)
  group.add(core)
  pulse.push({ obj: core, base: 1, amp: 0.08, speed: 1.7, phase: 0 })

  // 中层：深蓝实体，给内核一点体积
  const innerGeo = track(new THREE.IcosahedronGeometry(2.05, 1))
  const innerMat = track(new THREE.MeshBasicMaterial({
    color: 0x1a5fa8, transparent: true, opacity: 0.6
  }))
  const inner = new THREE.Mesh(innerGeo, innerMat)
  group.add(inner)

  // Fresnel 能量壳
  const shell = fresnelShell(2.55, 0x63d8ff, 2.2, 1.35)
  group.add(shell)
  spin.push({ obj: shell, sx: 0.001, sy: 0.0026, sz: 0 })

  // 线框外壳：与内核反向旋转，呈"数据笼"观感
  const cageGeo = track(new THREE.IcosahedronGeometry(3.35, 1))
  const cageMat = track(new THREE.MeshBasicMaterial({
    color: 0x4fa8ff, wireframe: true, transparent: true, opacity: 0.32
  }))
  const cage = new THREE.Mesh(cageGeo, cageMat)
  group.add(cage)
  spin.push({ obj: cage, sx: -0.0016, sy: -0.0038, sz: 0.0008 })

  // 三道倾斜能量环
  const ringSpecs = [
    { r: 4.2, tilt: [1.28, 0.2, 0.1], speed: 0.006, color: 0x6fd0ff, op: 0.85 },
    { r: 5.1, tilt: [0.42, 0.9, 0.35], speed: -0.0042, color: 0x17d3c4, op: 0.6 },
    { r: 5.9, tilt: [1.05, 1.4, -0.6], speed: 0.0031, color: 0x2f7dff, op: 0.45 }
  ]
  for (const spec of ringSpecs) {
    const geo = track(new THREE.TorusGeometry(spec.r, 0.018, 8, 160))
    const mat = track(new THREE.MeshBasicMaterial({
      color: spec.color, transparent: true, opacity: spec.op,
      blending: THREE.AdditiveBlending, depthWrite: false
    }))
    const ring = new THREE.Mesh(geo, mat)
    ring.rotation.set(spec.tilt[0], spec.tilt[1], spec.tilt[2])
    group.add(ring)
    spin.push({ obj: ring, sx: 0, sy: spec.speed, sz: 0 })
  }

  // 核心光晕：两层叠加 sprite，配合 bloom 形成体积感
  const halo = track(glowTexture('rgba(230,248,255,1)'))
  for (const [scale, opacity] of [[17, 0.62], [34, 0.24]]) {
    const mat = track(new THREE.SpriteMaterial({
      map: halo, transparent: true, opacity,
      blending: THREE.AdditiveBlending, depthWrite: false
    }))
    const sp = new THREE.Sprite(mat)
    sp.scale.set(scale, scale, 1)
    group.add(sp)
    pulse.push({ obj: sp, base: 1, amp: 0.06, speed: 0.9, phase: 0.6 })
  }

  // 地面投影环：核心正下方的同心脉冲
  const ringGeo = track(new THREE.RingGeometry(2.6, 2.72, 72))
  for (let i = 0; i < 2; i++) {
    const mat = track(new THREE.MeshBasicMaterial({
      color: 0x37c8ff, transparent: true, opacity: 0.5, side: THREE.DoubleSide,
      blending: THREE.AdditiveBlending, depthWrite: false
    }))
    const ring = new THREE.Mesh(ringGeo, mat)
    ring.rotation.x = -Math.PI / 2
    ring.position.set(center.x, 0.05, center.z)
    scene.add(ring)
    scans.push({ mesh: ring, phase: i * 0.5, speed: 0.22 })
  }

  return group
}

function buildBuildings(scene) {
  const winTexA = track(windowTexture(2026))
  const winTexB = track(windowTexture(9917))
  const edgeMat = track(new THREE.LineBasicMaterial({
    color: 0x3d7fe8, transparent: true, opacity: 0.9
  }))
  const edgeMatSoft = track(new THREE.LineBasicMaterial({
    color: 0x204a80, transparent: true, opacity: 0.55
  }))
  const beamTex = track(beamTexture())

  const layout = [
    // 左后远景（压暗，远离文案区）
    { x: -30, z: -24, w: 5.2, d: 5.2, h: 14, seed: 11, dim: true },
    { x: -38, z: -14, w: 4.6, d: 4.6, h: 10, seed: 13, dim: true },
    { x: -32, z: -5, w: 4.0, d: 4.0, h: 7.5, seed: 14, dim: true },
    { x: -24, z: -32, w: 4.4, d: 4.4, h: 9, seed: 12, dim: true },
    // 核心两侧中景（留出中央与左侧空白）
    { x: -5, z: -26, w: 3.4, d: 3.4, h: 6.4, seed: 14, dim: true },
    { x: 9, z: -22, w: 3.6, d: 3.6, h: 7.2, seed: 15, dim: true },
    // 右前（登录卡片后景）
    { x: 15, z: -2, w: 4.8, d: 4.8, h: 11, seed: 21 },
    { x: 23, z: -9, w: 4.2, d: 4.2, h: 14.5, seed: 22 },
    { x: 19, z: 7, w: 3.6, d: 3.6, h: 6.2, seed: 23 },
    { x: 33, z: -4, w: 3.2, d: 3.2, h: 4.8, seed: 24 },
    { x: 11, z: -9, w: 3.2, d: 3.2, h: 4.4, seed: 25 },
    // 远景
    { x: 2, z: -32, w: 4.2, d: 4.2, h: 8.5, seed: 31, dim: true },
    { x: -7, z: -36, w: 3.6, d: 3.6, h: 11.5, seed: 32, dim: true },
    { x: 10, z: -38, w: 3.8, d: 3.8, h: 6.8, seed: 33, dim: true },
    { x: 32, z: -18, w: 3.6, d: 3.6, h: 7.2, seed: 34, dim: true }
  ]

  const tops = []
  const rnd = mulberry(88)
  const glowTex = track(groundGlowTexture())

  for (const b of layout) {
    const tex = (b.seed % 2 ? winTexA : winTexB).clone()
    tex.needsUpdate = true
    tex.wrapS = tex.wrapT = THREE.RepeatWrapping
    tex.repeat.set(Math.max(2, Math.round(b.w / 1.9)), Math.max(3, Math.round(b.h / 3.4)))
    track(tex)

    const geo = track(new THREE.BoxGeometry(b.w, b.h, b.d))
    // 标准材质 + 自发光窗贴图：有明暗过渡，比 Basic 材质更立体
    const mat = track(new THREE.MeshStandardMaterial({
      color: b.dim ? 0x081426 : 0x0c1e36,
      roughness: 0.68,
      metalness: 0.34,
      emissive: 0xffffff,
      emissiveMap: tex,
      emissiveIntensity: b.dim ? 0.4 : 0.72
    }))
    const mesh = new THREE.Mesh(geo, mat)
    mesh.position.set(b.x, b.h / 2, b.z)
    scene.add(mesh)

    const edges = new THREE.LineSegments(
      track(new THREE.EdgesGeometry(geo)),
      b.dim ? edgeMatSoft : edgeMat
    )
    edges.position.copy(mesh.position)
    scene.add(edges)

    // 楼顶光柱：竖向 billboard，配合 bloom 形成"数据向上汇聚"的观感
    if (!b.dim) {
      const bMat = track(new THREE.SpriteMaterial({
        map: beamTex, transparent: true, opacity: 0.5,
        blending: THREE.AdditiveBlending, depthWrite: false
      }))
      const beam = new THREE.Sprite(bMat)
      const bh = 10 + rnd() * 8
      beam.scale.set(1.6, bh, 1)
      beam.position.set(b.x, b.h + bh / 2, b.z)
      scene.add(beam)
      beacons.push({ sprite: beam, phase: rnd() * Math.PI * 2, base: 0.5 })
    }

    // 楼顶航空障碍灯
    const lampMat = track(new THREE.MeshBasicMaterial({ color: 0xff6a4a, transparent: true }))
    const lamp = new THREE.Mesh(track(new THREE.SphereGeometry(0.1, 8, 8)), lampMat)
    lamp.position.set(b.x, b.h + 0.2, b.z)
    scene.add(lamp)
    beacons.push({ sprite: null, lamp, phase: rnd() * Math.PI * 2 })

    // 楼底光晕
    const baseMat = track(new THREE.MeshBasicMaterial({
      map: glowTex, transparent: true, opacity: b.dim ? 0.3 : 0.55,
      depthWrite: false, blending: THREE.AdditiveBlending
    }))
    const base = new THREE.Mesh(track(new THREE.PlaneGeometry(b.w * 1.8, b.d * 1.8)), baseMat)
    base.rotation.x = -Math.PI / 2
    base.position.set(b.x, 0.03, b.z)
    scene.add(base)

    tops.push({ vec: new THREE.Vector3(b.x, b.h, b.z), dim: !!b.dim })
  }

  return tops
}

function buildLinks(scene, tops, center) {
  const packetTex = track(glowTexture())
  const rnd = mulberry(20260207)

  // 核心 → 每栋楼顶都连线，远方楼宇用更暗的线，形成放射状神经网
  const targets = tops
  for (const t of targets) {
    const start = center.clone().add(
      t.vec.clone().sub(center).normalize().multiplyScalar(2.8)
    )
    const mid1 = start.clone().lerp(t.vec, 0.42)
    mid1.y += 2.6 + rnd() * 2.2
    const mid2 = start.clone().lerp(t.vec, 0.76)
    mid2.y += 1.2 + rnd() * 1.4

    const curve = new THREE.CatmullRomCurve3([start, mid1, mid2, t.vec])

    // 用细管代替 Line：WebGL 的线宽恒为 1px，暗背景下几乎看不见，
    // Tube 有真实体积，配合叠加混合才像"光束"
    const tubeGeo = track(new THREE.TubeGeometry(curve, 48, t.dim ? 0.035 : 0.052, 6, false))
    const tubeMat = track(new THREE.MeshBasicMaterial({
      color: 0x7dccff, transparent: true, opacity: t.dim ? 0.34 : 0.45,
      blending: THREE.AdditiveBlending, depthWrite: false
    }))
    scene.add(new THREE.Mesh(tubeGeo, tubeMat))

    // 远景楼只保留光路，不跑能量包，避免画面噪声
    if (t.dim) continue

    // 每条链路 2 个不同相位的能量包
    for (let i = 0; i < 2; i++) {
      const mat = track(new THREE.SpriteMaterial({
        map: packetTex, transparent: true, opacity: 0.95,
        blending: THREE.AdditiveBlending, depthWrite: false
      }))
      const sp = new THREE.Sprite(mat)
      const size = 1.25 + rnd() * 0.7
      sp.scale.set(size, size, 1)
      scene.add(sp)
      packets.push({
        sprite: sp,
        curve,
        t: rnd(),
        speed: 0.12 + rnd() * 0.2,
        size
      })
    }
  }
}

function buildAtmosphere(scene) {
  // 大气辉光：用大尺寸柔光斑代替几何光锥。
  // 光锥无论怎么调 shader，圆柱/圆锥的侧壁在天空上总会留下一条可辨的边界，
  // 换成 billboard 径向渐变后完全没有硬边，更接近真实的空气散射。
  const bigGlow = track(glowTexture('rgba(150,205,255,0.9)'))
  const glowSpecs = [
    { pos: [-46, 48, -78], scale: 130, color: 0x2f7dff, opacity: 0.17 },
    { pos: [52, 42, -86], scale: 108, color: 0x17d3c4, opacity: 0.12 },
    { pos: [4, 66, -104], scale: 168, color: 0x1e6fff, opacity: 0.1 }
  ]
  for (const g of glowSpecs) {
    const mat = track(new THREE.SpriteMaterial({
      map: bigGlow, color: g.color, transparent: true, opacity: g.opacity,
      blending: THREE.AdditiveBlending, depthWrite: false, fog: false
    }))
    const sp = new THREE.Sprite(mat)
    sp.scale.set(g.scale, g.scale, 1)
    sp.position.set(...g.pos)
    scene.add(sp)
  }

  // 悬浮尘埃
  const dustGeo = track(new THREE.BufferGeometry())
  const dustCount = 460
  const dustPos = new Float32Array(dustCount * 3)
  const drnd = mulberry(777)
  for (let i = 0; i < dustCount; i++) {
    dustPos[i * 3] = (drnd() - 0.5) * 96
    dustPos[i * 3 + 1] = drnd() * 30
    dustPos[i * 3 + 2] = (drnd() - 0.5) * 96
  }
  dustGeo.setAttribute('position', new THREE.BufferAttribute(dustPos, 3))
  const dustMat = track(new THREE.PointsMaterial({
    color: 0x9fd6ff, size: 0.11, transparent: true, opacity: 0.62,
    blending: THREE.AdditiveBlending, depthWrite: false, sizeAttenuation: true
  }))
  const dust = new THREE.Points(dustGeo, dustMat)
  scene.add(dust)

  // 远景星点
  const starGeo = track(new THREE.BufferGeometry())
  const starCount = 320
  const starPos = new Float32Array(starCount * 3)
  for (let i = 0; i < starCount; i++) {
    starPos[i * 3] = (drnd() - 0.5) * 260
    starPos[i * 3 + 1] = 26 + drnd() * 80
    starPos[i * 3 + 2] = (drnd() - 0.5) * 260 - 50
  }
  starGeo.setAttribute('position', new THREE.BufferAttribute(starPos, 3))
  const starMat = track(new THREE.PointsMaterial({
    color: 0xb8d2ff, size: 0.5, transparent: true, opacity: 0.45, fog: false
  }))
  scene.add(new THREE.Points(starGeo, starMat))

  return { dust, dustMat }
}

function buildGround(scene) {
  const groundGeo = track(new THREE.PlaneGeometry(280, 280))
  const groundMat = track(new THREE.MeshBasicMaterial({ color: 0x03080f }))
  const ground = new THREE.Mesh(groundGeo, groundMat)
  ground.rotation.x = -Math.PI / 2
  ground.position.y = -0.02
  scene.add(ground)

  const grid = new THREE.GridHelper(180, 90, 0x2f6fa8, 0x1a3f66)
  grid.material.transparent = true
  grid.material.opacity = 0.62
  scene.add(grid)
  track(grid.geometry)
  track(grid.material)

  // 核心正下方的地面反射光，避免中央地面死黑
  const coreGlowTex = track(groundGlowTexture())
  const coreGlowMat = track(new THREE.MeshBasicMaterial({
    map: coreGlowTex, transparent: true, opacity: 0.55,
    depthWrite: false, blending: THREE.AdditiveBlending
  }))
  const coreGlow = new THREE.Mesh(track(new THREE.PlaneGeometry(72, 72)), coreGlowMat)
  coreGlow.rotation.x = -Math.PI / 2
  coreGlow.position.set(0, 0.035, -4)
  scene.add(coreGlow)

  // 雷达扫描环：从核心向外扩散并淡出
  const scanGeo = track(new THREE.RingGeometry(0.96, 1, 96))
  for (let i = 0; i < 3; i++) {
    const mat = track(new THREE.MeshBasicMaterial({
      color: 0x3ec9ff, transparent: true, opacity: 0,
      side: THREE.DoubleSide, blending: THREE.AdditiveBlending, depthWrite: false
    }))
    const ring = new THREE.Mesh(scanGeo, mat)
    ring.rotation.x = -Math.PI / 2
    ring.position.y = 0.04
    scene.add(ring)
    scans.push({ mesh: ring, phase: i / 3, speed: 0.085, growing: true })
  }
}

// ---------- 启动 ----------

onMounted(() => {
  const canvas = cv.value
  window.__sceneLog = window.__sceneLog || []
  const log = (m) => window.__sceneLog.push(m)
  log('mounted')

  const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  const mobile = /Android|iPhone|iPad|iPod|Mobile/i.test(navigator.userAgent) || window.innerWidth < 900

  const failTimer = setTimeout(() => {
    if (!started && !disposed) {
      cancelled = true
      log('init-timeout')
      emit('fallback')
    }
  }, 3500)

  try {
    renderer = new THREE.WebGLRenderer({
      canvas, antialias: !mobile, alpha: false, powerPreference: 'high-performance'
    })
    log('renderer-ok')
  } catch (e) {
    clearTimeout(failTimer)
    log('renderer-fail: ' + e.message)
    emit('fallback')
    return
  }

  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, mobile ? 1.25 : 1.75))
  renderer.outputColorSpace = THREE.SRGBColorSpace
  renderer.toneMapping = THREE.ACESFilmicToneMapping
  renderer.toneMappingExposure = 0.98
  renderer.setClearColor(new THREE.Color(0x040c1a), 1)

  scene = new THREE.Scene()
  scene.fog = new THREE.FogExp2(0x06101f, 0.0165)

  camera = new THREE.PerspectiveCamera(50, 1, 0.1, 600)
  const CORE = new THREE.Vector3(0, 9.2, -4)
  camera.position.set(15, 11, 31)

  buildSky(scene)
  buildGround(scene)

  const tops = buildBuildings(scene)
  buildCore(scene, CORE)
  buildLinks(scene, tops, CORE)
  const { dust, dustMat } = buildAtmosphere(scene)

  // 灯光：半球底光 + 顶部冷光 + 核心点光
  scene.add(new THREE.HemisphereLight(0x22456f, 0x03060c, 1.15))
  const dir = new THREE.DirectionalLight(0x8dbcff, 1.05)
  dir.position.set(24, 40, 16)
  scene.add(dir)
  const coreLight = new THREE.PointLight(0x2f8dff, 220, 90, 2)
  coreLight.position.copy(CORE)
  scene.add(coreLight)

  // 后期：泛光（移动端关闭，靠叠加光斑近似）
  const useBloom = !mobile
  if (useBloom) {
    composer = new EffectComposer(renderer)
    composer.addPass(new RenderPass(scene, camera))
    const bloom = new UnrealBloomPass(
      new THREE.Vector2(window.innerWidth, window.innerHeight),
      0.86,   // strength
      0.7,    // radius
      0.17    // threshold
    )
    composer.addPass(bloom)
    composer.addPass(new OutputPass())
    log('bloom-on')
  } else {
    log('bloom-off')
  }

  // ---------- 尺寸与交互 ----------
  let camZ = 31
  const resize = () => {
    const w = canvas.clientWidth || window.innerWidth
    const h = canvas.clientHeight || window.innerHeight
    if (!w || !h) return
    // 窄屏时卡片居中，相机后退让核心球露出更多
    camZ = w < 1100 ? 40 : w < 1400 ? 35 : 31
    renderer.setSize(w, h, false)
    composer?.setSize(w, h)
    camera.aspect = w / h
    camera.updateProjectionMatrix()
    if (!started) {
      started = true
      clearTimeout(failTimer)
      log('resized')
    }
  }
  resize()

  const onMouse = (e) => {
    mouse.tx = (e.clientX / window.innerWidth - 0.5) * 2
    mouse.ty = (e.clientY / window.innerHeight - 0.5) * 2
  }
  window.addEventListener('resize', resize)
  window.addEventListener('pointermove', onMouse)
  listeners.push(['resize', resize], ['pointermove', onMouse])

  const LOOK = CORE.clone().add(new THREE.Vector3(0, -0.6, 0))
  // 0.18x 起 THREE.Clock 已废弃，直接用高精度时间戳，避免控制台告警
  const t0 = performance.now()
  let lastMs = t0
  log('built-ok')

  const animate = () => {
    if (disposed || cancelled) return
    raf = requestAnimationFrame(animate)
    const nowMs = performance.now()
    const t = (nowMs - t0) / 1000
    const dt = Math.min(Math.max((nowMs - lastMs) / 1000, 0), 0.05)
    lastMs = nowMs

    // 相机：缓慢环绕 + 呼吸升降 + 鼠标视差
    mouse.x += (mouse.tx - mouse.x) * 0.045
    mouse.y += (mouse.ty - mouse.y) * 0.045
    const orbit = Math.sin(t * 0.075) * 3.2
    camera.position.x = 15 + orbit + mouse.x * 2.2
    camera.position.y = 11 + Math.sin(t * 0.11) * 0.75 - mouse.y * 1.6
    camera.position.z = camZ + Math.cos(t * 0.062) * 2.4
    camera.lookAt(LOOK)

    // 自转
    for (const s of spin) {
      s.obj.rotation.x += s.sx
      s.obj.rotation.y += s.sy
      s.obj.rotation.z += s.sz
    }

    // 呼吸
    for (const p of pulse) {
      const k = 1 + Math.sin(t * p.speed + p.phase) * p.amp
      p.obj.scale.setScalar(p.base * k)
    }

    // shader 时间
    for (const u of shaderUniforms) u.mat.uniforms[u.key].value = t

    // 链路能量包
    for (const pk of packets) {
      pk.t = (pk.t + pk.speed * dt) % 1
      pk.curve.getPointAt(pk.t, pk.sprite.position)
      // 头尾渐隐 + 中段放大
      const fade = Math.min(1, Math.min(pk.t, 1 - pk.t) * 7)
      const s = pk.size * (0.7 + Math.sin(pk.t * Math.PI * 2) * 0.18) * fade
      pk.sprite.scale.set(s, s, 1)
      pk.sprite.material.opacity = 0.35 + 0.65 * fade
    }

    // 楼顶光柱 / 航空灯
    for (const b of beacons) {
      const k = 0.5 + 0.5 * Math.sin(t * 1.8 + b.phase)
      if (b.lamp) {
        b.lamp.material.opacity = 0.25 + 0.75 * k
      } else if (b.sprite) {
        b.sprite.material.opacity = 0.24 + 0.34 * k
      }
    }

    // 扫描环：扩散 → 淡出 → 重置
    for (const s of scans) {
      if (!s.growing) {
        // 核心下方同心环，仅轻微缩放呼吸
        const k = 1 + Math.sin(t * s.speed * 6 + s.phase * Math.PI * 2) * 0.045
        s.mesh.scale.setScalar(k)
        s.mesh.material.opacity = 0.28 + 0.22 * Math.sin(t * 1.4 + s.phase * 6)
        continue
      }
      let p = (t * s.speed + s.phase) % 1
      const scale = 3 + p * 44
      s.mesh.scale.setScalar(scale)
      s.mesh.material.opacity = (1 - p) * (1 - p) * 0.3
    }

    // 尘埃上浮
    dust.position.y = (t * 0.35) % 30
    dustMat.opacity = 0.5 + Math.sin(t * 0.7) * 0.14

    if (composer) composer.render()
    else renderer.render(scene, camera)
  }

  if (reduced) {
    // 弱动效偏好下只画一帧，但仍要走后期，否则静态帧没有泛光
    if (composer) composer.render()
    else renderer.render(scene, camera)
    log('static-render')
  } else {
    animate()
    log('anim-started')
  }

  const onVis = () => {
    if (disposed) return
    cancelAnimationFrame(raf)
    if (!document.hidden && !reduced) animate()
  }
  document.addEventListener('visibilitychange', onVis)
  listeners.push(['visibilitychange', onVis])
})

onBeforeUnmount(() => {
  disposed = true
  cancelAnimationFrame(raf)
  listeners.forEach(([type, fn]) => {
    if (type === 'visibilitychange') document.removeEventListener(type, fn)
    else window.removeEventListener(type, fn)
  })
  listeners.length = 0
  composer?.dispose?.()
  disposeAll()
  renderer?.dispose()
  renderer = null
  scene = null
  composer = null
})
</script>

<style scoped>
.brand-canvas {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  display: block;
}
</style>
