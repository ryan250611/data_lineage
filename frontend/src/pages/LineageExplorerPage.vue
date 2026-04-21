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
            <div class="panel-caption">白板视图展示表/字段卡片、依赖方向和清洗链路。</div>
          </div>
          <div class="board-toolbar-right">
            <div class="board-actions">
              <el-tooltip content="放大">
                <el-button circle @click="graphCanvasRef?.zoomIn()">+</el-button>
              </el-tooltip>
              <el-tooltip content="缩小">
                <el-button circle @click="graphCanvasRef?.zoomOut()">-</el-button>
              </el-tooltip>
              <el-tooltip content="适配画布">
                <el-button circle @click="graphCanvasRef?.fitView()">适</el-button>
              </el-tooltip>
              <el-tooltip content="重置缩放">
                <el-button circle @click="graphCanvasRef?.resetZoom()">1:1</el-button>
              </el-tooltip>
              <el-tooltip content="全屏画布">
                <el-button circle @click="toggleFullscreen">全</el-button>
              </el-tooltip>
              <el-tooltip content="导出 PNG 图片">
                <el-button @click="graphCanvasRef?.exportPng('lineage-graph')">导出图片</el-button>
              </el-tooltip>
              <el-tooltip content="导出 PDF">
                <el-button @click="graphCanvasRef?.exportPdf('lineage-graph')">导出 PDF</el-button>
              </el-tooltip>
            </div>
            <div class="board-legend">
              <span><i class="legend-dot p1"></i>P1/P2 异常</span>
              <span><i class="legend-dot normal"></i>正常对象</span>
              <span><i class="legend-line"></i>依赖链路</span>
            </div>
          </div>
        </div>
        <div class="graph-stage">
          <GraphCanvas ref="graphCanvasRef" :data="graphData" @node-click="onGraphNodeClick" />
        </div>
      </section>

      <aside v-if="hasDetail" class="detail-panel shell-card">
        <div class="detail-header">
          <div>
            <div class="panel-title">{{ detail.table.displayName }}</div>
            <div class="panel-caption">{{ detail.table.schemaName }}.{{ detail.table.tableName }}</div>
          </div>
          <el-tag :type="tagType(detail.table.severity)" effect="dark">{{ detail.table.severity }}</el-tag>
        </div>

        <div class="meta-summary">
          <div class="meta-item">
            <span>刷新频率</span>
            <strong>{{ detail.table.refreshFrequency }}</strong>
          </div>
          <div class="meta-item">
            <span>最近状态</span>
            <strong>{{ detail.table.lastStatus }}</strong>
          </div>
          <div class="meta-item">
            <span>主题分类</span>
            <strong>{{ detail.table.theme }}</strong>
          </div>
          <div class="meta-item">
            <span>来源系统</span>
            <strong>{{ detail.table.businessSystem }}</strong>
          </div>
        </div>

        <el-collapse class="detail-collapse">
          <el-collapse-item title="表描述" name="desc">
            <el-input v-model="descriptionDraft" type="textarea" :rows="4" />
            <div class="action-row">
              <el-button type="primary" @click="saveDescription">保存表描述</el-button>
            </div>
          </el-collapse-item>

          <el-collapse-item title="主题分类" name="theme">
            <el-input v-model="themeDraft" />
            <div class="action-row">
              <el-button type="primary" @click="saveTheme">保存主题</el-button>
            </div>
          </el-collapse-item>

          <el-collapse-item title="来源业务系统" name="system">
            <el-input v-model="businessDraft" />
            <div class="action-row">
              <el-button type="primary" @click="saveBusinessSystem">保存来源系统</el-button>
            </div>
          </el-collapse-item>

          <el-collapse-item title="指标标记" name="metric">
            <el-alert
              title="指标可连续新增多个，不限数量；每次保存都会保留一条独立记录。"
              type="info"
              :closable="false"
              show-icon
            />
            <el-form label-position="top">
              <el-form-item label="指标名称">
                <el-input v-model="metricForm.name" />
              </el-form-item>
              <el-form-item label="指标定义">
                <el-input v-model="metricForm.definition" type="textarea" :rows="3" />
              </el-form-item>
              <el-form-item label="备注">
                <el-input v-model="metricForm.remark" />
              </el-form-item>
              <el-button type="primary" @click="saveMetric">新增指标</el-button>
            </el-form>

            <div class="metric-list">
              <div class="metric-total">已记录 {{ detail.table.metrics.length }} 个指标</div>
              <div v-for="metric in detail.table.metrics" :key="metric.id" class="metric-card">
                <div class="metric-name">{{ metric.name }}</div>
                <div class="metric-definition">{{ metric.definition }}</div>
                <div class="metric-meta">{{ metric.editor }} · {{ formatTime(metric.editedAt) }}</div>
              </div>
            </div>
          </el-collapse-item>

          <el-collapse-item title="字段解释" name="column">
            <div class="column-editor-list">
              <div v-for="row in detail.columns" :key="row.id" class="column-editor-card">
                <div :class="['column-editor-header', highlightColumnId === row.id ? 'is-highlight-card' : '']">
                  <div>
                    <div class="column-name">{{ row.columnName }}</div>
                    <div class="column-type">{{ row.dataType }}</div>
                  </div>
                  <el-tag size="small" :type="tagType(row.severity)">{{ row.severity }}</el-tag>
                </div>
                <el-input v-model="columnDrafts[row.id]" type="textarea" :rows="2" />
                <div class="action-row">
                  <el-button size="small" @click="saveColumn(row.id)">保存字段解释</el-button>
                </div>
              </div>
            </div>
          </el-collapse-item>

          <el-collapse-item title="清洗逻辑与任务" name="logic">
            <div class="logic-list">
              <div v-for="edge in logic.edges" :key="edge.id" class="logic-card">
                <div class="logic-title">{{ edge.logicSummary }}</div>
                <div class="logic-meta">{{ edge.frequency }} · {{ edge.lastRunStatus }} · {{ formatTime(edge.lastRunAt) }}</div>
              </div>
            </div>

            <div class="job-list">
              <div v-for="job in logic.jobs" :key="job.id" class="job-card">
                <div class="job-card-header">
                  <div class="job-name">{{ job.name }}</div>
                  <el-tag size="small" :type="job.lastRunStatus === 'FAILED' ? 'danger' : 'success'">
                    {{ job.lastRunStatus }}
                  </el-tag>
                </div>
                <div class="job-meta">{{ job.schedulerType }} · {{ job.schedule }}</div>
                <el-input :model-value="job.rawSql" type="textarea" :rows="5" readonly />
              </div>
            </div>
          </el-collapse-item>

          <el-collapse-item title="历史版本" name="history">
            <el-timeline>
              <el-timeline-item v-for="item in detail.history" :key="item.id" :timestamp="formatTime(item.editedAt)">
                <div class="history-title">{{ item.category }}</div>
                <div>{{ item.content }}</div>
                <div class="history-editor">{{ item.editor }}</div>
              </el-timeline-item>
            </el-timeline>
          </el-collapse-item>
        </el-collapse>
      </aside>

      <div v-else class="empty-detail shell-card">
        <el-empty description="请选择目标表查看详情" />
      </div>
    </div>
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
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import GraphCanvas from '../components/GraphCanvas.vue'
import {
  api,
  type GraphResponse,
  type LineageLogicResponse,
  type SourceDatabase,
  type SourceServer,
  type TableDetailResponse,
  type TableMetadata
} from '../services/api'

type GraphCanvasExpose = {
  zoomIn: () => void
  zoomOut: () => void
  fitView: () => void
  resetZoom: () => void
  exportPng: (fileName?: string) => void
  exportPdf: (fileName?: string) => Promise<void>
}

const route = useRoute()
const tableRef = ref<InstanceType<typeof ElTable>>()
const graphCanvasRef = ref<GraphCanvasExpose>()
const graphBoardRef = ref<HTMLElement | null>(null)

const servers = ref<SourceServer[]>([])
const databases = ref<SourceDatabase[]>([])
const sourceTables = ref<TableMetadata[]>([])
const selectedTableIds = ref<string[]>([])
const graphData = ref<GraphResponse>({ nodes: [], edges: [] })
const detail = ref<TableDetailResponse>({ table: {} as TableMetadata, columns: [], history: [] })
const logic = ref<LineageLogicResponse>({ table: undefined as unknown as TableMetadata, jobs: [], edges: [] })

const serverId = ref<string>()
const databaseId = ref<string>()
const keyword = ref('')
const graphMode = ref<'table' | 'column'>('table')
const depth = ref(2)
const descriptionDraft = ref('')
const themeDraft = ref('')
const businessDraft = ref('')
const highlightColumnId = ref('')
const columnDrafts = reactive<Record<string, string>>({})
const metricForm = reactive({
  name: '',
  definition: '',
  remark: ''
})

const currentServer = computed(() => servers.value.find((item) => item.id === serverId.value))
const currentDatabase = computed(() => databases.value.find((item) => item.id === databaseId.value))
const hasDetail = computed(() => Boolean(detail.value.table && detail.value.table.id))
const overviewCards = computed(() => [
  { label: '当前服务器', value: currentServer.value?.name ?? '未选择', icon: Monitor, tone: 'tone-blue' },
  { label: '当前数据库', value: currentDatabase.value?.name ?? '未选择', icon: Collection, tone: 'tone-purple' },
  { label: '已选目标表', value: selectedTableIds.value.length, icon: Connection, tone: 'tone-green' },
  { label: '图谱节点', value: graphData.value.nodes.length, icon: Cpu, tone: 'tone-orange' }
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

function formatTime(value?: string) {
  return value ? new Date(value).toLocaleString('zh-CN') : '-'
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

  const localTarget = sourceTables.value.find((item) => item.id === targetTable.id)
  if (localTarget) {
    toggleSelection([localTarget])
  } else {
    selectedTableIds.value = [targetTable.id]
    await refreshGraph()
    await loadDetail(targetTable.id)
  }
}

async function onServerChange() {
  databases.value = await api.getDatabases(serverId.value)
  databaseId.value = databases.value[0]?.id
  await loadTables()
}

async function loadTables() {
  sourceTables.value = await api.getTables(databaseId.value, '')
  await nextTick()
  syncTableSelection()
  if (sourceTables.value.length > 0 && selectedTableIds.value.length === 0) {
    toggleSelection([sourceTables.value[0]])
  }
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
  toggleSelection(filteredTables.value)
}

function toggleSelection(rows: TableMetadata[]) {
  selectedTableIds.value = rows.map((item) => item.id)
  nextTick(() => {
    tableRef.value?.clearSelection()
    filteredTables.value.forEach((row) => {
      tableRef.value?.toggleRowSelection(row, selectedTableIds.value.includes(row.id))
    })
  })
  refreshGraph()
  if (rows[0]) {
    loadDetail(rows[0].id)
  }
}

function onSelectionChange(rows: TableMetadata[]) {
  selectedTableIds.value = rows.map((item) => item.id)
  refreshGraph()
  if (rows[0]) {
    loadDetail(rows[0].id)
  }
}

function onRowClick(row: TableMetadata) {
  loadDetail(row.id)
}

function onGraphNodeClick(id: string) {
  const node = graphData.value.nodes.find((item) => item.id === id)
  const targetTableId = node?.parentId ?? id
  if (targetTableId) {
    loadDetail(targetTableId)
  }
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

async function loadDetail(tableId: string) {
  const [detailData, logicData] = await Promise.all([
    api.getTableDetail(tableId),
    api.getLineageLogic(tableId)
  ])
  detail.value = detailData
  logic.value = logicData
  descriptionDraft.value = detailData.table.description
  themeDraft.value = detailData.table.theme
  businessDraft.value = detailData.table.businessSystem
  if (!route.query.columnId) {
    highlightColumnId.value = ''
  }
  Object.keys(columnDrafts).forEach((key) => delete columnDrafts[key])
  detailData.columns.forEach((column) => {
    columnDrafts[column.id] = column.description
  })
}

async function saveDescription() {
  if (!detail.value.table?.id) return
  await api.updateTableDescription(detail.value.table.id, descriptionDraft.value)
  ElMessage.success('表描述已更新')
  await loadDetail(detail.value.table.id)
}

async function saveTheme() {
  if (!detail.value.table?.id) return
  await api.updateTheme(detail.value.table.id, themeDraft.value)
  ElMessage.success('主题已更新')
  await loadDetail(detail.value.table.id)
}

async function saveBusinessSystem() {
  if (!detail.value.table?.id) return
  await api.updateBusinessSystem(detail.value.table.id, businessDraft.value)
  ElMessage.success('来源系统已更新')
  await loadDetail(detail.value.table.id)
}

async function saveMetric() {
  if (!detail.value.table?.id || !metricForm.name || !metricForm.definition) return
  await api.updateMetric(detail.value.table.id, metricForm)
  ElMessage.success('指标已新增')
  metricForm.name = ''
  metricForm.definition = ''
  metricForm.remark = ''
  await loadDetail(detail.value.table.id)
}

async function saveColumn(columnId: string) {
  await api.updateColumnDescription(columnId, columnDrafts[columnId])
  ElMessage.success('字段解释已更新')
  if (detail.value.table?.id) {
    await loadDetail(detail.value.table.id)
  }
}

async function toggleFullscreen() {
  const host = graphBoardRef.value
  if (!host) return
  if (!document.fullscreenElement) {
    await host.requestFullscreen?.()
    graphCanvasRef.value?.fitView()
    return
  }
  await document.exitFullscreen?.()
  graphCanvasRef.value?.fitView()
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
  grid-template-columns: 320px minmax(0, 1fr) 420px;
  gap: 16px;
  align-items: start;
}

.explorer-panel,
.detail-panel,
.empty-detail {
  padding: 18px;
  min-height: 840px;
}

.graph-board {
  padding: 14px;
  min-height: 840px;
}

.panel-title-row,
.detail-header {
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

.meta-summary {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin: 16px 0;
}

.meta-item {
  padding: 12px 14px;
  border-radius: 16px;
  background: #f8fafc;
  border: 1px solid #edf2f7;
}

.meta-item span {
  display: block;
  color: #64748b;
  font-size: 12px;
  margin-bottom: 6px;
}

.meta-item strong {
  color: #0f172a;
  font-size: 14px;
}

.detail-collapse {
  margin-top: 8px;
}

.action-row {
  margin-top: 10px;
}

.metric-list,
.column-editor-list,
.logic-list,
.job-list {
  display: grid;
  gap: 10px;
  margin-top: 16px;
}

.metric-total {
  color: #64748b;
  font-size: 12px;
  margin-bottom: 2px;
}

.metric-card,
.column-editor-card,
.logic-card,
.job-card {
  padding: 14px;
  border-radius: 16px;
  background: #fbfdff;
  border: 1px solid #eaf0f6;
}

.metric-name,
.logic-title,
.job-name,
.history-title,
.column-name {
  font-weight: 700;
  color: #0f172a;
}

.metric-definition,
.logic-meta,
.job-meta,
.history-editor,
.column-type {
  margin-top: 6px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.6;
}

.column-editor-header,
.job-card-header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
  margin-bottom: 10px;
}

.is-highlight-card {
  padding: 10px;
  border-radius: 12px;
  background: linear-gradient(135deg, rgba(59, 130, 246, 0.08), rgba(14, 165, 233, 0.08));
  border: 1px solid rgba(59, 130, 246, 0.18);
}

.empty-detail {
  display: grid;
  place-items: center;
}

@media (max-width: 1600px) {
  .lineage-layout {
    grid-template-columns: 300px minmax(0, 1fr) 380px;
  }
}
</style>
