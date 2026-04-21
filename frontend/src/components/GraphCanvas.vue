<template>
  <div ref="containerRef" class="graph-host"></div>
</template>

<script setup lang="ts">
import G6 from '@antv/g6'
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { GraphNode, GraphResponse } from '../services/api'

const props = defineProps<{
  data: GraphResponse
}>()

const emit = defineEmits<{
  (e: 'node-click', id: string): void
}>()

const containerRef = ref<HTMLDivElement | null>(null)
let graph: any
let registered = false

const severityColorMap: Record<string, string> = {
  P1: '#dc2626',
  P2: '#f97316',
  P3: '#f59e0b',
  NORMAL: '#22c55e'
}

const statusColorMap: Record<string, string> = {
  FAILED: '#dc2626',
  SUCCESS: '#16a34a',
  RUNNING: '#2563eb',
  ACTIVE: '#16a34a',
  CHANGED: '#f97316'
}

function registerLineageCardNode() {
  if (registered) return

  G6.registerNode(
    'lineage-card',
    {
      draw(cfg: any, group: any) {
        const width = 248
        const headerHeight = 34
        const showDetails = cfg.kind === 'COLUMN'
        const detailLines = showDetails ? ((cfg.details || []) as string[]).slice(0, 4) : []
        const bodyHeight = showDetails ? 68 + detailLines.length * 16 : 86
        const height = headerHeight + bodyHeight
        const accent = severityColorMap[cfg.severity] || '#64748b'
        const cardFill = cfg.selected ? '#f8fbff' : '#ffffff'

        const keyShape = group.addShape('rect', {
          attrs: {
            x: -width / 2,
            y: -height / 2,
            width,
            height,
            radius: 10,
            fill: cardFill,
            stroke: cfg.changed ? accent : '#d8dee8',
            lineWidth: cfg.changed ? 2.2 : 1,
            shadowColor: 'rgba(15, 23, 42, 0.08)',
            shadowBlur: 18,
            shadowOffsetY: 8
          },
          name: 'card-box'
        })

        group.addShape('rect', {
          attrs: {
            x: -width / 2,
            y: -height / 2,
            width,
            height: headerHeight,
            radius: [10, 10, 0, 0],
            fill: '#fafbfc',
            stroke: '#eef2f7',
            lineWidth: 1
          },
          name: 'card-header'
        })

        group.addShape('rect', {
          attrs: {
            x: -width / 2,
            y: -height / 2,
            width: 4,
            height,
            radius: [10, 0, 0, 10],
            fill: accent,
            stroke: accent
          },
          name: 'card-accent'
        })

        group.addShape('text', {
          attrs: {
            x: -width / 2 + 16,
            y: -height / 2 + 22,
            text: cfg.kind === 'COLUMN' ? '字段关系' : cfg.kind === 'VIEW' ? '视图' : '表 / 作业',
            fontSize: 11,
            fill: '#7c3aed',
            fontWeight: 600,
            textBaseline: 'middle'
          },
          name: 'kind-label'
        })

        group.addShape('text', {
          attrs: {
            x: -width / 2 + 16,
            y: -height / 2 + 52,
            text: cfg.label,
            fontSize: 14,
            fill: '#0f172a',
            fontWeight: 700,
            textBaseline: 'top'
          },
          name: 'title'
        })

        group.addShape('circle', {
          attrs: {
            x: -width / 2 + 16,
            y: -height / 2 + 84,
            r: 4,
            fill: statusColorMap[cfg.status] || '#94a3b8'
          },
          name: 'status-dot'
        })

        group.addShape('text', {
          attrs: {
            x: -width / 2 + 28,
            y: -height / 2 + 84,
            text: `状态：${cfg.status || cfg.subtitle || 'UNKNOWN'}`,
            fontSize: 11,
            fill: '#475569',
            textBaseline: 'middle'
          },
          name: 'status-text'
        })

        if (cfg.timestamp) {
          group.addShape('text', {
            attrs: {
              x: -width / 2 + 16,
              y: -height / 2 + 104,
              text: `时间：${formatStamp(cfg.timestamp)}`,
              fontSize: 10,
              fill: '#94a3b8',
              textBaseline: 'middle'
            },
            name: 'timestamp'
          })
        }

        if (showDetails) {
          group.addShape('line', {
            attrs: {
              x1: -width / 2,
              y1: -height / 2 + 118,
              x2: width / 2,
              y2: -height / 2 + 118,
              stroke: '#eef2f7'
            },
            name: 'divider'
          })

          detailLines.forEach((line, index) => {
            group.addShape('text', {
              attrs: {
                x: -width / 2 + 16,
                y: -height / 2 + 136 + index * 16,
                text: line,
                fontSize: 11,
                fill: index === 0 ? '#2563eb' : '#334155',
                fontWeight: index === 0 ? 600 : 400,
                textBaseline: 'middle'
              },
              name: `detail-${index}`
            })
          })
        }

        if (cfg.selected) {
          group.addShape('rect', {
            attrs: {
              x: width / 2 - 72,
              y: -height / 2 + 10,
              width: 58,
              height: 18,
              radius: 9,
              fill: '#e0f2fe',
              stroke: '#bae6fd'
            },
            name: 'selected-pill'
          })
          group.addShape('text', {
            attrs: {
              x: width / 2 - 43,
              y: -height / 2 + 19,
              text: '目标表',
              fontSize: 10,
              fill: '#0369a1',
              textAlign: 'center',
              textBaseline: 'middle'
            },
            name: 'selected-pill-text'
          })
        }

        return keyShape
      }
    },
    'single-node'
  )

  registered = true
}

function formatStamp(value: string) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString('zh-CN')
}

function normalizeNode(node: GraphNode) {
  const hasDetails = node.kind === 'COLUMN' && (node.details?.length || 0) > 0
  return {
    ...node,
    type: 'lineage-card',
    size: [248, hasDetails ? 190 : 120]
  }
}

function getGraphCenter() {
  const width = containerRef.value?.clientWidth || 900
  const height = containerRef.value?.clientHeight || 680
  return { x: width / 2, y: height / 2 }
}

function ensureGraph() {
  return graph
}

function renderGraph() {
  if (!containerRef.value) return
  registerLineageCardNode()

  const width = containerRef.value.clientWidth || 900
  const height = containerRef.value.clientHeight || 680
  const data = {
    nodes: props.data.nodes.map(normalizeNode),
    edges: props.data.edges.map((edge) => ({
      id: edge.id,
      source: edge.source,
      target: edge.target,
      label: edge.label,
      type: 'cubic-horizontal',
      style: {
        stroke: edge.status === 'FAILED' ? '#f87171' : '#cbd5e1',
        lineWidth: edge.status === 'FAILED' ? 1.6 : 1.2,
        endArrow: {
          path: G6.Arrow.triangle(8, 10, 2),
          d: 2,
          fill: edge.status === 'FAILED' ? '#f87171' : '#cbd5e1'
        }
      },
      labelCfg: {
        autoRotate: false,
        style: {
          fontSize: 10,
          fill: '#64748b',
          background: {
            fill: 'rgba(255,255,255,0.92)',
            padding: [4, 6, 4, 6],
            radius: 8,
            stroke: '#e2e8f0'
          }
        }
      }
    }))
  }

  if (!graph) {
    graph = new G6.Graph({
      container: containerRef.value,
      width,
      height,
      fitCenter: true,
      fitViewPadding: [40, 40, 40, 40],
      modes: {
        default: ['drag-canvas', 'zoom-canvas', 'drag-node']
      },
      layout: {
        type: 'dagre',
        rankdir: 'LR',
        align: 'UL',
        nodesep: 48,
        ranksep: 110
      },
      defaultNode: {
        type: 'lineage-card'
      },
      defaultEdge: {
        type: 'cubic-horizontal'
      }
    })

    graph.on('node:click', (evt: any) => {
      emit('node-click', evt.item.getID())
    })
  } else {
    graph.changeSize(width, height)
  }

  graph.data(data)
  graph.render()
  graph.fitView(20)
}

function zoomIn() {
  const instance = ensureGraph()
  if (!instance) return
  const nextZoom = Math.min((instance.getZoom?.() || 1) * 1.2, 3)
  instance.zoomTo?.(nextZoom, getGraphCenter())
}

function zoomOut() {
  const instance = ensureGraph()
  if (!instance) return
  const nextZoom = Math.max((instance.getZoom?.() || 1) / 1.2, 0.25)
  instance.zoomTo?.(nextZoom, getGraphCenter())
}

function fitView() {
  const instance = ensureGraph()
  instance?.fitView?.(20)
}

function resetZoom() {
  const instance = ensureGraph()
  if (!instance) return
  instance.zoomTo?.(1, getGraphCenter())
  instance.fitCenter?.()
}

function exportPng(fileName = 'lineage-graph') {
  const instance = ensureGraph()
  instance?.downloadFullImage?.(fileName, 'image/png', {
    backgroundColor: '#ffffff',
    padding: 40
  })
}

async function exportPdf(fileName = 'lineage-graph') {
  const instance = ensureGraph()
  if (!instance) return
  const { jsPDF } = await import('jspdf')
  const dataUrl = await instance.toFullDataURL?.(() => {}, 'image/png', '#ffffff')
  if (!dataUrl) return

  const pdf = new jsPDF({
    orientation: 'landscape',
    unit: 'px',
    format: 'a4'
  })

  const image = new Image()
  image.src = dataUrl
  await new Promise((resolve) => {
    image.onload = resolve
  })

  const pageWidth = pdf.internal.pageSize.getWidth()
  const pageHeight = pdf.internal.pageSize.getHeight()
  const scale = Math.min(pageWidth / image.width, pageHeight / image.height)
  const width = image.width * scale
  const height = image.height * scale
  const x = (pageWidth - width) / 2
  const y = (pageHeight - height) / 2

  pdf.addImage(dataUrl, 'PNG', x, y, width, height)
  pdf.save(`${fileName}.pdf`)
}

defineExpose({
  zoomIn,
  zoomOut,
  fitView,
  resetZoom,
  exportPng,
  exportPdf
})

onMounted(() => {
  renderGraph()
  window.addEventListener('resize', renderGraph)
})

watch(
  () => props.data,
  () => renderGraph(),
  { deep: true }
)

onBeforeUnmount(() => {
  window.removeEventListener('resize', renderGraph)
  if (graph) {
    graph.destroy()
    graph = null
  }
})
</script>

<style scoped>
.graph-host {
  width: 100%;
  height: 100%;
}
</style>
