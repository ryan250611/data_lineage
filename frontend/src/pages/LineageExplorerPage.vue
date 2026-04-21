<template>
  <div class="lineage-page">
    <section class="lineage-hero">
      <div>
        <div class="page-title">血缘探索</div>
        <div class="page-subtitle">
          以目标表为中心查看上下游关系、清洗路径、字段映射与变更影响。
        </div>
      </div>
      <div class="hero-actions">
        <el-radio-group v-model="graphMode" class="mode-switch" @change="refreshGraph">
          <el-radio-button label="table">表级血缘</el-radio-button>
          <el-radio-button label="column">字段血缘</el-radio-button>
        </el-radio-group>
        <el-select v-model="depth" class="depth-select" @change="refreshGraph">
          <el-option :value="1" label="1 层" />
          <el-option :value="2" label="2 层" />
          <el-option :value="3" label="3 层" />
        </el-select>
      </div>
    </section>

    <section class="lineage-overview">
      <div v-for="item in overviewCards" :key="item.label" class="overview-pill">
        <div class="overview-pill-head">
          <div>
            <span class="overview-label">{{ item.label }}</span>
            <strong>{{ item.value }}</strong>
          </div>
          <div :class="['overview-icon-badge', item.tone]">
            <el-icon>
              <component :is="item.icon" />
            </el-icon>
          </div>
        </div>
      </div>
    </section>

    <div class="lineage-layout">
      <aside class="explorer-panel shell-card">
        <div class="panel-title-row">
          <div>
            <div class="panel-title">对象筛选</div>
            <div class="panel-caption">先选服务器和库，再勾选分析目标表。</div>
          </div>
          <el-button text type="primary" @click="selectAllVisible">全选结果</el-button>
        </div>

        <div class="filter-stack">
          <el-select v-model="serverId" placeholder="选择服务器" clearable @change="onServerChange">
            <el-option v-for="server in servers" :key="server.id" :label="server.name" :value="server.id" />
          </el-select>
          <el-select v-model="databaseId" placeholder="选择数据库" clearable @change="loadTables">
            <el-option v-for="database in databases" :key="database.id" :label="database.name" :value="database.id" />
          </el-select>
          <el-input
            v-model="keyword"
            placeholder="搜索表名、展示名"
            clearable
            @clear="syncTableSelection"
            @input="syncTableSelection"
          />
        </div>

        <div class="table-list-header">
          <span>可选表列表</span>
          <span>{{ filteredTables.length }} 张</span>
        </div>

        <el-table
          ref="tableRef"
          :data="filteredTables"
          class="lineage-table-list"
          row-key="id"
          height="620"
          @selection-change="onSelectionChange"
          @row-click="onRowClick"
        >
          <el-table-column type="selection" width="48" reserve-selection />
          <el-table-column label="对象" min-width="200">
            <template #default="{ row }">
              <div class="table-cell-main">
                <div class="table-cell-title">{{ row.displayName }}</div>
                <div class="table-cell-subtitle">{{ row.schemaName }}.{{ row.tableName }}</div>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="refreshFrequency" label="频率" width="110" />
          <el-table-column label="状态" width="88">
            <template #default="{ row }">
              <span :class="['severity-dot', severityClass(row.severity)]"></span>
              {{ row.severity }}
            </template>
          </el-table-column>
        </el-table>
      </aside>

      <section ref="graphBoardRef" class="graph-board shell-card">
        <div class="board-toolbar">
          <div class="board-title-group">
            <div class="panel-title">血缘图谱画布</div>
            <div class="panel-caption">
              <template v-if="graphMode === 'table'">
                点击图谱中的表即可弹出表相关信息，字段解释以表格方式维护。
              </template>
              <template v-else>
                字段血缘采用建模视图展示，参考 Power BI 建模模块中的表与字段关系。
              </template>
            </div>
          </div>
          <div class="board-toolbar-right">
            <div class="board-actions">
              <el-tooltip content="放大">
                <el-button circle @click="canvasRef?.zoomIn()">+</el-button>
              </el-tooltip>
              <el-tooltip content="缩小">
                <el-button circle @click="canvasRef?.zoomOut()">-</el-button>
              </el-tooltip>
              <el-tooltip content="适配画布">
                <el-button circle @click="canvasRef?.fitView()">适</el-button>
              </el-tooltip>
              <el-tooltip content="重置缩放">
                <el-button circle @click="canvasRef?.resetZoom()">1:1</el-button>
              </el-tooltip>
              <el-tooltip content="全屏画布">
                <el-button circle @click="toggleFullscreen">全</el-button>
              </el-tooltip>
              <el-tooltip content="导出 PNG 图片">
                <el-button @click="canvasRef?.exportPng(graphMode === 'table' ? 'lineage-graph' : 'lineage-model')">
                  导出图片
                </el-button>
              </el-tooltip>
              <el-tooltip content="导出 PDF">
                <el-button @click="canvasRef?.exportPdf(graphMode === 'table' ? 'lineage-graph' : 'lineage-model')">
                  导出 PDF
                </el-button>
              </el-tooltip>
            </div>
            <div class="board-legend">
              <span><i class="legend-dot p1"></i>P1/P2 异常</span>
              <span><i class="legend-dot normal"></i>正常对象</span>
              <span><i class="legend-line"></i>依赖链路</span>
            </div>
          </div>
        </div>
        <div v-if="selectedGraphTable" class="graph-selected-info">
          <div class="selected-title-block">
            <div class="selected-caption">当前点击表</div>
            <div class="selected-title">{{ selectedGraphTable.displayName }}</div>
            <div class="selected-subtitle">{{ selectedGraphTable.schemaName }}.{{ selectedGraphTable.tableName }}</div>
          </div>
          <div class="selected-meta-list">
            <div class="selected-meta-chip">
              <span>刷新频率</span>
              <strong>{{ selectedGraphTable.refreshFrequency || '-' }}</strong>
            </div>
            <div class="selected-meta-chip">
              <span>最近状态</span>
              <strong>{{ selectedGraphTable.lastStatus || '-' }}</strong>
            </div>
            <div class="selected-meta-chip">
              <span>主题分类</span>
              <strong>{{ selectedGraphTable.theme || '-' }}</strong>
            </div>
            <div class="selected-meta-chip">
              <span>来源系统</span>
              <strong>{{ selectedGraphTable.businessSystem || '-' }}</strong>
            </div>
          </div>
        </div>
        <div class="graph-stage">
          <GraphCanvas
            v-if="graphMode === 'table'"
            ref="canvasRef"
            :data="graphData"
            @node-click="onGraphNodeClick"
          />
          <ColumnModelCanvas
            v-else
            ref="canvasRef"
            :data="graphData"
            @node-click="onGraphNodeClick"
          />
        </div>
      </section>
    </div>

    <TableDetailDialog
      v-model="detailDialogVisible"
      :detail="detail"
      :logic="logic"
      :highlight-column-id="highlightColumnId"
      @save-description="saveDescription"
      @save-theme="saveTheme"
      @save-business-system="saveBusinessSystem"
      @save-metric="saveMetric"
      @save-column="saveColumn"
    />
  </div>
</template>

<script setup lang="ts">
import {
  Collection,
  Connection,
  Cpu,
  Monitor
} from '@element-plus/icons-vue'
import { ElMessage, type ElTable } from 'element-plus'
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import ColumnModelCanvas from '../components/ColumnModelCanvas.vue'
import GraphCanvas from '../components/GraphCanvas.vue'
import TableDetailDialog from '../components/TableDetailDialog.vue'
import {
  api,
  type GraphResponse,
  type LineageLogicResponse,
  type SourceDatabase,
  type SourceServer,
  type TableDetailResponse,
  type TableMetadata
} from '../services/api'

type GraphViewportExpose = {
  zoomIn: () => void
  zoomOut: () => void
  fitView: () => void
  resetZoom: () => void
  exportPng: (fileName?: string) => void
  exportPdf: (fileName?: string) => Promise<void>
}

type GraphClickPayload = string | { tableId: string; columnId?: string }

const createEmptyTable = (): TableMetadata => ({
  id: '',
  serverId: '',
  databaseId: '',
  schemaName: '',
  tableName: '',
  displayName: '',
  objectType: '',
  description: '',
  theme: '',
  businessSystem: '',
  refreshFrequency: '',
  lastStatus: '',
  lastUpdated: '',
  rowCount: 0,
  severity: 'NORMAL',
  changed: false,
  ownerEmails: [],
  metrics: []
})

const route = useRoute()
const tableRef = ref<InstanceType<typeof ElTable>>()
const canvasRef = ref<GraphViewportExpose>()
const graphBoardRef = ref<HTMLElement | null>(null)

const servers = ref<SourceServer[]>([])
const databases = ref<SourceDatabase[]>([])
const sourceTables = ref<TableMetadata[]>([])
const selectedTableIds = ref<string[]>([])
const graphData = ref<GraphResponse>({ nodes: [], edges: [] })
const detailDialogVisible = ref(false)
const detail = ref<TableDetailResponse>({ table: createEmptyTable(), columns: [], history: [] })
const logic = ref<LineageLogicResponse>({ table: createEmptyTable(), jobs: [], edges: [] })

const serverId = ref<string>()
const databaseId = ref<string>()
const keyword = ref('')
const graphMode = ref<'table' | 'column'>('table')
const depth = ref(2)
const highlightColumnId = ref('')

const currentServer = computed(() => servers.value.find((item) => item.id === serverId.value))
const currentDatabase = computed(() => databases.value.find((item) => item.id === databaseId.value))
const selectedGraphTable = computed(() => (detail.value.table?.id ? detail.value.table : null))
const overviewCards = computed(() => [
  { label: '当前服务器', value: currentServer.value?.name ?? '未选择', icon: Monitor, tone: 'tone-blue' },
  { label: '当前数据库', value: currentDatabase.value?.name ?? '未选择', icon: Collection, tone: 'tone-purple' },
  { label: '已选目标表', value: selectedTableIds.value.length, icon: Connection, tone: 'tone-green' },
  { label: graphMode.value === 'table' ? '图谱节点' : '字段节点', value: graphData.value.nodes.length, icon: Cpu, tone: 'tone-orange' }
])

const filteredTables = computed(() => {
  const query = keyword.value.trim().toLowerCase()
  if (!query) return sourceTables.value
  return sourceTables.value.filter((item) =>
    item.tableName.toLowerCase().includes(query) || item.displayName.toLowerCase().includes(query)
  )
})

function tagType(severity: string) {
  if (severity === 'P1') return 'danger'
  if (severity === 'P2') return 'warning'
  if (severity === 'P3') return ''
  return 'success'
}

function severityClass(severity: string) {
  if (severity === 'P1') return 'is-p1'
  if (severity === 'P2') return 'is-p2'
  if (severity === 'P3') return 'is-p3'
  return 'is-normal'
}

async function bootstrap() {
  servers.value = await api.getServers()
  if (route.query.tableId) {
    await restoreFromRoute()
    return
  }
  if (servers.value[0]) {
    serverId.value = servers.value[0].id
    await onServerChange()
  }
}

async function restoreFromRoute() {
  const targetTableId = String(route.query.tableId || '')
  const targetColumnId = String(route.query.columnId || '')
  const targetMode = String(route.query.mode || 'table')
  const allVisibleTables = await api.getTables(undefined, '')
  const targetTable = allVisibleTables.find((item) => item.id === targetTableId)

  if (!targetTable) {
    if (servers.value[0]) {
      serverId.value = servers.value[0].id
      await onServerChange()
    }
    return
  }

  graphMode.value = targetMode === 'column' ? 'column' : 'table'
  highlightColumnId.value = targetColumnId
  serverId.value = targetTable.serverId
  databases.value = await api.getDatabases(serverId.value)
  databaseId.value = targetTable.databaseId
  await loadTables()
  setSelectedTables([targetTable.id])
  await refreshGraph()
  await openDetail(targetTable.id)
}

async function onServerChange() {
  databases.value = await api.getDatabases(serverId.value)
  databaseId.value = databases.value[0]?.id
  await loadTables()
}

async function loadTables() {
  sourceTables.value = await api.getTables(databaseId.value, '')
  await nextTick()
  if (!selectedTableIds.value.length && sourceTables.value[0]) {
    setSelectedTables([sourceTables.value[0].id])
    await refreshGraph()
  }
  syncTableSelection()
}

function setSelectedTables(ids: string[]) {
  selectedTableIds.value = ids
}

function syncTableSelection() {
  nextTick(() => {
    tableRef.value?.clearSelection()
    filteredTables.value.forEach((row) => {
      if (selectedTableIds.value.includes(row.id)) {
        tableRef.value?.toggleRowSelection(row, true)
      }
    })
  })
}

function selectAllVisible() {
  setSelectedTables(filteredTables.value.map((item) => item.id))
  syncTableSelection()
  refreshGraph()
}

function onSelectionChange(rows: TableMetadata[]) {
  setSelectedTables(rows.map((item) => item.id))
  refreshGraph()
}

function onRowClick(row: TableMetadata) {
  openDetail(row.id)
}

function onGraphNodeClick(payload: GraphClickPayload) {
  if (typeof payload === 'string') {
    const node = graphData.value.nodes.find((item) => item.id === payload)
    const targetTableId = node?.parentId ?? payload
    highlightColumnId.value = ''
    if (targetTableId) {
      openDetail(targetTableId)
    }
    return
  }

  highlightColumnId.value = payload.columnId ?? ''
  openDetail(payload.tableId)
}

async function refreshGraph() {
  if (!selectedTableIds.value.length) {
    graphData.value = { nodes: [], edges: [] }
    return
  }

  graphData.value =
    graphMode.value === 'table'
      ? await api.getTableGraph(selectedTableIds.value, depth.value)
      : await api.getColumnGraph(selectedTableIds.value, depth.value)
}

async function openDetail(tableId: string) {
  const [detailData, logicData] = await Promise.all([
    api.getTableDetail(tableId),
    api.getLineageLogic(tableId)
  ])
  detail.value = detailData
  logic.value = logicData
  detailDialogVisible.value = true
}

async function saveDescription(content: string) {
  if (!detail.value.table?.id) return
  await api.updateTableDescription(detail.value.table.id, content)
  ElMessage.success('表描述已更新')
  await openDetail(detail.value.table.id)
}

async function saveTheme(theme: string) {
  if (!detail.value.table?.id) return
  await api.updateTheme(detail.value.table.id, theme)
  ElMessage.success('主题已更新')
  await openDetail(detail.value.table.id)
}

async function saveBusinessSystem(businessSystem: string) {
  if (!detail.value.table?.id) return
  await api.updateBusinessSystem(detail.value.table.id, businessSystem)
  ElMessage.success('来源系统已更新')
  await openDetail(detail.value.table.id)
}

async function saveMetric(payload: { name: string; definition: string; remark: string }) {
  if (!detail.value.table?.id) return
  await api.updateMetric(detail.value.table.id, payload)
  ElMessage.success('指标已新增')
  await openDetail(detail.value.table.id)
}

async function saveColumn(payload: { columnId: string; content: string }) {
  await api.updateColumnDescription(payload.columnId, payload.content)
  ElMessage.success('字段解释已更新')
  if (detail.value.table?.id) {
    await openDetail(detail.value.table.id)
  }
}

async function toggleFullscreen() {
  const host = graphBoardRef.value
  if (!host) return
  if (!document.fullscreenElement) {
    await host.requestFullscreen?.()
    canvasRef.value?.fitView()
    return
  }
  await document.exitFullscreen?.()
  canvasRef.value?.fitView()
}

watch(filteredTables, () => {
  syncTableSelection()
})

onMounted(bootstrap)
</script>

<style scoped>
.lineage-page {
  display: grid;
  gap: 16px;
}

.lineage-hero {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 22px 24px;
  border-radius: 22px;
  background:
    radial-gradient(circle at top left, rgba(59, 130, 246, 0.16), transparent 30%),
    linear-gradient(135deg, #ffffff, #f7faff 42%, #f8fafc);
  border: 1px solid rgba(226, 232, 240, 0.9);
  box-shadow: 0 18px 40px rgba(15, 23, 42, 0.06);
}

.hero-actions {
  display: flex;
  gap: 12px;
  align-items: center;
}

.depth-select {
  width: 112px;
}

.lineage-overview {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.overview-pill {
  padding: 14px 18px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.86);
  border: 1px solid #e6edf5;
  box-shadow: 0 10px 24px rgba(15, 23, 42, 0.05);
}

.overview-pill-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.overview-label {
  display: block;
  color: #64748b;
  font-size: 12px;
  margin-bottom: 6px;
}

.overview-icon-badge {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 14px;
  border: 1px solid transparent;
  font-size: 18px;
}

.tone-green {
  color: #65a30d;
  background: linear-gradient(135deg, rgba(217, 249, 157, 0.45), rgba(255, 255, 255, 0.96));
  border-color: rgba(163, 230, 53, 0.4);
}

.tone-blue {
  color: #2563eb;
  background: linear-gradient(135deg, rgba(191, 219, 254, 0.5), rgba(255, 255, 255, 0.96));
  border-color: rgba(96, 165, 250, 0.38);
}

.tone-purple {
  color: #7c3aed;
  background: linear-gradient(135deg, rgba(221, 214, 254, 0.5), rgba(255, 255, 255, 0.96));
  border-color: rgba(167, 139, 250, 0.38);
}

.tone-orange {
  color: #ea580c;
  background: linear-gradient(135deg, rgba(254, 215, 170, 0.52), rgba(255, 255, 255, 0.96));
  border-color: rgba(251, 146, 60, 0.38);
}

.shell-card {
  border-radius: 22px;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid rgba(226, 232, 240, 0.85);
  box-shadow: 0 20px 40px rgba(15, 23, 42, 0.06);
  backdrop-filter: blur(8px);
}

.lineage-layout {
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.explorer-panel {
  padding: 18px;
  min-height: 840px;
}

.graph-board {
  padding: 14px;
  min-height: 840px;
}

.panel-title-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}

.panel-title {
  font-size: 18px;
  font-weight: 700;
  color: #0f172a;
}

.panel-caption {
  margin-top: 4px;
  color: #64748b;
  font-size: 13px;
  line-height: 1.5;
}

.filter-stack {
  display: grid;
  gap: 12px;
  margin: 16px 0;
}

.table-list-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: 10px;
  color: #475569;
  font-weight: 600;
  font-size: 13px;
}

:deep(.lineage-table-list .el-table__inner-wrapper::before) {
  display: none;
}

:deep(.lineage-table-list td),
:deep(.lineage-table-list th) {
  border-bottom: 1px solid #f1f5f9 !important;
}

.table-cell-title {
  font-weight: 600;
  color: #0f172a;
}

.table-cell-subtitle {
  margin-top: 2px;
  color: #64748b;
  font-size: 12px;
}

.severity-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 6px;
}

.severity-dot.is-p1 {
  background: #dc2626;
}

.severity-dot.is-p2 {
  background: #f97316;
}

.severity-dot.is-p3 {
  background: #f59e0b;
}

.severity-dot.is-normal {
  background: #22c55e;
}

.board-toolbar {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
}

.board-toolbar-right {
  display: grid;
  gap: 10px;
  justify-items: end;
}

.board-actions {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.graph-stage {
  height: 760px;
  margin-top: 14px;
  border-radius: 18px;
  background:
    linear-gradient(#ffffff, #ffffff),
    linear-gradient(90deg, rgba(226, 232, 240, 0.6) 1px, transparent 1px),
    linear-gradient(rgba(226, 232, 240, 0.6) 1px, transparent 1px);
  background-size: auto, 24px 24px, 24px 24px;
  background-position: center;
  border: 1px solid #edf2f7;
  overflow: hidden;
}

.graph-selected-info {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: stretch;
  margin-top: 14px;
  padding: 14px 16px;
  border-radius: 18px;
  background: linear-gradient(135deg, rgba(239, 246, 255, 0.92), rgba(255, 255, 255, 0.98));
  border: 1px solid rgba(191, 219, 254, 0.85);
}

.selected-title-block {
  min-width: 260px;
}

.selected-caption {
  color: #64748b;
  font-size: 12px;
  margin-bottom: 6px;
}

.selected-title {
  color: #0f172a;
  font-size: 17px;
  font-weight: 700;
}

.selected-subtitle {
  margin-top: 4px;
  color: #2563eb;
  font-size: 12px;
  font-weight: 600;
}

.selected-meta-list {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.selected-meta-chip {
  padding: 12px 14px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid #dbeafe;
}

.selected-meta-chip span {
  display: block;
  margin-bottom: 6px;
  color: #64748b;
  font-size: 12px;
}

.selected-meta-chip strong {
  color: #0f172a;
  font-size: 14px;
}

.board-legend {
  display: flex;
  gap: 14px;
  align-items: center;
  color: #64748b;
  font-size: 12px;
}

.legend-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 6px;
}

.legend-dot.p1 {
  background: #f97316;
}

.legend-dot.normal {
  background: #22c55e;
}

.legend-line {
  display: inline-block;
  width: 20px;
  height: 1px;
  margin-right: 6px;
  background: #cbd5e1;
  vertical-align: middle;
}

@media (max-width: 1280px) {
  .lineage-layout,
  .lineage-overview {
    grid-template-columns: 1fr;
  }

  .lineage-hero,
  .board-toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .board-toolbar-right {
    justify-items: start;
  }

  .graph-selected-info,
  .selected-meta-list {
    grid-template-columns: 1fr;
    flex-direction: column;
  }
}
</style>
