<template>
  <div ref="host" class="scene-host">
    <div v-if="webglFailed" class="scene-fallback">
      <div class="fb-grid">
        <div v-for="(b, i) in slotInfos.slice(0, 9)" :key="i"
             class="fb-building" :class="{ alarm: b.alarm, ghost: !b.real }"
             :style="{ height: (34 + (i % 4) * 12) + 'px' }">
          <span>{{ b.real ? b.name : '示意体块' }}</span>
        </div>
      </div>
      <div class="fb-note">WebGL 不可用，已切换为二维园区示意</div>
    </div>

    <div v-if="hover" class="scene-tooltip" :style="{ left: hover.x + 'px', top: hover.y + 'px' }">
      <div class="tt-title">{{ hover.name }}</div>
      <template v-if="hover.real">
        <div class="tt-row">设备 <b>{{ hover.devices }}</b> 台</div>
        <div class="tt-row">告警 <b :class="{ hot: hover.alarms > 0 }">{{ hover.alarms }}</b> 条</div>
        <div class="tt-hint">点击查看该楼宇</div>
      </template>
      <div v-else class="tt-hint">空间示意体块，未建档，无业务数据</div>
    </div>

    <div class="scene-legend">
      <span><i class="dot ok"></i>已建档楼宇</span>
      <span><i class="dot ghost"></i>空间示意体块（无数据）</span>
      <span><i class="dot warn"></i>告警楼宇</span>
      <span><i class="dot dev"></i>设备标记</span>
      <span class="mock-note">{{ legendNote }}</span>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref, watch, nextTick } from 'vue'
import * as THREE from 'three'
import { GLTFLoader } from 'three/examples/jsm/loaders/GLTFLoader.js'
import { DRACOLoader } from 'three/examples/jsm/loaders/DRACOLoader.js'
import { EffectComposer } from 'three/examples/jsm/postprocessing/EffectComposer.js'
import { RenderPass } from 'three/examples/jsm/postprocessing/RenderPass.js'
import { UnrealBloomPass } from 'three/examples/jsm/postprocessing/UnrealBloomPass.js'
import { ShaderPass } from 'three/examples/jsm/postprocessing/ShaderPass.js'
import { FXAAShader } from 'three/examples/jsm/shaders/FXAAShader.js'
import { OutputPass } from 'three/examples/jsm/postprocessing/OutputPass.js'
import gsap from 'gsap'

/**
 * 园区三维态势（Three.js 0.187）。
 *
 * 数据原则：
 * - 只有 /park/buildings/options 返回的楼宇是「已建档楼宇」，带真实名称、设备数、告警数；
 * - 其余体块是纯视觉的「空间示意体块」，不编造名称、不显示业务数值，图例明确标注；
 * - 告警楼宇取后端「楼宇告警排行」第一名；
 * - GLTFLoader 保留真实 GLB 模型接入点，未提供 modelUrl 时使用程序化园区；
 * - 底部缩略图由本组件用 8 组相机预设实时渲染后导出，不是图片素材、不是假数据。
 */
const props = defineProps({
  buildings: { type: Array, default: () => [] },
  devices: { type: Array, default: () => [] },
  buildingRank: { type: Array, default: () => [] },
  activeId: { type: [Number, String], default: null },
  modelUrl: { type: String, default: '' },
  /** 为 true 时加载 modelUrl 指向的 GLB 真实模型，替换中央示意体块作为园区地标 */
  landmark: { type: Boolean, default: false },
  mock: { type: Boolean, default: true }
})
const emit = defineEmits(['select', 'fallback', 'snapshots'])

const host = ref(null)
const webglFailed = ref(false)
const hover = ref(null)
const slotInfos = ref([])
const legendNote = ref('MOCK 模拟监控 · 程序化园区')

let renderer = null
let scene = null
let camera = null
let raf = 0
let ro = null
let root = null
let snapshotTimer = null
let composer = null
let fxaaPass = null
let dracoLoader = null
let landmarkGroup = null
let landmarkMixer = null
const landmarkAnimRefs = []
const movingCars = []
let riverGroupRef = null
let rippleMatRef = null
let pondEdgeRef = null
const clock3 = new THREE.Clock()
const meshes = []
const buildingGroups = []
const animated = []
const disposables = []
const cameraTarget = new THREE.Vector3(0, 1, 0)
let currentFrustum = 48
let views = []
const BASE_VIEW = { pos: [44, 25, 44], target: [0, 1.5, 0], frustum: 48 }

const SLOT_X = [-13.5, 0, 13.5]
const SLOT_Z = [-11.5, 0, 11.5]
const REAL_SLOTS = [1, 3, 5]
const ALARM_SLOT = 5
/** GLB 真实模型地标占用中央地块（slot 4） */
const LANDMARK_SLOT = 4

/* ---------------- 基础工具 ---------------- */
function track(obj) { disposables.push(obj); return obj }
function seeded(seed) {
  let s = seed >>> 0
  return () => { s = (s * 1103515245 + 12345) & 0x7fffffff; return s / 0x7fffffff }
}
function canvas(w, h) {
  const c = document.createElement('canvas'); c.width = w; c.height = h
  return [c, c.getContext('2d')]
}
function texFrom(c) {
  const t = track(new THREE.CanvasTexture(c))
  t.colorSpace = THREE.SRGBColorSpace
  t.wrapS = t.wrapT = THREE.RepeatWrapping
  return t
}

/** 玻璃幕墙贴图：竖梃 + 楼层线 + 随机亮窗（夜景，512px 高密度）
 *  返回 { map: 幕墙纹理, emissive: 仅亮窗的自发光贴图（黑底），让辉光只作用于窗户 */
function facadeTexture(seed, warm) {
  const [c, ctx] = canvas(512, 512)
  const [ec, ectx] = canvas(512, 512)
  const rnd = seeded(seed)
  ctx.fillStyle = warm ? '#b9794c' : '#8ea3b8'
  ctx.fillRect(0, 0, 512, 512)
  ectx.fillStyle = '#000000'
  ectx.fillRect(0, 0, 512, 512)
  const cols = 22, rows = 9, cw = 512 / cols, rh = 512 / rows
  for (let r = 0; r < rows; r++) {
    for (let col = 0; col < cols; col++) {
      const q = rnd()
      let fill, glow = null
      if (r === 0 && !warm) { fill = q > 0.32 ? 'rgba(255,232,190,0.9)' : 'rgba(150,190,215,0.88)'; glow = q > 0.32 } // 底层大堂亮玻璃
      else if (warm) { fill = q > 0.42 ? 'rgba(255,190,120,0.9)' : 'rgba(150,70,30,0.85)'; glow = q > 0.42 }
      else if (q > 0.68) { fill = 'rgba(255,238,205,0.92)'; glow = true }   // 暖白亮窗
      else if (q > 0.52) { fill = 'rgba(200,224,242,0.88)'; glow = q > 0.62 } // 冷白玻璃（部分发光）
      else if (q > 0.24) fill = 'rgba(96,132,164,0.9)'    // 暗玻璃
      else fill = 'rgba(36,64,90,0.92)'                   // 未亮灯
      ctx.fillStyle = fill
      ctx.fillRect(col * cw + 1.5, r * rh + 2, cw - 3, rh - 4)
      if (glow) {
        // 亮窗色温混合：暖白为主、夹杂冷白，模拟真实楼宇的多种室内光源
        const w2 = rnd()
        ectx.fillStyle = warm
          ? (w2 > 0.35 ? 'rgba(255,186,120,0.95)' : 'rgba(255,214,150,0.95)')
          : (w2 > 0.42 ? 'rgba(255,222,180,0.95)' : 'rgba(206,224,255,0.95)')
        ectx.fillRect(col * cw + 1.5, r * rh + 2, cw - 3, rh - 4)
      }
    }
  }
  // 竖梃：每格细线，每 3 格一根粗立柱；楼层横梁
  ctx.fillStyle = warm ? 'rgba(110,48,18,0.9)' : 'rgba(28,54,78,0.92)'
  for (let col = 0; col <= cols; col++) {
    const thick = col % 3 === 0
    ctx.fillRect(col * cw - (thick ? 2.4 : 1.1), 0, thick ? 4.8 : 2.2, 512)
  }
  for (let r = 0; r <= rows; r++) ctx.fillRect(0, r * rh - 2.4, 512, 4.8)
  // 顶部天空反射 / 底部压暗，形成玻璃纵深
  const grad = ctx.createLinearGradient(0, 0, 0, 512)
  grad.addColorStop(0, 'rgba(190,225,255,0.26)')
  grad.addColorStop(0.5, 'rgba(255,255,255,0)')
  grad.addColorStop(1, 'rgba(8,26,44,0.28)')
  ctx.fillStyle = grad; ctx.fillRect(0, 0, 512, 512)
  return { map: texFrom(c), emissive: texFrom(ec) }
}

function solarTexture() {
  const [c, ctx] = canvas(128, 128)
  ctx.fillStyle = '#0a2340'; ctx.fillRect(0, 0, 128, 128)
  ctx.strokeStyle = 'rgba(90,190,255,0.55)'; ctx.lineWidth = 1
  for (let i = 0; i <= 8; i++) {
    ctx.beginPath(); ctx.moveTo(i * 16, 0); ctx.lineTo(i * 16, 128); ctx.stroke()
    ctx.beginPath(); ctx.moveTo(0, i * 16); ctx.lineTo(128, i * 16); ctx.stroke()
  }
  ctx.fillStyle = 'rgba(40,120,190,0.28)'; ctx.fillRect(0, 0, 128, 128)
  const t = texFrom(c); t.repeat.set(3, 3); return t
}

function glowTexture() {
  const [c, ctx] = canvas(256, 256)
  const g = ctx.createRadialGradient(128, 128, 8, 128, 128, 126)
  g.addColorStop(0, 'rgba(46,140,225,0.38)')
  g.addColorStop(0.45, 'rgba(24,86,160,0.18)')
  g.addColorStop(1, 'rgba(0,0,0,0)')
  ctx.fillStyle = g; ctx.fillRect(0, 0, 256, 256)
  return texFrom(c)
}

function grassTexture() {
  const [c, ctx] = canvas(256, 256)
  const rnd = seeded(99173)
  ctx.fillStyle = '#2e5240'; ctx.fillRect(0, 0, 256, 256)
  for (let i = 0; i < 3200; i++) {
    const x = rnd() * 256, y = rnd() * 256, r = 0.6 + rnd() * 2.6
    ctx.fillStyle = rnd() > 0.52 ? 'rgba(58,102,74,0.55)' : 'rgba(22,48,36,0.5)'
    ctx.beginPath(); ctx.arc(x, y, r, 0, Math.PI * 2); ctx.fill()
  }
  const t = texFrom(c); t.repeat.set(10, 10); return t
}

function vignetteTexture() {
  const [c, ctx] = canvas(256, 256)
  const g = ctx.createRadialGradient(128, 128, 52, 128, 128, 128)
  g.addColorStop(0, 'rgba(10,28,44,0)')
  g.addColorStop(0.58, 'rgba(10,28,44,0)')
  g.addColorStop(0.84, 'rgba(10,28,44,0.28)')
  g.addColorStop(1, 'rgba(10,28,44,0.86)')
  ctx.fillStyle = g; ctx.fillRect(0, 0, 256, 256)
  return texFrom(c)
}

/** 夜空渐变：天顶深蓝 → 地平线微微泛光（与雾色衔接） */
function skyTexture() {
  const [c, ctx] = canvas(64, 256)
  const g = ctx.createLinearGradient(0, 0, 0, 256)
  g.addColorStop(0, '#01040c')
  g.addColorStop(0.5, '#051223')
  g.addColorStop(0.8, '#0a1c2c')
  g.addColorStop(1, '#122a40')
  ctx.fillStyle = g; ctx.fillRect(0, 0, 64, 256)
  const t = texFrom(c)
  t.wrapS = t.wrapT = THREE.ClampToEdgeWrapping
  return t
}

/** 夜景环境贴图场景：渐变天幕 + 远景城市光斑，让幕墙玻璃有可信的反射内容 */
function buildNightEnvironment() {
  const env = new THREE.Scene()
  const sky = skyTexture()
  env.add(new THREE.Mesh(
    track(new THREE.SphereGeometry(60, 20, 14)),
    track(new THREE.MeshBasicMaterial({ map: sky, side: THREE.BackSide }))
  ))
  for (let i = 0; i < 12; i++) {
    const warm = i % 3 === 0
    const glow = new THREE.Mesh(
      track(new THREE.PlaneGeometry(7 + (i % 4) * 2.2, 2.6)),
      track(new THREE.MeshBasicMaterial({ color: warm ? 0xffb36a : 0x4f8fd0, transparent: true, opacity: 0.32 }))
    )
    const ang = (i / 12) * Math.PI * 2
    glow.position.set(Math.cos(ang) * 42, 4.5 + (i % 3) * 3.5, Math.sin(ang) * 42)
    glow.lookAt(0, 6, 0)
    env.add(glow)
  }
  return env
}

/** 沥青路面纹理：深色底 + 碎石噪点 + 轻微车辙亮带 */
function asphaltTexture() {
  const [c, ctx] = canvas(256, 256)
  const rnd = seeded(50511)
  ctx.fillStyle = '#323f47'; ctx.fillRect(0, 0, 256, 256)
  for (let i = 0; i < 1500; i++) {
    const x = rnd() * 256, y = rnd() * 256, r = 0.4 + rnd() * 1.3
    ctx.fillStyle = rnd() > 0.5 ? 'rgba(84,96,106,0.5)' : 'rgba(20,28,34,0.55)'
    ctx.beginPath(); ctx.arc(x, y, r, 0, Math.PI * 2); ctx.fill()
  }
  ctx.fillStyle = 'rgba(76,88,98,0.35)'
  ctx.fillRect(0, 84, 256, 26)
  ctx.fillRect(0, 168, 256, 26)
  return texFrom(c)
}

/** 方环形车道取点：s∈[0,1) 环绕 ±r 矩形一周 */
function rectPos(s, r) {
  const L = 8 * r
  let d = (((s % 1) + 1) % 1) * L
  const side = Math.floor(d / (2 * r)) % 4
  const t = d - side * 2 * r
  if (side === 0) return { x: r, z: -r + t, dx: 0, dz: 1 }
  if (side === 1) return { x: r - t, z: r, dx: -1, dz: 0 }
  if (side === 2) return { x: -r, z: r - t, dx: 0, dz: -1 }
  return { x: -r + t, z: -r, dx: 1, dz: 0 }
}

/** 行驶车流：外环顺时针、内环逆时针，车头暖白灯 + 车尾红灯 */
function buildTraffic() {
  const colors = [0x1d2b38, 0x5a2525, 0x25405a, 0x6b6f76, 0x2e4a3a, 0x705c33, 0x30343d, 0x59402c]
  for (let i = 0; i < 10; i++) {
    const g = new THREE.Group()
    const body = new THREE.Mesh(
      track(new THREE.BoxGeometry(0.95, 0.26, 0.46)),
      track(new THREE.MeshStandardMaterial({ color: colors[i % colors.length], roughness: 0.45, metalness: 0.45 }))
    )
    body.position.y = 0.16
    const cab = new THREE.Mesh(
      track(new THREE.BoxGeometry(0.52, 0.18, 0.4)),
      track(new THREE.MeshStandardMaterial({ color: 0x0d1620, roughness: 0.25, metalness: 0.6 }))
    )
    cab.position.set(-0.04, 0.36, 0)
    const head = new THREE.Mesh(
      track(new THREE.BoxGeometry(0.06, 0.05, 0.36)),
      track(new THREE.MeshBasicMaterial({ color: 0xfff1c4 }))
    )
    head.position.set(0.48, 0.16, 0)
    const tail = new THREE.Mesh(
      track(new THREE.BoxGeometry(0.05, 0.05, 0.36)),
      track(new THREE.MeshBasicMaterial({ color: 0xff3b30 }))
    )
    tail.position.set(-0.49, 0.16, 0)
    g.add(body, cab, head, tail)
    g.userData.s = i / 10
    g.userData.speed = 0.006 + (i % 4) * 0.0011
    g.userData.dir = i % 2 === 0 ? 1 : -1
    g.userData.ring = i % 2 === 0 ? 21.4 : 20.1
    root.add(g)
    movingCars.push(g)
  }
}

function makeSprite(w, h, draw, scaleX, scaleY) {
  const [c, ctx] = canvas(w, h)
  draw(ctx, w, h)
  const t = texFrom(c)
  const m = track(new THREE.SpriteMaterial({ map: t, transparent: true, depthTest: false, depthWrite: false }))
  const s = new THREE.Sprite(m)
  s.scale.set(scaleX, scaleY, 1)
  return s
}

/** 楼宇信息卡：只有真实楼宇才显示数值 */
function infoCard(name, devices, alarms) {
  return makeSprite(320, 92, (ctx, w, h) => {
    ctx.fillStyle = 'rgba(6,24,44,0.9)'
    ctx.strokeStyle = 'rgba(79,208,255,0.85)'; ctx.lineWidth = 2
    const r = 10
    ctx.beginPath()
    ctx.moveTo(r, 1); ctx.lineTo(w - r, 1); ctx.quadraticCurveTo(w - 1, 1, w - 1, r)
    ctx.lineTo(w - 1, h - r); ctx.quadraticCurveTo(w - 1, h - 1, w - r, h - 1)
    ctx.lineTo(r, h - 1); ctx.quadraticCurveTo(1, h - 1, 1, h - r)
    ctx.lineTo(1, r); ctx.quadraticCurveTo(1, 1, r, 1); ctx.closePath()
    ctx.fill(); ctx.stroke()
    ctx.fillStyle = '#eaf6ff'; ctx.font = 'bold 26px "Microsoft YaHei", sans-serif'
    ctx.textAlign = 'left'; ctx.textBaseline = 'middle'
    ctx.fillText(name, 16, 30)
    ctx.fillStyle = '#7fb6e0'; ctx.font = '19px "Microsoft YaHei", sans-serif'
    ctx.fillText(`设备 ${devices} 台   ·   告警 ${alarms} 条`, 16, 64)
    ctx.fillStyle = '#4fd0ff'; ctx.fillRect(0, 0, 4, h)
  }, 5.0, 1.45)
}

function pinSprite(color) {
  return makeSprite(96, 96, (ctx) => {
    ctx.beginPath(); ctx.arc(48, 48, 30, 0, Math.PI * 2)
    ctx.fillStyle = 'rgba(20,190,180,0.18)'; ctx.fill()
    ctx.lineWidth = 4; ctx.strokeStyle = color; ctx.stroke()
    ctx.beginPath(); ctx.arc(48, 48, 15, 0, Math.PI * 2)
    ctx.fillStyle = color; ctx.fill()
  }, 1.5, 1.5)
}

function warnSprite() {
  return makeSprite(160, 160, (ctx) => {
    ctx.shadowColor = 'rgba(255,140,50,0.9)'; ctx.shadowBlur = 22
    ctx.beginPath(); ctx.moveTo(80, 16); ctx.lineTo(150, 138); ctx.lineTo(10, 138); ctx.closePath()
    ctx.fillStyle = '#ff8a3d'; ctx.fill()
    ctx.shadowBlur = 0
    ctx.lineWidth = 6; ctx.strokeStyle = '#ffd9ae'; ctx.stroke()
    ctx.fillStyle = '#3a1605'; ctx.font = 'bold 76px sans-serif'
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle'; ctx.fillText('!', 80, 92)
  }, 2.2, 2.2)
}

function parkingSprite() {
  return makeSprite(96, 96, (ctx) => {
    ctx.fillStyle = 'rgba(18,74,140,0.85)'
    ctx.strokeStyle = '#63c8ff'; ctx.lineWidth = 4
    ctx.beginPath(); ctx.roundRect(12, 12, 72, 72, 12); ctx.fill(); ctx.stroke()
    ctx.fillStyle = '#d6f0ff'; ctx.font = 'bold 58px sans-serif'
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle'; ctx.fillText('P', 48, 50)
  }, 1.5, 1.5)
}

/* ---------------- 地面 / 道路 / 绿化 / 水 / 灯 ---------------- */
function buildGround() {
  const ground = new THREE.Mesh(
    track(new THREE.PlaneGeometry(60, 60)),
    track(new THREE.MeshStandardMaterial({ map: grassTexture(), color: 0x7a9080,
      roughness: 0.98, metalness: 0.03, emissive: 0x16281e, emissiveIntensity: 0.3, envMapIntensity: 0.2 }))
  )
  ground.rotation.x = -Math.PI / 2; ground.position.y = -0.05
  ground.receiveShadow = true
  root.add(ground)

  const glow = new THREE.Mesh(
    track(new THREE.PlaneGeometry(58, 58)),
    track(new THREE.MeshBasicMaterial({ map: glowTexture(), transparent: true, opacity: 0.45,
      depthWrite: false, blending: THREE.AdditiveBlending }))
  )
  glow.rotation.x = -Math.PI / 2; glow.position.y = 0.012
  root.add(glow)

  const grid = new THREE.GridHelper(60, 30, 0x1d5488, 0x143450)
  grid.material.transparent = true; grid.material.opacity = 0.22; grid.position.y = 0.02
  root.add(grid)

  const roadMat = track(new THREE.MeshStandardMaterial({ map: asphaltTexture(), roughness: 0.94, metalness: 0.04 }))
  const roads = [
    { w: 56, d: 2.7, x: 0, z: -5.9 }, { w: 56, d: 2.7, x: 0, z: 5.9 },
    { w: 2.7, d: 56, x: -6.8, z: 0 }, { w: 2.7, d: 56, x: 6.8, z: 0 },
    { w: 56, d: 2.2, x: 0, z: -20.5 }, { w: 56, d: 2.2, x: 0, z: 20.5 },
    { w: 2.2, d: 56, x: -20.5, z: 0 }, { w: 2.2, d: 56, x: 20.5, z: 0 }
  ]
  roads.forEach((r) => {
    const m = new THREE.Mesh(track(new THREE.BoxGeometry(r.w, 0.06, r.d)), roadMat)
    m.position.set(r.x, 0.035, r.z); root.add(m)
  })

  // 主干道两侧路缘石 + 人行道浅色铺装
  const curbMat = track(new THREE.MeshStandardMaterial({ color: 0x5a6771, roughness: 0.85 }))
  const walkMat = track(new THREE.MeshStandardMaterial({ color: 0x39444d, roughness: 0.92 }))
  for (const z of [-5.9, 5.9]) {
    for (const s of [-1, 1]) {
      const walk = new THREE.Mesh(track(new THREE.BoxGeometry(56, 0.07, 1.0)), walkMat)
      walk.position.set(0, 0.04, z + s * 2.0); root.add(walk)
      const curb = new THREE.Mesh(track(new THREE.BoxGeometry(56, 0.09, 0.18)), curbMat)
      curb.position.set(0, 0.055, z + s * 1.55); root.add(curb)
    }
  }
  for (const x of [-6.8, 6.8]) {
    for (const s of [-1, 1]) {
      const walk = new THREE.Mesh(track(new THREE.BoxGeometry(1.0, 0.07, 56)), walkMat)
      walk.position.set(x + s * 2.1, 0.04, 0); root.add(walk)
      const curb = new THREE.Mesh(track(new THREE.BoxGeometry(0.18, 0.09, 56)), curbMat)
      curb.position.set(x + s * 1.65, 0.055, 0); root.add(curb)
    }
  }

  const dashGeo = track(new THREE.BoxGeometry(1.1, 0.02, 0.12))
  const dashMat = track(new THREE.MeshBasicMaterial({ color: 0xc7dfe9, transparent: true, opacity: 0.55 }))
  const dashCount = 160
  const dashes = new THREE.InstancedMesh(dashGeo, dashMat, dashCount)
  const dummy = new THREE.Object3D()
  let di = 0
  for (const z of [-5.9, 5.9, -20.5, 20.5]) {
    for (let x = -26; x <= 26 && di < dashCount; x += 3.2) {
      dummy.position.set(x, 0.075, z); dummy.rotation.y = 0; dummy.scale.set(1, 1, 1); dummy.updateMatrix()
      dashes.setMatrixAt(di++, dummy.matrix)
    }
  }
  for (const x of [-6.8, 6.8, -20.5, 20.5]) {
    for (let z = -26; z <= 26 && di < dashCount; z += 3.2) {
      dummy.position.set(x, 0.075, z); dummy.rotation.y = Math.PI / 2; dummy.updateMatrix()
      dashes.setMatrixAt(di++, dummy.matrix)
    }
  }
  dashes.count = di; dashes.instanceMatrix.needsUpdate = true
  root.add(dashes)

  const crossMat = track(new THREE.MeshBasicMaterial({ color: 0xd8e8f2, transparent: true, opacity: 0.4 }))
  const crossings = new THREE.InstancedMesh(
    track(new THREE.BoxGeometry(0.22, 0.02, 1.4)), crossMat, 60)
  let xi = 0
  for (const [cx, cz] of [[-6.8, -5.9], [6.8, -5.9], [-6.8, 5.9], [6.8, 5.9]]) {
    for (let k = -2; k <= 2; k++) {
      dummy.position.set(cx + k * 0.55, 0.08, cz + 1.9)
      dummy.rotation.set(0, 0, 0); dummy.scale.set(1, 1, 1); dummy.updateMatrix()
      crossings.setMatrixAt(xi++, dummy.matrix)
      dummy.position.set(cx + 1.9, 0.08, cz + k * 0.55)
      dummy.rotation.set(0, Math.PI / 2, 0); dummy.updateMatrix()
      crossings.setMatrixAt(xi++, dummy.matrix)
    }
  }
  crossings.count = xi; crossings.instanceMatrix.needsUpdate = true
  root.add(crossings)

  // 斜向滨水河道（Group 绕 Y 旋转，避免规则矩形）
  const riverGroup = new THREE.Group()
  riverGroup.position.set(17, 0, 3)
  riverGroup.rotation.y = 0.62
  const waterMat = track(new THREE.MeshStandardMaterial({ color: 0x082f52, transparent: true, opacity: 0.88,
    roughness: 0.2, metalness: 0.5, emissive: 0x061c33, emissiveIntensity: 0.35, side: THREE.DoubleSide }))
  const river = new THREE.Mesh(track(new THREE.PlaneGeometry(6.4, 78)), waterMat)
  river.rotation.x = -Math.PI / 2
  river.position.y = 0.05
  riverGroup.add(river)
  const bankMat = track(new THREE.MeshStandardMaterial({ color: 0x33484f, roughness: 0.9 }))
  for (const sx of [-2.85, 2.85]) {
    const bank = new THREE.Mesh(track(new THREE.BoxGeometry(0.2, 0.11, 78)), bankMat)
    bank.position.set(sx, 0.08, 0)
    bank.receiveShadow = true
    riverGroup.add(bank)
  }
  const rippleMat = track(new THREE.LineBasicMaterial({ color: 0x6fb6d8, transparent: true, opacity: 0.18 }))
  for (let i = 0; i < 14; i++) {
    const z = -36 + i * 5.4
    riverGroup.add(new THREE.Line(track(new THREE.BufferGeometry().setFromPoints([
      new THREE.Vector3(-2.5 + (i % 3) * 0.6, 0.08, z),
      new THREE.Vector3(1.6 + (i % 3) * 0.6, 0.08, z)
    ])), rippleMat))
  }
  root.add(riverGroup)
  riverGroupRef = riverGroup
  rippleMatRef = rippleMat

  // 园区中央小水景（参考图中的内湖）
  const pond = new THREE.Mesh(
    track(new THREE.CircleGeometry(3.1, 40)),
    track(new THREE.MeshStandardMaterial({ color: 0x0d4f78, transparent: true, opacity: 0.92,
      roughness: 0.15, metalness: 0.55, emissive: 0x0a3458, emissiveIntensity: 0.6 }))
  )
  pond.rotation.x = -Math.PI / 2
  pond.scale.set(1.5, 1, 1)
  pond.position.set(-7.6, 0.06, 6.2)
  root.add(pond)
  const pondEdge = new THREE.Mesh(
    track(new THREE.RingGeometry(3.05, 3.35, 48)),
    track(new THREE.MeshBasicMaterial({ color: 0x86b6c8, transparent: true, opacity: 0.55, side: THREE.DoubleSide }))
  )
  pondEdge.rotation.x = -Math.PI / 2
  pondEdge.scale.set(1.5, 1, 1)
  pondEdge.position.set(-7.6, 0.08, 6.2)
  root.add(pondEdge)
  pondEdgeRef = pondEdge

  const rnd = seeded(20261110)
  const treeCount = 520
  const cluster = 3
  const canopy = new THREE.InstancedMesh(
    track(new THREE.SphereGeometry(0.7, 9, 7)),
    track(new THREE.MeshStandardMaterial({ color: 0xa8c0ac, roughness: 1, envMapIntensity: 0.18 })), treeCount * cluster)
  const trunk = new THREE.InstancedMesh(
    track(new THREE.CylinderGeometry(0.09, 0.12, 0.7, 5)),
    track(new THREE.MeshStandardMaterial({ color: 0x2e4034, roughness: 1, envMapIntensity: 0.15 })), treeCount)
  const greens = [new THREE.Color(0x3f6b50), new THREE.Color(0x4d7a5e), new THREE.Color(0x35604a),
    new THREE.Color(0x5c8a6e), new THREE.Color(0x48755c)]
  let ti = 0, cIdx = 0
  const avoid = [-5.9, 5.9, -20.5, 20.5, -6.8, 6.8]
  for (let i = 0; i < treeCount * 8 && ti < treeCount; i++) {
    const x = (rnd() - 0.5) * 54
    const z = (rnd() - 0.5) * 54
    const nearBuilding = SLOT_X.some((sx) => Math.abs(x - sx) < 5.8) && SLOT_Z.some((sz) => Math.abs(z - sz) < 5.2)
    const nearRoad = avoid.some((p) => Math.abs(x - p) < 1.9 || Math.abs(z - p) < 1.9)
    const nearWater = (x > 12 && z > -18) || (Math.abs(x + 7.6) < 5.2 && Math.abs(z - 6.2) < 4)
    if (nearBuilding || nearRoad || nearWater) continue
    const s = 0.65 + rnd() * 0.75
    for (let k = 0; k < cluster; k++) {
      const ox = k === 0 ? 0 : (rnd() - 0.5) * 0.85
      const oz = k === 0 ? 0 : (rnd() - 0.5) * 0.85
      const oy = k === 0 ? 0 : 0.18 + rnd() * 0.32
      const ss = s * (k === 0 ? 1 : 0.56 + rnd() * 0.24)
      dummy.position.set(x + ox, 0.62 * ss + 0.3 + oy, z + oz)
      dummy.scale.set(ss, ss * 1.08, ss)
      dummy.rotation.set(0, rnd() * Math.PI, 0); dummy.updateMatrix()
      canopy.setMatrixAt(cIdx, dummy.matrix)
      canopy.setColorAt(cIdx, greens[Math.floor(rnd() * greens.length)])
      cIdx++
    }
    dummy.position.set(x, 0.35, z); dummy.scale.set(1, 1, 1); dummy.rotation.set(0, 0, 0)
    dummy.updateMatrix(); trunk.setMatrixAt(ti, dummy.matrix)
    ti++
  }
  canopy.count = cIdx; trunk.count = ti
  canopy.instanceMatrix.needsUpdate = true; trunk.instanceMatrix.needsUpdate = true
  if (canopy.instanceColor) canopy.instanceColor.needsUpdate = true
  root.add(trunk); root.add(canopy)

  const lampCount = 72
  const poles = new THREE.InstancedMesh(
    track(new THREE.CylinderGeometry(0.045, 0.055, 1.5, 5)),
    track(new THREE.MeshStandardMaterial({ color: 0x2a4a63, roughness: 0.8 })), lampCount)
  const bulbs = new THREE.InstancedMesh(
    track(new THREE.SphereGeometry(0.14, 6, 6)),
    track(new THREE.MeshBasicMaterial({ color: 0xa8e6ff })), lampCount)
  let li = 0
  for (const p of [-5.9, 5.9, -20.5, 20.5]) {
    for (let q = -24; q <= 24 && li < lampCount; q += 6) {
      dummy.position.set(q, 0.78, p + 1.7); dummy.rotation.set(0, 0, 0); dummy.scale.set(1, 1, 1); dummy.updateMatrix()
      poles.setMatrixAt(li, dummy.matrix)
      dummy.position.set(q, 1.6, p + 1.7); dummy.updateMatrix(); bulbs.setMatrixAt(li, dummy.matrix)
      li++
    }
  }
  poles.count = bulbs.count = li
  poles.instanceMatrix.needsUpdate = true; bulbs.instanceMatrix.needsUpdate = true
  root.add(poles); root.add(bulbs)

  // 路灯在地面投下暖色光斑（真实夜景关键细节）
  const spotMat = track(new THREE.MeshBasicMaterial({ map: glowTexture(), transparent: true,
    depthWrite: false, blending: THREE.AdditiveBlending, color: 0xffc27a, opacity: 0.5 }))
  const spots = new THREE.InstancedMesh(track(new THREE.PlaneGeometry(4.4, 4.4)), spotMat, lampCount)
  let si = 0
  for (const p of [-5.9, 5.9, -20.5, 20.5]) {
    for (let q = -24; q <= 24 && si < lampCount; q += 6) {
      dummy.position.set(q, 0.085, p + 1.7)
      dummy.rotation.set(-Math.PI / 2, 0, 0)
      dummy.scale.set(1, 1, 1); dummy.updateMatrix()
      spots.setMatrixAt(si++, dummy.matrix)
    }
  }
  spots.count = si; spots.instanceMatrix.needsUpdate = true
  root.add(spots)

  // 环路行驶车流（动态元素，animate 中更新）
  buildTraffic()

  for (const [x, z] of [[-19, 11.5], [19, -11.5], [0, 20.5]]) {
    const p = parkingSprite(); p.position.set(x, 1.7, z); root.add(p)
  }

  // 停车区车辆（纯视觉设施，不承载业务数据）
  const carGeo = track(new THREE.BoxGeometry(0.85, 0.32, 0.42))
  const carMat = track(new THREE.MeshStandardMaterial({ color: 0x7d97a8, roughness: 0.6, metalness: 0.35 }))
  const cars = new THREE.InstancedMesh(carGeo, carMat, 30)
  let ci = 0
  for (let row = 0; row < 3; row++) {
    for (let col = 0; col < 10; col++) {
      dummy.position.set(16.5 + col * 0.95, 0.2, 7 + row * 1.5)
      dummy.rotation.set(0, 0, 0); dummy.scale.set(1, 1, 1); dummy.updateMatrix()
      cars.setMatrixAt(ci++, dummy.matrix)
    }
  }
  cars.count = ci; cars.instanceMatrix.needsUpdate = true
  root.add(cars)
  const bayMat = track(new THREE.MeshBasicMaterial({ color: 0xb9d4e4, transparent: true, opacity: 0.45 }))
  for (let k = 0; k <= 10; k++) {
    const bay = new THREE.Mesh(track(new THREE.BoxGeometry(0.05, 0.01, 4.6)), bayMat)
    bay.position.set(16.05 + k * 0.95, 0.085, 8.5)
    root.add(bay)
  }

  const vignette = new THREE.Mesh(
    track(new THREE.PlaneGeometry(74, 74)),
    track(new THREE.MeshBasicMaterial({ map: vignetteTexture(), transparent: true,
      depthWrite: false, depthTest: false }))
  )
  vignette.rotation.x = -Math.PI / 2
  vignette.position.y = 0.22
  vignette.renderOrder = 3
  root.add(vignette)

  root.add(new THREE.LineLoop(
    track(new THREE.BufferGeometry().setFromPoints([
      new THREE.Vector3(-27, 0.09, -27), new THREE.Vector3(27, 0.09, -27),
      new THREE.Vector3(27, 0.09, 27), new THREE.Vector3(-27, 0.09, 27)
    ])),
    track(new THREE.LineBasicMaterial({ color: 0x2f8fd0, transparent: true, opacity: 0.5 }))
  ))
}

/* ---------------- 楼宇 ---------------- */
function slotPos(slot) {
  const jx = ((slot * 13) % 5 - 2) * 0.85
  const jz = ((slot * 7) % 5 - 2) * 0.8
  return { x: SLOT_X[slot % 3] + jx, z: SLOT_Z[Math.floor(slot / 3)] + jz }
}

function buildSlotInfos() {
  const real = (props.buildings || []).filter((b) => b && b.id != null).slice(0, 9)
  const rank = props.buildingRank || []
  const alarmName = rank.length ? rank[0].name : null
  const alarmIdx = Math.max(0, real.findIndex((b) => (b.name || b.label) === alarmName))
  const rankOf = (name) => {
    const hit = rank.find((r) => r.name === name)
    return hit ? Number(hit.value) || 0 : 0
  }
  const deviceCountOf = (id) => (props.devices || []).filter((d) => String(d.buildingId) === String(id)).length

  const assigned = new Map()
  const others = real.filter((_, i) => i !== alarmIdx)
  REAL_SLOTS.filter((s) => s !== ALARM_SLOT).forEach((s, i) => { if (others[i]) assigned.set(s, others[i]) })
  if (real[alarmIdx]) assigned.set(ALARM_SLOT, real[alarmIdx])

  const list = []
  for (let slot = 0; slot < 9; slot++) {
    const b = assigned.get(slot)
    if (b) {
      list.push({ slot, real: true, id: b.id, name: b.name || b.label || ('楼宇 ' + b.id),
        devices: deviceCountOf(b.id), alarms: rankOf(b.name || b.label),
        alarm: slot === ALARM_SLOT && !!real[alarmIdx] })
    } else {
      list.push({ slot, real: false, id: null, name: '空间示意体块', devices: null, alarms: null, alarm: false })
    }
  }
  slotInfos.value = list
  const n = list.filter((x) => x.real).length
  legendNote.value = `${props.mock ? 'MOCK 模拟监控' : '监控数据'} · ${n} 栋已建档 / ${9 - n} 处空间示意体块（无业务数据）`
  return list
}

function makeBuilding(info) {
  const slot = info.slot
  const { x, z } = slotPos(slot)
  const rnd = seeded(700 + slot * 31)
  const w = 8.0 + rnd() * 1.5
  const d = 6.8 + rnd() * 1.2
  const h = 3.3 + (slot * 7 % 3) * 0.55 + rnd() * 0.35
  const podiumH = 0.75
  const alarm = info.alarm

  const group = new THREE.Group()
  group.position.set(x, 0, z)
  group.rotation.y = ((slot % 3) - 1) * 0.085
  group.userData = { ...info, h }

  const facade = facadeTexture(alarm ? 31 + slot : 101 + slot * 17, alarm)
  const facadeMat = track(new THREE.MeshStandardMaterial({
    map: facade.map, emissiveMap: facade.emissive,
    emissive: new THREE.Color(alarm ? 0xff8a3d : 0xffd6a0),
    emissiveIntensity: alarm ? 1.0 : 0.72,
    metalness: 0.3, roughness: 0.46, color: 0xffffff,
    envMapIntensity: 0.9
  }))
  // 告警楼：半透明橙色玻璃盒，能看到内部线框
  if (alarm) { facadeMat.transparent = true; facadeMat.opacity = 0.78; facadeMat.side = THREE.DoubleSide }
  const podiumMat = track(new THREE.MeshStandardMaterial({
    color: alarm ? 0x9c5527 : 0x8fa8bd, metalness: 0.25, roughness: 0.72,
    emissive: alarm ? 0x7a3410 : 0x1a3348, emissiveIntensity: 0.4
  }))
  const roofMat = track(new THREE.MeshStandardMaterial({
    color: alarm ? 0xb06a34 : 0x7b90a4, metalness: 0.3, roughness: 0.62,
    emissive: alarm ? 0x6b3312 : 0x183247, emissiveIntensity: 0.2
  }))

  const podium = new THREE.Mesh(track(new THREE.BoxGeometry(w + 1.1, podiumH, d + 0.9)), podiumMat)
  podium.position.y = podiumH / 2
  podium.castShadow = true; podium.receiveShadow = true
  group.add(podium)
  const lobby = new THREE.Mesh(
    track(new THREE.BoxGeometry(w + 0.08, 0.1, d + 0.08)),
    track(new THREE.MeshBasicMaterial({ color: alarm ? 0xffb066 : 0xffe0ae,
      transparent: true, opacity: 0.42, depthWrite: false }))
  )
  lobby.position.y = podiumH + 0.05
  group.add(lobby)

  const towerGeo = track(new THREE.BoxGeometry(w, h, d))
  const tower = new THREE.Mesh(towerGeo, facadeMat)
  tower.position.y = podiumH + h / 2
  tower.castShadow = true; tower.receiveShadow = true
  tower.userData = group.userData
  group.add(tower)
  meshes.push(tower)

  const edges = new THREE.LineSegments(
    track(new THREE.EdgesGeometry(towerGeo)),
    track(new THREE.LineBasicMaterial({ color: alarm ? 0xffb066 : 0x9fd0f0, transparent: true, opacity: alarm ? 1 : 0.38 }))
  )
  edges.position.y = podiumH + h / 2
  group.add(edges)

  // 告警楼：逐层橙色线框，形成参考图的橙色半透明盒子
  if (alarm) {
    const ringMat = track(new THREE.LineBasicMaterial({ color: 0xffa257, transparent: true, opacity: 0.75 }))
    const hw = w / 2 + 0.03, hd = d / 2 + 0.03
    for (let k = 1; k < 4; k++) {
      const y = podiumH + h * k / 4
      group.add(new THREE.LineLoop(track(new THREE.BufferGeometry().setFromPoints([
        new THREE.Vector3(-hw, y, -hd), new THREE.Vector3(hw, y, -hd),
        new THREE.Vector3(hw, y, hd), new THREE.Vector3(-hw, y, hd)
      ])), ringMat))
    }
    const vpts = []
    for (let c = 1; c < 6; c++) {
      const vx = -hw + (2 * hw) * c / 6
      for (const vz of [-hd, hd]) {
        vpts.push(new THREE.Vector3(vx, podiumH, vz), new THREE.Vector3(vx, podiumH + h, vz))
      }
      for (const vy of [podiumH, podiumH + h]) {
        vpts.push(new THREE.Vector3(-hw, vy, -hd), new THREE.Vector3(hw, vy, -hd))
      }
    }
    group.add(new THREE.LineSegments(track(new THREE.BufferGeometry().setFromPoints(vpts)), ringMat))
  }

  const cap = new THREE.Mesh(track(new THREE.BoxGeometry(w + 0.42, 0.22, d + 0.42)), roofMat)
  cap.position.y = podiumH + h + 0.06
  cap.castShadow = true
  group.add(cap)
  const solarMat = track(new THREE.MeshStandardMaterial({ map: solarTexture(), metalness: 0.72,
    roughness: 0.3, emissive: 0x08243e, emissiveIntensity: 0.45, side: THREE.DoubleSide,
    envMapIntensity: 0.8 }))
  const panelGeo = track(new THREE.PlaneGeometry(w * 0.25, d * 0.3))
  const panelFrameMat = track(new THREE.LineBasicMaterial({ color: 0x8fd0f5, transparent: true, opacity: 0.6 }))
  for (let px = 0; px < 3; px++) {
    for (let pz = 0; pz < 2; pz++) {
      const panel = new THREE.Mesh(panelGeo, solarMat)
      panel.rotation.x = -Math.PI / 2 + 0.045
      panel.position.set(-w * 0.28 + px * w * 0.28, podiumH + h + 0.22, -d * 0.17 + pz * d * 0.34)
      panel.castShadow = true
      group.add(panel)
      const frame = new THREE.LineSegments(track(new THREE.EdgesGeometry(panelGeo)), panelFrameMat)
      frame.rotation.copy(panel.rotation)
      frame.position.copy(panel.position)
      frame.position.y += 0.008
      group.add(frame)
    }
  }
  for (let k = 0; k < 2; k++) {
    const unit = new THREE.Mesh(track(new THREE.BoxGeometry(0.85, 0.48, 0.8)), roofMat)
    unit.position.set(w * 0.27, podiumH + h + 0.42, -d * 0.3 + k * 1.2)
    group.add(unit)
  }

  let roofY = podiumH + h
  if (slot % 3 === 0) {
    const topGeo = track(new THREE.BoxGeometry(w * 0.56, 1.5, d * 0.6))
    const top = new THREE.Mesh(topGeo, facadeMat)
    top.position.set(-w * 0.16, roofY + 0.75, -d * 0.12)
    group.add(top)
    const topEdge = new THREE.LineSegments(
      track(new THREE.EdgesGeometry(topGeo)),
      track(new THREE.LineBasicMaterial({ color: 0x59b6ea, transparent: true, opacity: 0.45 }))
    )
    topEdge.position.copy(top.position)
    group.add(topEdge)
    roofY += 1.5
    // 楼顶天线 + 航空信标（红色闪烁）
    const antenna = new THREE.Mesh(
      track(new THREE.CylinderGeometry(0.03, 0.055, 1.4, 5)),
      roofMat
    )
    antenna.position.set(w * 0.3, roofY + 0.75, d * 0.26)
    group.add(antenna)
    const beaconMat = track(new THREE.MeshBasicMaterial({ color: 0xff4444, transparent: true, opacity: 0.9 }))
    const beacon = new THREE.Mesh(track(new THREE.SphereGeometry(0.09, 6, 6)), beaconMat)
    beacon.position.set(w * 0.3, roofY + 1.5, d * 0.26)
    group.add(beacon)
    animated.push({ obj: beacon, kind: 'beacon', mat: beaconMat })
  }

  if (info.real) {
    const line = new THREE.Line(
      track(new THREE.BufferGeometry().setFromPoints([
        new THREE.Vector3(0, roofY + 0.2, 0), new THREE.Vector3(0, roofY + 3.0, 0)
      ])),
      track(new THREE.LineBasicMaterial({ color: alarm ? 0xffa257 : 0x36d6c8, transparent: true, opacity: 0.8 }))
    )
    group.add(line)
    const pin = pinSprite(alarm ? '#ff9a4d' : '#36d6c8')
    pin.position.set(0, roofY + 1.05, 0)
    group.add(pin)
    animated.push({ obj: pin, kind: 'pin', base: pin.position.y })
    const card = infoCard(info.name, info.devices, info.alarms)
    card.position.set(alarm ? 5.2 : 0, roofY + (alarm ? 2.3 : 3.1), 0)
    group.add(card)
    animated.push({ obj: card, kind: 'card', base: card.position.y })
  } else {
    const dot = new THREE.Mesh(
      track(new THREE.SphereGeometry(0.13, 6, 6)),
      track(new THREE.MeshBasicMaterial({ color: 0x2d6a9c, transparent: true, opacity: 0.6 }))
    )
    dot.position.set(0, roofY + 0.5, 0)
    group.add(dot)
  }

  if (alarm) {
    const halo = new THREE.Mesh(
      track(new THREE.RingGeometry(w * 0.58, w * 0.74, 48)),
      track(new THREE.MeshBasicMaterial({ color: 0xff8a3d, transparent: true, opacity: 0.34,
        side: THREE.DoubleSide, depthWrite: false, blending: THREE.AdditiveBlending }))
    )
    halo.rotation.x = -Math.PI / 2; halo.position.y = 0.1
    group.add(halo)
    animated.push({ obj: halo, kind: 'halo' })

    const beam = new THREE.Mesh(
      track(new THREE.CylinderGeometry(0.055, 0.3, 3.4, 8, 1, true)),
      track(new THREE.MeshBasicMaterial({ color: 0xff8a3d, transparent: true, opacity: 0.28,
        depthWrite: false, blending: THREE.AdditiveBlending, side: THREE.DoubleSide }))
    )
    beam.position.set(0, roofY + 1.7, 0)
    group.add(beam)

    // 地面扩散扫描环（告警楼宇科技感）
    const scan = new THREE.Mesh(
      track(new THREE.RingGeometry(0.86, 1.0, 48)),
      track(new THREE.MeshBasicMaterial({ color: 0xffa257, transparent: true, opacity: 0.5,
        side: THREE.DoubleSide, depthWrite: false, blending: THREE.AdditiveBlending }))
    )
    scan.rotation.x = -Math.PI / 2
    scan.position.y = 0.12
    group.add(scan)
    animated.push({ obj: scan, kind: 'scan' })

    const warn = warnSprite()
    warn.position.set(0, roofY + 3.05, 0)
    group.add(warn)
    animated.push({ obj: warn, kind: 'warn', base: warn.position.y })

    const light = new THREE.PointLight(0xff8a3d, 28, 22)
    light.position.set(0, roofY + 1.5, 0)
    group.add(light)
  }

  root.add(group)
  buildingGroups.push({ group, mesh: tower, h: roofY, info, x, z })
}

function buildBuildings() {
  buildSlotInfos().forEach(makeBuilding)
  buildingGroups.forEach((b, i) => {
    b.group.scale.y = 0.01
    b.group.position.y = -b.h
    gsap.to(b.group.scale, { y: 1, duration: 0.85, delay: 0.045 * i, ease: 'power3.out' })
    // 最后一栋入场完成后 800ms 再导出缩略图，避免慢帧率下截到空园区
    gsap.to(b.group.position, { y: 0, duration: 0.85, delay: 0.045 * i, ease: 'power3.out',
      onComplete: i === buildingGroups.length - 1
        ? () => { if (snapshotTimer) clearTimeout(snapshotTimer); snapshotTimer = setTimeout(captureSnapshots, 800) }
        : undefined })
  })
}

/** GLTF / GLB 真实模型地标接入点（DRACO 解码 + 尺寸归一化 + 替换中央示意体块） */
function hideCentralGhost(hide) {
  const entry = buildingGroups.find((b) => b.info.slot === LANDMARK_SLOT)
  if (!entry) return
  if (hide && entry.group.parent) {
    root.remove(entry.group)
    const mi = meshes.indexOf(entry.mesh)
    if (mi >= 0) meshes.splice(mi, 1)
  } else if (!hide && !entry.group.parent) {
    root.add(entry.group)
    if (!meshes.includes(entry.mesh)) meshes.push(entry.mesh)
  }
}

function disposeObjectTree(obj) {
  obj.traverse((o) => {
    if (o.geometry) o.geometry.dispose()
    if (o.material) {
      const mats = Array.isArray(o.material) ? o.material : [o.material]
      mats.forEach((m) => { m.dispose(); if (m.map) m.map.dispose() })
    }
  })
}

function removeLandmark(silent) {
  landmarkAnimRefs.forEach((a) => { const i = animated.indexOf(a); if (i >= 0) animated.splice(i, 1) })
  landmarkAnimRefs.length = 0
  if (landmarkGroup) {
    root.remove(landmarkGroup)
    disposeObjectTree(landmarkGroup)
    landmarkGroup = null
    landmarkMixer = null
  }
  hideCentralGhost(false)
  legendNote.value = `${props.mock ? 'MOCK 模拟监控' : '监控数据'} · 程序化园区`
  if (!silent) emit('fallback', { model: false, reason: '已切回程序化园区' })
}

function setLandmarkVisible(on) {
  if (!root) return
  if (!on) { removeLandmark(); return }
  if (landmarkGroup) {
    hideCentralGhost(true)
    legendNote.value = '程序化园区 · GLB 真实模型地标已接入'
    return
  }
  if (!props.modelUrl) {
    emit('fallback', { model: false, reason: '未配置 GLB 模型地址，使用程序化三维园区' })
    return
  }
  emit('fallback', { model: false, reason: 'GLB 模型加载中…' })
  if (!dracoLoader) {
    dracoLoader = new DRACOLoader()
    dracoLoader.setDecoderPath('/models/draco/')
  }
  const loader = new GLTFLoader()
  loader.setDRACOLoader(dracoLoader)
  loader.load(props.modelUrl, (gltf) => {
    if (!root) return
    const model = gltf.scene
    // 归一化：按底面足迹缩放到地块尺度（高楼瘦、矮楼宽都适配），底部贴地，中心对齐中央地块
    const box = new THREE.Box3().setFromObject(model)
    const size = box.getSize(new THREE.Vector3())
    model.scale.setScalar(7.8 / Math.max(size.x, size.z))
    const box2 = new THREE.Box3().setFromObject(model)
    const center = box2.getCenter(new THREE.Vector3())
    const { x, z } = slotPos(LANDMARK_SLOT)
    model.position.set(x - center.x, -box2.min.y, z - center.z)
    const topY = box2.max.y - box2.min.y

    landmarkGroup = new THREE.Group()
    landmarkGroup.add(model)
    const halo = new THREE.Mesh(
      track(new THREE.RingGeometry(3.4, 4.3, 48)),
      track(new THREE.MeshBasicMaterial({ color: 0x36d6c8, transparent: true, opacity: 0.3,
        side: THREE.DoubleSide, depthWrite: false, blending: THREE.AdditiveBlending }))
    )
    halo.rotation.x = -Math.PI / 2; halo.position.set(x, 0.1, z)
    landmarkGroup.add(halo)
    const haloAnim = { obj: halo, kind: 'halo' }
    animated.push(haloAnim); landmarkAnimRefs.push(haloAnim)
    const pin = pinSprite('#36d6c8')
    pin.position.set(x, topY + 1.1, z)
    landmarkGroup.add(pin)
    const pinAnim = { obj: pin, kind: 'pin', base: topY + 1.1 }
    animated.push(pinAnim); landmarkAnimRefs.push(pinAnim)
    const label = new THREE.Line(
      track(new THREE.BufferGeometry().setFromPoints([
        new THREE.Vector3(x, 0.2, z), new THREE.Vector3(x, topY + 0.3, z)
      ])),
      track(new THREE.LineBasicMaterial({ color: 0x36d6c8, transparent: true, opacity: 0.7 }))
    )
    landmarkGroup.add(label)
    const lamp = new THREE.PointLight(0x9fc8ff, 16, 16)
    lamp.position.set(x, topY + 1.6, z)
    landmarkGroup.add(lamp)

    root.add(landmarkGroup)
    hideCentralGhost(true)
    if (gltf.animations?.length) {
      landmarkMixer = new THREE.AnimationMixer(model)
      gltf.animations.forEach((clip) => landmarkMixer.clipAction(clip).play())
    }
    legendNote.value = '程序化园区 · GLB 真实模型地标已接入'
    emit('fallback', { model: true, reason: 'GLB 真实模型地标已接入' })
  }, undefined, (err) => {
    console.warn('[ParkScene3D] GLB 加载失败', err)
    emit('fallback', { model: false, reason: 'GLB 模型加载失败，已回退程序化园区' })
  })
}

/* ---------------- 相机 / 视角 / 缩略图 ---------------- */
function setFrustum(f, aspect) {
  if (!camera) return
  camera.left = -f * aspect / 2; camera.right = f * aspect / 2
  camera.top = f / 2; camera.bottom = -f / 2
  camera.updateProjectionMatrix()
}
function applyCamera(aspect) { setFrustum(currentFrustum, aspect) }
function aspectNow() {
  return host.value ? host.value.clientWidth / Math.max(1, host.value.clientHeight) : 1.6
}

function buildViews() {
  const alarm = buildingGroups.find((b) => b.info.alarm)
  const ax = alarm ? alarm.x : 13.5
  const az = alarm ? alarm.z : 0
  views = [
    { key: 'overview', label: '园区全景', pos: [36, 34, 36], target: [0, 1, 0], frustum: 50, alarm: false },
    { key: 'north', label: '北侧俯瞰', pos: [6, 24, 40], target: [-2, 2, -2], frustum: 30, alarm: false },
    { key: 'alarm', label: '告警楼宇', pos: [ax + 17, 15, az + 17], target: [ax, 3.5, az], frustum: 19, alarm: true },
    { key: 'west', label: '西侧视角', pos: [-38, 20, 8], target: [-2, 2, 0], frustum: 31, alarm: false },
    { key: 'river', label: '滨水视角', pos: [34, 17, 26], target: [8, 2, 4], frustum: 30, alarm: false },
    { key: 'top', label: '正上方俯视', pos: [3, 48, 4], target: [0, 0, 0], frustum: 44, alarm: false },
    { key: 'east', label: '东侧视角', pos: [40, 21, -16], target: [2, 2, -2], frustum: 31, alarm: false },
    { key: 'south', label: '南侧视角', pos: [-8, 22, -40], target: [0, 2, 0], frustum: 31, alarm: false }
  ]
}

function tweenCamera(pos, target, frustum) {
  const state = { f: currentFrustum }
  gsap.to(camera.position, { x: pos[0], y: pos[1], z: pos[2], duration: 1.1, ease: 'power3.inOut',
    onUpdate: () => camera.lookAt(cameraTarget) })
  gsap.to(cameraTarget, { x: target[0], y: target[1], z: target[2], duration: 1.1, ease: 'power3.inOut' })
  gsap.to(state, { f: frustum, duration: 1.1, ease: 'power3.inOut',
    onUpdate: () => { currentFrustum = state.f; applyCamera(aspectNow()) } })
}

function setView(index, withAnimation = true) {
  const v = views[index]
  if (!v || !camera) return
  if (!withAnimation) {
    camera.position.set(...v.pos); cameraTarget.set(...v.target)
    currentFrustum = v.frustum; applyCamera(aspectNow()); camera.lookAt(cameraTarget)
    return
  }
  tweenCamera(v.pos, v.target, v.frustum)
}

function focusBuilding(id) {
  const hit = buildingGroups.find((b) => b.info.real && String(b.info.id) === String(id))
  if (!hit) return
  tweenCamera([hit.x + 18, 17, hit.z + 18], [hit.x, 3, hit.z], 22)
}

function resetView() { tweenCamera(BASE_VIEW.pos, BASE_VIEW.target, BASE_VIEW.frustum) }

/** 用真实渲染结果导出 8 张视角缩略图（不是图片素材，也不是假数据） */
function captureSnapshots() {
  if (!renderer || !camera || webglFailed.value || !host.value) return
  const w = host.value.clientWidth, h = host.value.clientHeight
  const savedPos = camera.position.clone()
  const savedTarget = cameraTarget.clone()
  const savedFrustum = currentFrustum
  const list = []
  try {
    renderer.setSize(320, 200, false)
    if (composer) composer.setSize(320, 200)
    updateFxaa(320, 200)
    for (const v of views) {
      camera.position.set(...v.pos)
      cameraTarget.set(...v.target)
      setFrustum(v.frustum, 320 / 200)
      camera.lookAt(cameraTarget)
      composer.render(scene, camera)
      list.push({ key: v.key, label: v.label, alarm: v.alarm, url: renderer.domElement.toDataURL('image/jpeg', 0.78) })
    }
  } catch (e) {
    console.warn('[ParkScene3D] 缩略图渲染失败', e)
  } finally {
    renderer.setSize(w, h, false)
    if (composer) composer.setSize(w, h)
    updateFxaa(w, h)
    camera.position.copy(savedPos)
    cameraTarget.copy(savedTarget)
    currentFrustum = savedFrustum
    applyCamera(w / Math.max(1, h))
    camera.lookAt(cameraTarget)
    renderer.render(scene, camera)
  }
  emit('snapshots', list)
}

/* ---------------- 渲染与交互 ---------------- */
function updateFxaa(w, h) {
  if (fxaaPass && renderer) {
    fxaaPass.material.uniforms['resolution'].value.set(
      1 / Math.max(1, w * renderer.getPixelRatio()),
      1 / Math.max(1, h * renderer.getPixelRatio())
    )
  }
}

function animate() {
  raf = requestAnimationFrame(animate)
  const t = performance.now() * 0.001
  const delta = clock3.getDelta()
  animated.forEach((a, i) => {
    if (a.kind === 'halo') a.obj.material.opacity = 0.18 + Math.abs(Math.sin(t * 2)) * 0.26
    else if (a.kind === 'beacon') a.obj.material.opacity = 0.3 + 0.7 * Math.abs(Math.sin(t * 2.2 + i * 1.3))
    else if (a.kind === 'scan') {
      const k = (t * 0.55 + i * 0.13) % 1
      a.obj.scale.setScalar(1.2 + k * 2.4)
      a.obj.material.opacity = 0.5 * (1 - k)
    }
    else a.obj.position.y = a.base + Math.sin(t * 1.8 + i) * 0.09
  })
  // 环路车流：位置沿方形车道推进，朝向对齐行进方向
  movingCars.forEach((g) => {
    g.userData.s += g.userData.speed * delta * g.userData.dir
    const p = rectPos(g.userData.s, g.userData.ring)
    const n = rectPos(g.userData.s + 0.0015 * g.userData.dir, g.userData.ring)
    g.position.set(p.x, 0.02, p.z)
    g.rotation.y = -Math.atan2(n.z - p.z, n.x - p.x)
  })
  // 水面波光
  if (rippleMatRef) rippleMatRef.opacity = 0.12 + 0.09 * (0.5 + 0.5 * Math.sin(t * 1.6))
  if (riverGroupRef) riverGroupRef.position.x = 17 + Math.sin(t * 0.35) * 0.18
  if (pondEdgeRef) pondEdgeRef.material.opacity = 0.4 + 0.2 * Math.sin(t * 1.1)
  if (landmarkMixer) landmarkMixer.update(delta)
  composer.render(scene, camera)
}

function resize() {
  if (!host.value || !renderer || !camera) return
  const w = host.value.clientWidth, h = host.value.clientHeight
  if (!w || !h) return
  applyCamera(w / h)
  renderer.setSize(w, h, false)
  if (composer) composer.setSize(w, h)
  updateFxaa(w, h)
}

const raycaster = new THREE.Raycaster()
const pointer = new THREE.Vector2()

function pick(e) {
  const rect = host.value.getBoundingClientRect()
  pointer.x = ((e.clientX - rect.left) / rect.width) * 2 - 1
  pointer.y = -((e.clientY - rect.top) / rect.height) * 2 + 1
  raycaster.setFromCamera(pointer, camera)
  const hits = raycaster.intersectObjects(meshes, false)
  return { rect, hit: hits.length ? hits[0].object.userData : null }
}

function onMove(e) {
  if (!renderer || !host.value) return
  const { rect, hit } = pick(e)
  if (!hit) { hover.value = null; host.value.style.cursor = 'default'; return }
  host.value.style.cursor = 'pointer'
  hover.value = { x: e.clientX - rect.left + 14, y: e.clientY - rect.top + 10, ...hit }
}

function onClick(e) {
  if (!hover.value) return
  const h = hover.value
  emit('select', { id: h.id, name: h.name, devices: h.devices, alarms: h.alarms, real: h.real })
  if (h.real) focusBuilding(h.id)
}

function init() {
  // 低帧率环境（远程桌面/虚拟化）下让 gsap 按真实时间追赶进度，
  // 避免入场/视角动画因掉帧被无限拉长；正常帧率下无影响
  gsap.ticker.lagSmoothing(false)
  try {
    renderer = new THREE.WebGLRenderer({ antialias: true, alpha: false,
      preserveDrawingBuffer: true, powerPreference: 'high-performance' })
  } catch (e) {
    webglFailed.value = true
    emit('fallback', { webgl: false, reason: 'WebGL 不可用' })
    emit('snapshots', [])
    return
  }
  renderer.setClearColor(0x0a1c2c, 1)
  renderer.outputColorSpace = THREE.SRGBColorSpace
  renderer.toneMapping = THREE.ACESFilmicToneMapping
  renderer.toneMappingExposure = 1.0
  // 软件渲染（SwiftShader 等，无 GPU 加速）时自动降级：pixelRatio 1 + 关阴影，
  // 保证大屏在远程/虚拟化环境中也能流畅运行；真实 GPU 环境走完整效果
  let softwareGL = false
  try {
    const gl = renderer.getContext()
    const dbg = gl.getExtension('WEBGL_debug_renderer_info')
    const gpu = dbg ? String(gl.getParameter(dbg.UNMASKED_RENDERER_WEBGL)) : ''
    softwareGL = /swiftshader|llvmpipe|basic render|software|canvas/i.test(gpu)
    window.__parkGpuInfo = gpu || 'unknown'
  } catch (e) { /* 忽略 GPU 探测失败 */ }
  renderer.setPixelRatio(softwareGL ? 1 : Math.min(window.devicePixelRatio || 1, 1.25))
  renderer.shadowMap.enabled = !softwareGL
  renderer.shadowMap.type = THREE.PCFShadowMap
  host.value.appendChild(renderer.domElement)

  scene = new THREE.Scene()
  scene.background = new THREE.Color(0x0a1c2c)
  scene.fog = new THREE.Fog(0x0a1c2c, 64, 135)

  // 夜空穹顶 + 星空 + 月亮（穹顶不参与雾，保持星空可见）
  const dome = new THREE.Mesh(
    track(new THREE.SphereGeometry(170, 24, 16)),
    track(new THREE.MeshBasicMaterial({ map: skyTexture(), side: THREE.BackSide, fog: false, depthWrite: false }))
  )
  scene.add(dome)
  const starGeo = track(new THREE.BufferGeometry())
  const starPos = []
  const srnd = seeded(314159)
  for (let i = 0; i < 420; i++) {
    const az = srnd() * Math.PI * 2
    const el = 0.12 + srnd() * 1.35
    starPos.push(Math.cos(az) * Math.cos(el) * 160, Math.sin(el) * 160, Math.sin(az) * Math.cos(el) * 160)
  }
  starGeo.setAttribute('position', new THREE.Float32BufferAttribute(starPos, 3))
  scene.add(new THREE.Points(starGeo, track(new THREE.PointsMaterial({
    color: 0xaac6ff, size: 1.4, sizeAttenuation: false, transparent: true, opacity: 0.75, fog: false
  }))))
  const moonDisc = new THREE.Mesh(
    track(new THREE.CircleGeometry(6, 24)),
    track(new THREE.MeshBasicMaterial({ color: 0xdceaff, transparent: true, opacity: 0.85, fog: false }))
  )
  moonDisc.position.set(-95, 105, -70)
  moonDisc.lookAt(0, 0, 0)
  scene.add(moonDisc)

  const pmrem = new THREE.PMREMGenerator(renderer)
  const envRT = pmrem.fromScene(buildNightEnvironment(), 0.04)
  scene.environment = envRT.texture
  scene.environmentIntensity = 0.5
  pmrem.dispose()
  track(envRT)
  camera = new THREE.OrthographicCamera(-25, 25, 25, -25, 0.1, 300)
  camera.position.set(...BASE_VIEW.pos)
  camera.lookAt(cameraTarget)

  // 辉光后期管线：夜景亮窗 / 路灯 / 告警楼宇的霓虹发光感（对齐参考图）
  // 软件渲染环境跳过 bloom（全屏多 pass 开销过大），仅保留直出画面
  composer = new EffectComposer(renderer)
  composer.addPass(new RenderPass(scene, camera))
  if (!softwareGL) {
    const bloom = track(new UnrealBloomPass(
      new THREE.Vector2(host.value?.clientWidth || 1280, host.value?.clientHeight || 720),
      0.35, 0.45, 0.9
    ))
    composer.addPass(bloom)
  }
  fxaaPass = new ShaderPass(FXAAShader)
  updateFxaa(host.value?.clientWidth || 1280, host.value?.clientHeight || 720)
  composer.addPass(fxaaPass)
  composer.addPass(new OutputPass())

  scene.add(new THREE.AmbientLight(0xcfe0ef, 1.1))
  scene.add(new THREE.HemisphereLight(0xbcd8f0, 0x2e4a38, 0.55))
  const moon = new THREE.DirectionalLight(0xffeed2, 1.5)
  moon.position.set(16, 30, 12)
  moon.castShadow = true
  moon.shadow.mapSize.set(1024, 1024)
  moon.shadow.camera.left = -42; moon.shadow.camera.right = 42
  moon.shadow.camera.top = 42; moon.shadow.camera.bottom = -42
  moon.shadow.camera.near = 1; moon.shadow.camera.far = 120
  moon.shadow.bias = -0.0008
  moon.shadow.normalBias = 0.02
  scene.add(moon)
  const cool = new THREE.PointLight(0x6fb8ee, 38, 95)
  cool.position.set(-12, 16, -12)
  scene.add(cool)
  for (const [x, z] of [[-14, -12], [0, 12], [14, -11], [14, 12]]) {
    const lamp = new THREE.PointLight(0xffd6a0, 26, 26)
    lamp.position.set(x, 5, z)
    scene.add(lamp)
  }

  root = new THREE.Group()
  scene.add(root)
  // 调试句柄：控制台/自动化测试可检查场景内部状态、手动驱动渲染
  window.__parkScene = { scene, root, camera, composer, renderer, get landmark() { return landmarkGroup } }
  buildGround()
  buildBuildings()
  if (props.landmark) setLandmarkVisible(true)
  buildViews()
  resize()
  animate()

  ro = new ResizeObserver(resize)
  ro.observe(host.value)
  host.value.addEventListener('pointermove', onMove)
  host.value.addEventListener('click', onClick)
  // 兜底：即使入场动画异常未触发 onComplete，12s 后也强制导出一次缩略图
  snapshotTimer = setTimeout(captureSnapshots, 12000)
}

onMounted(() => nextTick(init))
watch(() => props.activeId, (id) => { if (id != null) focusBuilding(id) })
watch(() => props.landmark, (on) => setLandmarkVisible(on))

onBeforeUnmount(() => {
  cancelAnimationFrame(raf)
  if (snapshotTimer) clearTimeout(snapshotTimer)
  if (ro) ro.disconnect()
  if (host.value) {
    host.value.removeEventListener('pointermove', onMove)
    host.value.removeEventListener('click', onClick)
  }
  gsap.killTweensOf(camera ? camera.position : {})
  gsap.killTweensOf(cameraTarget)
  buildingGroups.forEach((b) => { gsap.killTweensOf(b.group.scale); gsap.killTweensOf(b.group.position) })
  disposables.forEach((d) => { try { d.dispose() } catch (e) { /* ignore */ } })
  if (landmarkGroup) { disposeObjectTree(landmarkGroup) }
  if (dracoLoader) { dracoLoader.dispose(); dracoLoader = null }
  if (composer) { composer.dispose(); composer = null }
  if (renderer) {
    renderer.dispose()
    if (renderer.domElement?.parentNode) renderer.domElement.parentNode.removeChild(renderer.domElement)
  }
  buildingGroups.length = 0; meshes.length = 0; animated.length = 0
})

defineExpose({ focusBuilding, resetView, setView, captureSnapshots })
</script>

<style scoped>
.scene-host { position: relative; width: 100%; height: 100%; overflow: hidden; }
.scene-host :deep(canvas) { display: block; width: 100%; height: 100%; }
.scene-tooltip {
  position: absolute; z-index: 6; min-width: 148px; padding: 9px 11px;
  background: rgba(6, 22, 40, 0.94); border: 1px solid rgba(79, 162, 240, 0.55);
  border-radius: 5px; pointer-events: none; box-shadow: 0 8px 24px rgba(0, 0, 0, 0.45);
}
.tt-title { font-size: 12px; font-weight: 600; color: #e6f4ff; margin-bottom: 6px; }
.tt-row { font-size: 11px; color: #92b6d9; line-height: 1.7; }
.tt-row b { color: #5fe0d0; font-weight: 600; }
.tt-row b.hot { color: #ff9a4d; }
.tt-hint { font-size: 10px; color: #5b82ab; margin-top: 5px; border-top: 1px solid rgba(79, 162, 240, 0.18); padding-top: 4px; }
.scene-legend {
  position: absolute; left: 14px; bottom: 12px; z-index: 5; display: flex; gap: 12px; align-items: center;
  flex-wrap: wrap; font-size: 10px; color: #8fb1d3; background: rgba(6, 20, 38, 0.72);
  border: 1px solid rgba(66, 139, 224, 0.22); border-radius: 4px; padding: 5px 9px;
}
.scene-legend span { display: inline-flex; align-items: center; gap: 5px; }
.dot { width: 7px; height: 7px; border-radius: 50%; display: inline-block; }
.dot.ok { background: #4fd0ff; }
.dot.ghost { background: #3a6f9c; }
.dot.warn { background: #ff8a3d; }
.dot.dev { background: #36d6c8; }
.mock-note { color: #e0b273; border-left: 1px solid rgba(224, 178, 115, 0.35); padding-left: 9px; }
.scene-fallback { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; }
.fb-grid { display: grid; grid-template-columns: repeat(3, 92px); gap: 20px; transform: rotateX(52deg) rotateZ(-42deg); }
.fb-building { background: linear-gradient(180deg, #214a75, #0d2540); border: 1px solid #3aa6e8; display: flex; align-items: flex-end; justify-content: center; font-size: 9px; color: #b9d9f5; padding-bottom: 4px; }
.fb-building.alarm { background: linear-gradient(180deg, #b65b28, #4a2110); border-color: #ff8a3d; }
.fb-building.ghost { opacity: 0.45; border-style: dashed; }
.fb-note { margin-top: 28px; font-size: 11px; color: #7fa3cc; }
</style>
