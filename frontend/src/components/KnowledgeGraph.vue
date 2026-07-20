<template>
  <section class="graph-workspace graph-workspace-3d">
    <header class="graph-header">
      <div>
        <span class="eyebrow">3D KNOWLEDGE SPACE</span>
        <h1>三维知识图谱</h1>
        <p>{{ graph.nodes.length }} 个节点 · {{ graph.edges.length }} 条连接 · {{ graph.unresolved.length }} 个待创建链接</p>
      </div>
      <div class="graph-controls">
        <div class="mode-switch">
          <button :class="{ active: scope === 'all' }" @click="scope = 'all'">全部</button>
          <button :class="{ active: scope === 'focus' }" :disabled="!activeNoteId" @click="scope = 'focus'">当前邻域</button>
        </div>
        <span class="graph-control-divider" aria-hidden="true"></span>
        <button
          class="icon-button"
          :class="{ active: autoRotate }"
          type="button"
          :title="autoRotate ? '暂停自动旋转' : '开启自动旋转'"
          @click="toggleAutoRotate"
        >
          <Pause v-if="autoRotate" :size="17" />
          <Orbit v-else :size="18" />
        </button>
        <button class="icon-button" type="button" title="适应全部节点" @click="fitGraph"><Scan :size="18" /></button>
        <button class="icon-button" type="button" title="放大" @click="zoom(-1)"><ZoomIn :size="18" /></button>
        <button class="icon-button" type="button" title="缩小" @click="zoom(1)"><ZoomOut :size="18" /></button>
      </div>
    </header>

    <div class="graph-stage graph-stage-3d">
      <div ref="container" class="graph-canvas graph-canvas-3d" @pointerdown="pauseRotationForInteraction"></div>

      <div class="graph-space-status" :class="{ settled: isSettled }">
        <Box :size="14" />
        <span>3D SPACE</span>
        <i></i>
        <small>{{ isSettled ? '稳定' : '布局中' }}</small>
      </div>

      <Transition name="graph-inspector">
        <div v-if="selectedNode" class="graph-node-inspector">
          <span class="inspector-node" :style="{ '--node-color': selectedNode.color }"><FileText :size="17" /></span>
          <span class="inspector-copy">
            <small>{{ selectedNode.folder || '未分类' }}</small>
            <strong>{{ selectedNode.label }}</strong>
            <em>{{ selectedNode.degree }} 条连接</em>
          </span>
          <button class="icon-button" type="button" title="打开笔记" @click="openSelectedNode">
            <ArrowUpRight :size="18" />
          </button>
        </div>
      </Transition>

      <div v-if="folderLegend.length" class="graph-folder-legend">
        <span v-for="item in folderLegend" :key="item.name"><i :style="{ background: item.color }"></i>{{ item.name }}</span>
      </div>

      <div class="graph-legend graph-legend-3d">
        <span><i class="legend-node active"></i> 当前笔记</span>
        <span><i class="legend-node pinned"></i> 收藏笔记</span>
        <span><i class="legend-node orphan"></i> 孤立笔记</span>
      </div>

      <div v-if="!visibleElements.nodes.length" class="graph-empty graph-empty-3d">
        <Network :size="40" />
        <h2>还没有可显示的关系</h2>
        <p>在笔记中输入 [[另一篇笔记]]，图谱就会建立连接。</p>
      </div>
    </div>
  </section>
</template>

<script setup>
import ForceGraph3D from '3d-force-graph'
import * as THREE from 'three'
import { UnrealBloomPass } from 'three/examples/jsm/postprocessing/UnrealBloomPass.js'
import SpriteText from 'three-spritetext'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ArrowUpRight, Box, FileText, Network, Orbit, Pause, Scan, ZoomIn, ZoomOut } from '@lucide/vue'
import { buildKnowledgeGraph } from '../utils/knowledge'

const props = defineProps({
  notes: { type: Array, required: true },
  activeNoteId: { type: String, default: null },
})

const emit = defineEmits(['open-note'])
const container = ref(null)
const scope = ref('all')
const selectedNodeId = ref(null)
const hoveredNodeId = ref(null)
const isSettled = ref(false)
const prefersReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
const autoRotate = ref(!prefersReducedMotion)
const graph = computed(() => buildKnowledgeGraph(props.notes))
const folderPalette = ['#65d6a4', '#f0b866', '#df7865', '#85b8d8', '#bd91d5', '#75c8be', '#d99057', '#a7ca70']
let forceGraph = null
let resizeObserver = null
let floorGrid = null
let bloomPass = null
let fitOnSettle = false

const visibleElements = computed(() => {
  if (scope.value === 'all' || !props.activeNoteId) return graph.value
  const connectedIds = new Set([props.activeNoteId])
  graph.value.edges.forEach((edge) => {
    if (edge.source === props.activeNoteId) connectedIds.add(edge.target)
    if (edge.target === props.activeNoteId) connectedIds.add(edge.source)
  })
  return {
    ...graph.value,
    nodes: graph.value.nodes.filter((node) => connectedIds.has(node.id)),
    edges: graph.value.edges.filter((edge) => connectedIds.has(edge.source) && connectedIds.has(edge.target)),
  }
})

const sceneData = computed(() => {
  const noteMap = new Map(props.notes.map((note) => [note.id, note]))
  const edges = visibleElements.value.edges
  const edgePairs = new Set(edges.map((edge) => `${edge.source}:${edge.target}`))
  return {
    nodes: visibleElements.value.nodes.map((node) => {
      const note = noteMap.get(node.id)
      return {
        ...node,
        tags: note?.tags || [],
        active: node.id === props.activeNoteId,
        color: folderColor(node.folder),
      }
    }),
    links: edges.map((edge) => ({
      ...edge,
      curvature: edgePairs.has(`${edge.target}:${edge.source}`) ? (edge.source < edge.target ? 0.12 : -0.12) : 0,
    })),
  }
})

const selectedNode = computed(() => sceneData.value.nodes.find((node) => node.id === selectedNodeId.value) || null)

const folderLegend = computed(() => {
  const folders = [...new Set(sceneData.value.nodes.map((node) => node.folder || '未分类'))]
  return folders.slice(0, 5).map((name) => ({ name, color: folderColor(name) }))
})

function folderColor(folder = '未分类') {
  let hash = 0
  for (const character of folder) hash = (hash * 31 + character.codePointAt(0)) | 0
  return folderPalette[Math.abs(hash) % folderPalette.length]
}

function endpointId(endpoint) {
  return typeof endpoint === 'object' ? endpoint.id : endpoint
}

function highlightedLink(link) {
  const highlightedId = hoveredNodeId.value || selectedNodeId.value
  if (!highlightedId) return false
  return endpointId(link.source) === highlightedId || endpointId(link.target) === highlightedId
}

function nodeRadius(node) {
  return 4.2 + Math.min(4.8, Math.sqrt(node.degree || 0) * 1.5)
}

function shortLabel(label) {
  if (label.length <= 12) return label
  return `${label.slice(0, 11)}…`
}

function createNodeObject(node) {
  const group = new THREE.Group()
  const radius = nodeRadius(node)
  const baseColor = new THREE.Color(node.active ? '#58e0aa' : node.color)
  const geometry = node.orphan
    ? new THREE.OctahedronGeometry(radius, 1)
    : new THREE.IcosahedronGeometry(radius, 2)
  const material = new THREE.MeshStandardMaterial({
    color: baseColor,
    emissive: baseColor,
    emissiveIntensity: node.active ? 1.05 : 0.32,
    metalness: 0.22,
    roughness: 0.3,
    transparent: true,
    opacity: node.orphan ? 0.68 : 0.96,
  })
  const sphere = new THREE.Mesh(geometry, material)
  sphere.castShadow = false
  group.add(sphere)

  const haloColor = selectedNodeId.value === node.id
    ? '#f4fff9'
    : node.active
      ? '#6ff0b8'
      : node.pinned
        ? '#f1a45d'
        : null
  if (haloColor) {
    const halo = new THREE.Mesh(
      new THREE.SphereGeometry(radius * 1.42, 18, 14),
      new THREE.MeshBasicMaterial({ color: haloColor, transparent: true, opacity: 0.34, wireframe: true }),
    )
    group.add(halo)
  }

  const showLabel = sceneData.value.nodes.length <= 40 || node.active || node.pinned || node.degree >= 3
  if (showLabel) {
    const label = new SpriteText(shortLabel(node.label), node.active ? 4.4 : 3.65, node.active ? '#78f7bf' : '#edf4ef')
    label.fontFace = 'Segoe UI, Microsoft YaHei, sans-serif'
    label.fontWeight = node.active ? 700 : 600
    label.backgroundColor = 'rgba(8, 13, 11, 0.78)'
    label.padding = [2.4, 1.2]
    label.borderRadius = 3
    label.borderWidth = 0.35
    label.borderColor = node.active ? 'rgba(111, 240, 184, 0.72)' : 'rgba(134, 158, 146, 0.35)'
    label.position.y = radius + 5.8
    label.material.depthTest = false
    label.renderOrder = 10
    group.add(label)
  }

  return group
}

function escapeHtml(value = '') {
  return String(value)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#039;')
}

function nodeTooltip(node) {
  return `<div class="graph-tooltip-card"><strong>${escapeHtml(node.label)}</strong><span>${escapeHtml(node.folder || '未分类')} · ${node.degree} 条连接</span></div>`
}

function initializeGraph() {
  if (!container.value) return
  const width = Math.max(320, container.value.clientWidth)
  const height = Math.max(360, container.value.clientHeight)

  forceGraph = new ForceGraph3D(container.value, {
    controlType: 'orbit',
    rendererConfig: {
      antialias: true,
      alpha: false,
      preserveDrawingBuffer: true,
      powerPreference: 'high-performance',
    },
  })
    .width(width)
    .height(height)
    .backgroundColor('#0b100d')
    .showNavInfo(false)
    .nodeId('id')
    .nodeLabel(nodeTooltip)
    .nodeThreeObject(createNodeObject)
    .nodeThreeObjectExtend(false)
    .linkColor((link) => highlightedLink(link) ? '#83e9bc' : '#476257')
    .linkOpacity(0.64)
    .linkWidth((link) => highlightedLink(link) ? 1.5 : 0.42)
    .linkCurvature('curvature')
    .linkDirectionalParticles(prefersReducedMotion ? 0 : 1)
    .linkDirectionalParticleWidth((link) => highlightedLink(link) ? 1.8 : 1.05)
    .linkDirectionalParticleSpeed(0.0045)
    .linkDirectionalParticleColor((link) => highlightedLink(link) ? '#e8fff5' : '#70d9ac')
    .linkDirectionalParticleResolution(6)
    .warmupTicks(70)
    .cooldownTicks(170)
    .onNodeHover((node) => {
      hoveredNodeId.value = node?.id || null
      container.value.style.cursor = node ? 'pointer' : 'grab'
      forceGraph?.refresh()
    })
    .onNodeClick((node) => {
      selectedNodeId.value = node.id
      autoRotate.value = false
      applyControls()
      focusNode(node)
      forceGraph?.refresh()
    })
    .onBackgroundClick(() => {
      selectedNodeId.value = null
      forceGraph?.refresh()
    })
    .onNodeDragEnd((node) => {
      node.fx = node.x
      node.fy = node.y
      node.fz = node.z
    })
    .onEngineStop(() => {
      isSettled.value = true
      if (fitOnSettle) {
        fitOnSettle = false
        fitGraph()
      }
    })

  forceGraph.d3Force('charge')?.strength(-180)
  forceGraph.d3Force('link')?.distance(78).strength(0.72)
  forceGraph.cameraPosition({ x: 0, y: 105, z: 300 }, { x: 0, y: 0, z: 0 }, 0)

  const controls = forceGraph.controls()
  controls.enableDamping = true
  controls.dampingFactor = 0.075
  controls.minDistance = 44
  controls.maxDistance = 820
  controls.rotateSpeed = 0.58
  controls.zoomSpeed = 0.78
  applyControls()

  const renderer = forceGraph.renderer()
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.6))
  renderer.domElement.dataset.graphRenderer = 'three'
  renderer.domElement.setAttribute('aria-label', '三维知识图谱')
  renderer.domElement.setAttribute('role', 'application')
  renderer.domElement.tabIndex = 0

  const scene = forceGraph.scene()
  scene.fog = new THREE.FogExp2('#0b100d', 0.0016)
  floorGrid = new THREE.GridHelper(900, 54, '#315044', '#17231e')
  floorGrid.position.y = -126
  floorGrid.material.transparent = true
  floorGrid.material.opacity = 0.33
  scene.add(floorGrid)

  const ambient = new THREE.AmbientLight('#dff8ed', 1.2)
  const keyLight = new THREE.DirectionalLight('#9dffd4', 2.1)
  keyLight.position.set(140, 190, 160)
  const warmLight = new THREE.PointLight('#f1a46a', 70, 520)
  warmLight.position.set(-150, -40, 170)
  forceGraph.lights([ambient, keyLight, warmLight])

  if (!prefersReducedMotion && width >= 760) {
    bloomPass = new UnrealBloomPass(new THREE.Vector2(width, height), 0.72, 0.28, 0.68)
    forceGraph.postProcessingComposer().addPass(bloomPass)
  }

  container.value.__noteGraph3d = {
    camera: () => ({ ...forceGraph.cameraPosition() }),
    nodeCount: () => forceGraph.graphData().nodes.length,
  }
  updateGraphData()
}

function updateGraphData() {
  if (!forceGraph) return
  isSettled.value = false
  if (selectedNodeId.value && !sceneData.value.nodes.some((node) => node.id === selectedNodeId.value)) {
    selectedNodeId.value = null
  }
  fitOnSettle = true
  forceGraph.graphData({
    nodes: sceneData.value.nodes.map((node) => ({ ...node })),
    links: sceneData.value.links.map((link) => ({ ...link })),
  })
}

function applyControls() {
  if (!forceGraph) return
  const controls = forceGraph.controls()
  controls.autoRotate = autoRotate.value
  controls.autoRotateSpeed = 0.38
  controls.update()
}

function toggleAutoRotate() {
  autoRotate.value = !autoRotate.value
  applyControls()
}

function pauseRotationForInteraction() {
  if (!autoRotate.value) return
  autoRotate.value = false
  applyControls()
}

function fitGraph() {
  if (!forceGraph || !sceneData.value.nodes.length) return
  const padding = container.value?.clientWidth < 600 ? 34 : 82
  forceGraph.zoomToFit(750, padding)
}

function zoom(direction) {
  if (!forceGraph) return
  const camera = forceGraph.camera()
  const controls = forceGraph.controls()
  const target = controls.target?.clone?.() || new THREE.Vector3(0, 0, 0)
  const offset = camera.position.clone().sub(target)
  const multiplier = direction < 0 ? 0.8 : 1.24
  camera.position.copy(target.clone().add(offset.multiplyScalar(multiplier)))
  controls.update()
}

function focusNode(node) {
  if (!forceGraph) return
  const { x = 0, y = 0, z = 0 } = node
  const distance = 78 + nodeRadius(node) * 3
  const magnitude = Math.hypot(x, y, z)
  const position = magnitude < 1
    ? { x: 0, y: 28, z: distance }
    : {
        x: x * (1 + distance / magnitude),
        y: y * (1 + distance / magnitude),
        z: z * (1 + distance / magnitude),
      }
  forceGraph.cameraPosition(position, { x, y, z }, 900)
}

function openSelectedNode() {
  if (selectedNode.value) emit('open-note', selectedNode.value.id)
}

onMounted(() => {
  nextTick(initializeGraph)
  resizeObserver = new ResizeObserver((entries) => {
    const entry = entries[0]
    if (!forceGraph || !entry) return
    const width = Math.max(320, Math.floor(entry.contentRect.width))
    const height = Math.max(360, Math.floor(entry.contentRect.height))
    forceGraph.width(width).height(height)
    rendererResize(width, height)
  })
  if (container.value) resizeObserver.observe(container.value)
})

function rendererResize(width, height) {
  if (bloomPass?.resolution?.set) bloomPass.resolution.set(width, height)
}

watch(sceneData, () => nextTick(updateGraphData), { deep: true })

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  if (container.value) delete container.value.__noteGraph3d
  if (forceGraph && floorGrid) forceGraph.scene().remove(floorGrid)
  floorGrid?.geometry?.dispose()
  floorGrid?.material?.dispose()
  forceGraph?._destructor()
  forceGraph = null
  floorGrid = null
  bloomPass = null
})
</script>
