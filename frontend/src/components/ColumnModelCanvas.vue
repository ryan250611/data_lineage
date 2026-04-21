<template>
  <div ref="boardRef" class="column-model-board">
    <div
      ref="surfaceRef"
      class="column-model-surface"
      :style="{
        transform: `scale(${zoom})`,
        width: `${layout.surfaceSize.width}px`,
        height: `${layout.surfaceSize.height}px`
      }"
    >
      <svg class="column-links" :width="layout.surfaceSize.width" :height="layout.surfaceSize.height">
        <defs>
          <filter id="glow-shadow" x="-20%" y="-20%" width="140%" height="140%">
            <feDropShadow dx="0" dy="4" stdDeviation="4" flood-color="rgba(37, 99, 235, 0.12)" />
          </filter>
        </defs>
        <path
          v-for="line in layout.lines"
          :key="line.id"
          :d="line.path"
          :stroke="line.color"
          :stroke-width="line.strokeWidth"
          fill="none"
          stroke-linecap="round"
          filter="url(#glow-shadow)"
        />
      </svg>

      <div
        v-for="lane in layout.lanes"
        :key="lane.key"
        class="lane-badge"
        :style="{ left: `${lane.badgeX}px`, top: `${lane.badgeY}px` }"
      >
        {{ lane.label }}
      </div>

      <article
        v-for="table in layout.tables"
        :key="table.id"
        :class="['model-table-card', table.selected ? 'is-selected' : '', table.changed ? 'is-changed' : '']"
        :style="{ left: `${table.x}px`, top: `${table.y}px`, width: `${table.width}px` }"
      >
        <button class="table-card-header" type="button" @click="emit('node-click', { tableId: table.id })">
          <div>
            <div class="table-display-name">{{ table.displayName }}</div>
            <div class="table-physical-name">{{ table.tableName }}</div>
          </div>
          <el-tag
            size="small"
            :type="table.severity === 'P1' ? 'danger' : table.severity === 'P2' ? 'warning' : table.severity === 'P3' ? '' : 'success'"
          >
            {{ table.columns.length }} 字段
          </el-tag>
        </button>

        <div class="table-card-columns">
          <button
            v-for="column in table.columns"
            :key="column.id"
            type="button"
            :class="['column-row', activeColumnId === column.id ? 'is-active' : '']"
            @click="selectColumn(table.id, column.id)"
          >
            <span :class="['column-dot', severityClass(column.severity)]"></span>
            <div class="column-main">
              <div class="column-name">{{ column.columnName }}</div>
              <div class="column-type">{{ column.dataType }}</div>
            </div>
            <span class="column-status">{{ column.status }}</span>
          </button>
        </div>
      </article>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import html2canvas from 'html2canvas'
import { jsPDF } from 'jspdf'
import type { GraphResponse } from '../services/api'
import {
  buildColumnModelLayout,
  severityClass,
  type ColumnClickPayload
} from './column-model-layout'

const props = defineProps<{
  data: GraphResponse
}>()

const emit = defineEmits<{
  (e: 'node-click', payload: ColumnClickPayload): void
}>()

const boardRef = ref<HTMLDivElement | null>(null)
const surfaceRef = ref<HTMLDivElement | null>(null)
const zoom = ref(1)
const activeColumnId = ref('')

const layout = computed(() => buildColumnModelLayout(props.data))

function selectColumn(tableId: string, columnId: string) {
  activeColumnId.value = columnId
  emit('node-click', { tableId, columnId })
}

function zoomIn() {
  zoom.value = Math.min(zoom.value * 1.15, 2.4)
}

function zoomOut() {
  zoom.value = Math.max(zoom.value / 1.15, 0.55)
}

function resetZoom() {
  zoom.value = 1
}

function fitView() {
  const board = boardRef.value
  if (!board) return

  const width = layout.value.surfaceSize.width || 1200
  const height = layout.value.surfaceSize.height || 720
  const scaleX = (board.clientWidth - 48) / width
  const scaleY = (board.clientHeight - 48) / height
  zoom.value = Math.max(0.55, Math.min(1.05, scaleX, scaleY))
}

async function exportPng(fileName = 'lineage-column-model') {
  const surface = surfaceRef.value
  if (!surface) return
  const canvas = await html2canvas(surface, {
    backgroundColor: '#f6f9fc',
    scale: 2
  })
  const link = document.createElement('a')
  link.href = canvas.toDataURL('image/png')
  link.download = `${fileName}.png`
  link.click()
}

async function exportPdf(fileName = 'lineage-column-model') {
  const surface = surfaceRef.value
  if (!surface) return
  const canvas = await html2canvas(surface, {
    backgroundColor: '#f6f9fc',
    scale: 2
  })
  const dataUrl = canvas.toDataURL('image/png')
  const pdf = new jsPDF({
    orientation: canvas.width > canvas.height ? 'landscape' : 'portrait',
    unit: 'px',
    format: 'a4'
  })
  const pageWidth = pdf.internal.pageSize.getWidth()
  const pageHeight = pdf.internal.pageSize.getHeight()
  const scale = Math.min(pageWidth / canvas.width, pageHeight / canvas.height)
  const width = canvas.width * scale
  const height = canvas.height * scale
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

watch(
  () => props.data,
  () => {
    activeColumnId.value = ''
  },
  { deep: true }
)

onMounted(() => {
  fitView()
  window.addEventListener('resize', fitView)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', fitView)
})
</script>

<style scoped>
.column-model-board {
  position: relative;
  height: 100%;
  min-height: 720px;
  overflow: auto;
  padding: 18px;
  border-radius: 20px;
  background:
    radial-gradient(circle at top left, rgba(59, 130, 246, 0.08), transparent 22%),
    linear-gradient(180deg, #f8fbff, #f6f9fc 35%, #f8fafc);
}

.column-model-surface {
  position: relative;
  min-width: 100%;
  transform-origin: top left;
}

.column-links {
  position: absolute;
  inset: 0;
  z-index: 0;
  pointer-events: none;
}

.lane-badge {
  position: absolute;
  z-index: 1;
  width: fit-content;
  padding: 7px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid #dbe4ef;
  color: #475569;
  font-size: 12px;
  font-weight: 700;
}

.model-table-card {
  position: absolute;
  z-index: 1;
  border-radius: 20px;
  border: 1px solid #dbe4ef;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 18px 30px rgba(15, 23, 42, 0.07);
  overflow: hidden;
}

.model-table-card.is-selected {
  border-color: rgba(37, 99, 235, 0.35);
  box-shadow: 0 22px 36px rgba(37, 99, 235, 0.12);
}

.model-table-card.is-changed {
  border-color: rgba(249, 115, 22, 0.35);
}

.table-card-header {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
  border: 0;
  background: linear-gradient(180deg, #eff6ff, #ffffff);
  cursor: pointer;
}

.table-display-name {
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
  text-align: left;
}

.table-physical-name {
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
  text-align: left;
}

.table-card-columns {
  display: grid;
}

.column-row {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 54px;
  padding: 12px 16px;
  border: 0;
  border-top: 1px solid #edf2f7;
  background: #ffffff;
  text-align: left;
  cursor: pointer;
}

.column-row:hover,
.column-row.is-active {
  background: #f8fbff;
}

.column-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  flex: none;
}

.column-dot.is-p1 {
  background: #dc2626;
}

.column-dot.is-p2 {
  background: #f97316;
}

.column-dot.is-p3 {
  background: #f59e0b;
}

.column-dot.is-normal {
  background: #22c55e;
}

.column-main {
  flex: 1;
  min-width: 0;
}

.column-name {
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
}

.column-type,
.column-status {
  margin-top: 3px;
  color: #64748b;
  font-size: 11px;
}
</style>
