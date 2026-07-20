<template>
  <section class="graph-workspace">
    <header class="graph-header">
      <div>
        <span class="eyebrow">KNOWLEDGE MAP</span>
        <h1>知识图谱</h1>
        <p>{{ graph.nodes.length }} 个节点 · {{ graph.edges.length }} 条连接 · {{ graph.unresolved.length }} 个待创建链接</p>
      </div>
      <div class="graph-controls">
        <div class="mode-switch">
          <button :class="{ active: scope === 'all' }" @click="scope = 'all'">全部</button>
          <button :class="{ active: scope === 'focus' }" :disabled="!activeNoteId" @click="scope = 'focus'">当前邻域</button>
        </div>
        <select v-model="layoutName" aria-label="图谱布局">
          <option value="cose">自由布局</option>
          <option value="circle">环形布局</option>
          <option value="concentric">层级布局</option>
        </select>
        <button class="icon-button" type="button" title="适应画布" @click="fitGraph"><Scan :size="18" /></button>
        <button class="icon-button" type="button" title="放大" @click="zoom(0.18)"><ZoomIn :size="18" /></button>
        <button class="icon-button" type="button" title="缩小" @click="zoom(-0.18)"><ZoomOut :size="18" /></button>
      </div>
    </header>

    <div class="graph-stage">
      <div ref="container" class="graph-canvas"></div>
      <div class="graph-legend">
        <span><i class="legend-node active"></i> 当前笔记</span>
        <span><i class="legend-node pinned"></i> 收藏笔记</span>
        <span><i class="legend-node orphan"></i> 孤立笔记</span>
      </div>
      <div v-if="!visibleElements.nodes.length" class="graph-empty">
        <Network :size="40" />
        <h2>还没有可显示的关系</h2>
        <p>在笔记中输入 [[另一篇笔记]]，图谱就会建立连接。</p>
      </div>
    </div>
  </section>
</template>

<script setup>
import cytoscape from 'cytoscape'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Network, Scan, ZoomIn, ZoomOut } from '@lucide/vue'
import { buildKnowledgeGraph } from '../utils/knowledge'

const props = defineProps({
  notes: { type: Array, required: true },
  activeNoteId: { type: String, default: null },
})

const emit = defineEmits(['open-note'])
const container = ref(null)
const scope = ref('all')
const layoutName = ref('cose')
const graph = computed(() => buildKnowledgeGraph(props.notes))
let cy = null
let resizeObserver = null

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

function graphColors() {
  const styles = getComputedStyle(document.documentElement)
  return {
    text: styles.getPropertyValue('--text-primary').trim() || '#252724',
    muted: styles.getPropertyValue('--text-muted').trim() || '#73766f',
    surface: styles.getPropertyValue('--surface-elevated').trim() || '#ffffff',
    border: styles.getPropertyValue('--border-strong').trim() || '#cfd2cc',
    accent: styles.getPropertyValue('--accent').trim() || '#177255',
    warm: styles.getPropertyValue('--warm').trim() || '#c66a3d',
  }
}

function renderGraph() {
  if (!container.value) return
  cy?.destroy()
  const colors = graphColors()
  const nodes = visibleElements.value.nodes.map((node) => ({
    data: node,
    classes: [
      node.id === props.activeNoteId ? 'active' : '',
      node.pinned ? 'pinned' : '',
      node.orphan ? 'orphan' : '',
    ].filter(Boolean).join(' '),
  }))
  const edges = visibleElements.value.edges.map((edge) => ({ data: edge }))

  cy = cytoscape({
    container: container.value,
    elements: [...nodes, ...edges],
    wheelSensitivity: 0.22,
    minZoom: 0.35,
    maxZoom: 2.4,
    style: [
      {
        selector: 'node',
        style: {
          width: 'mapData(degree, 0, 8, 30, 52)',
          height: 'mapData(degree, 0, 8, 30, 52)',
          'background-color': colors.surface,
          'border-width': 2,
          'border-color': colors.border,
          label: 'data(label)',
          color: colors.text,
          'font-size': 9,
          'font-weight': 600,
          'text-wrap': 'wrap',
          'text-max-width': 94,
          'text-valign': 'bottom',
          'text-margin-y': 7,
          'text-background-color': colors.surface,
          'text-background-opacity': 0.92,
          'text-background-padding': 2,
          'overlay-opacity': 0,
        },
      },
      { selector: 'node.pinned', style: { 'border-color': colors.warm, 'border-width': 3 } },
      { selector: 'node.orphan', style: { 'border-style': 'dashed', opacity: 0.72 } },
      {
        selector: 'node.active',
        style: {
          'background-color': colors.accent,
          'border-color': colors.accent,
          color: colors.accent,
          'font-size': 10,
        },
      },
      {
        selector: 'node:active',
        style: { 'overlay-color': colors.accent, 'overlay-opacity': 0.12, 'overlay-padding': 8 },
      },
      {
        selector: 'edge',
        style: {
          width: 1.5,
          'line-color': colors.border,
          'target-arrow-color': colors.border,
          'target-arrow-shape': 'triangle',
          'curve-style': 'bezier',
          opacity: 0.72,
        },
      },
    ],
    layout: layoutOptions(),
  })

  cy.on('tap', 'node', (event) => emit('open-note', event.target.id()))
  cy.on('mouseover', 'node', () => { container.value.style.cursor = 'pointer' })
  cy.on('mouseout', 'node', () => { container.value.style.cursor = 'default' })
}

function layoutOptions() {
  if (layoutName.value === 'circle') return { name: 'circle', padding: 70, animate: true, animationDuration: 350 }
  if (layoutName.value === 'concentric') {
    return {
      name: 'concentric',
      padding: 70,
      animate: true,
      animationDuration: 350,
      concentric: (node) => node.data('degree'),
      levelWidth: () => 2,
    }
  }
  return {
    name: 'cose',
    padding: 84,
    animate: true,
    animationDuration: 450,
    nodeRepulsion: 22000,
    idealEdgeLength: 190,
    edgeElasticity: 90,
    nodeOverlap: 24,
    componentSpacing: 120,
    gravity: 0.12,
    numIter: 1400,
  }
}

function fitGraph() {
  cy?.fit(undefined, 64)
}

function zoom(delta) {
  if (!cy) return
  const nextZoom = Math.max(cy.minZoom(), Math.min(cy.maxZoom(), cy.zoom() + delta))
  cy.zoom({ level: nextZoom, renderedPosition: { x: cy.width() / 2, y: cy.height() / 2 } })
}

onMounted(() => {
  nextTick(renderGraph)
  resizeObserver = new ResizeObserver(() => {
    cy?.resize()
    cy?.fit(undefined, 64)
  })
  if (container.value) resizeObserver.observe(container.value)
})

watch([visibleElements, layoutName], () => nextTick(renderGraph), { deep: true })

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  cy?.destroy()
})
</script>
