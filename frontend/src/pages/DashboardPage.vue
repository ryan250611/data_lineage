<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">资产管理</div>
        <div class="page-subtitle">展示 SQL Server 资产总览、异常提醒与时间区间变更记录。</div>
      </div>
      <el-button type="primary" @click="refreshAll">刷新首页</el-button>
    </div>

    <div class="summary-grid">
      <div v-for="item in summaryCards" :key="item.label" class="summary-card">
        <div class="summary-card-head">
          <div>
            <div class="label">{{ item.label }}</div>
            <div class="value">{{ item.value }}</div>
          </div>
          <div class="summary-card-side">
            <div :class="['summary-icon-badge', item.tone]">
              <el-icon>
                <component :is="item.icon" />
              </el-icon>
            </div>
            <el-button v-if="item.clickable" text type="primary" @click="openCardDetail(item.key)">查看</el-button>
          </div>
        </div>
      </div>
    </div>

    <el-row :gutter="16" class="dashboard-panel-row">
      <el-col :span="12">
        <el-card class="section-card">
          <template #header>异常提醒</template>
          <el-table :data="anomalies" height="420">
            <el-table-column prop="severity" label="等级" width="90" />
            <el-table-column prop="title" label="标题" />
            <el-table-column prop="status" label="状态" width="90" />
            <el-table-column label="发生时间" width="180">
              <template #default="{ row }">{{ formatTime(row.occurredAt) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card class="section-card">
          <template #header>
            <div class="changes-header">
              <div>
                <div>最近变更</div>
                <div class="changes-filter-tip">支持自定义时间范围；未选择时默认统计近 7 天。</div>
              </div>
              <div class="changes-tools">
                <el-date-picker
                  v-model="timeRange"
                  type="daterange"
                  range-separator="至"
                  start-placeholder="开始日期"
                  end-placeholder="结束日期"
                  value-format="YYYY-MM-DD"
                  clearable
                  class="change-range"
                />
                <el-input
                  v-model="changeKeyword"
                  placeholder="搜索数据表名或字段名"
                  clearable
                  class="change-search"
                />
              </div>
            </div>
          </template>
          <el-timeline class="recent-change-list">
            <el-timeline-item
              v-for="item in filteredRecentChanges"
              :key="item.id"
              :timestamp="formatTime(item.changedAt)"
              :type="timelineType(item.severity)"
            >
              <div class="change-title">{{ item.changeSummary }}</div>
              <div class="change-meta">
                {{ item.databaseName }} · {{ item.tableName }}<span v-if="item.columnName"> · {{ item.columnName }}</span>
              </div>
              <div class="change-meta">编辑人：{{ item.editor }}</div>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-if="filteredRecentChanges.length === 0" description="当前时间范围暂无变更记录" />
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="760px">
      <el-table v-if="dialogType === 'databases'" :data="databaseDetails" max-height="460">
        <el-table-column prop="name" label="数据库名" min-width="220" />
        <el-table-column prop="type" label="类型" width="140" />
        <el-table-column prop="serverName" label="所属服务器" min-width="220" />
      </el-table>

      <el-table v-else-if="dialogType === 'abnormalTables'" :data="abnormalTables" max-height="460">
        <el-table-column prop="databaseName" label="数据库名" min-width="180" />
        <el-table-column prop="displayName" label="表名" min-width="220" />
        <el-table-column label="库表" min-width="220">
          <template #default="{ row }">{{ row.schemaName }}.{{ row.tableName }}</template>
        </el-table-column>
        <el-table-column prop="severity" label="状态" width="100" />
      </el-table>

      <el-table v-else-if="dialogType === 'abnormalColumns'" :data="abnormalColumns" max-height="460">
        <el-table-column prop="databaseName" label="数据库名" min-width="150" />
        <el-table-column prop="tableDisplayName" label="表名" min-width="180" />
        <el-table-column prop="columnName" label="字段名" min-width="180" />
        <el-table-column prop="dataType" label="类型" width="140" />
        <el-table-column prop="severity" label="状态" width="100" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import {
  Calendar,
  Coin,
  DataBoard,
  Document,
  FolderOpened,
  Tickets,
  WarningFilled
} from '@element-plus/icons-vue'
import { computed, onMounted, ref, watch } from 'vue'
import { api, type AnnotationVersion, type ChangeEvent, type ColumnMetadata, type DashboardSummary, type SourceDatabase, type SourceServer, type TableMetadata } from '../services/api'

type DatabaseDetailRow = SourceDatabase & {
  serverName: string
}

type AbnormalTableRow = TableMetadata & {
  databaseName: string
}

type AbnormalColumnRow = ColumnMetadata & {
  databaseName: string
  tableName: string
  tableDisplayName: string
}

type RecentChangeRow = {
  id: string
  severity: string
  changedAt: string
  databaseName: string
  tableName: string
  columnName?: string
  editor: string
  changeSummary: string
}

const summary = ref<DashboardSummary>({
  databaseCount: 0,
  tableCount: 0,
  columnCount: 0,
  totalRows: 0,
  abnormalTableCount: 0,
  abnormalColumnCount: 0,
  recentChangeCount: 0
})
const anomalies = ref<ChangeEvent[]>([])
const servers = ref<SourceServer[]>([])
const databases = ref<SourceDatabase[]>([])
const tables = ref<TableMetadata[]>([])
const abnormalTables = ref<AbnormalTableRow[]>([])
const abnormalColumns = ref<AbnormalColumnRow[]>([])
const recentChanges = ref<RecentChangeRow[]>([])
const changeKeyword = ref('')
const timeRange = ref<[string, string] | []>([])
const dialogVisible = ref(false)
const dialogType = ref<'databases' | 'abnormalTables' | 'abnormalColumns'>('databases')

const databaseDetails = computed<DatabaseDetailRow[]>(() =>
  databases.value.map((database) => ({
    ...database,
    serverName: servers.value.find((server) => server.id === database.serverId)?.name ?? '-'
  }))
)

const dialogTitle = computed(() => {
  if (dialogType.value === 'databases') return '数据库清单'
  if (dialogType.value === 'abnormalTables') return '异常表清单'
  return '异常字段清单'
})

const activeRange = computed(() => {
  if (timeRange.value.length === 2) {
    return {
      start: new Date(`${timeRange.value[0]}T00:00:00`),
      end: new Date(`${timeRange.value[1]}T23:59:59`)
    }
  }
  const end = new Date()
  const start = new Date()
  start.setDate(end.getDate() - 6)
  start.setHours(0, 0, 0, 0)
  end.setHours(23, 59, 59, 999)
  return { start, end }
})

const filteredRecentChanges = computed(() => {
  const { start, end } = activeRange.value
  const keyword = changeKeyword.value.trim().toLowerCase()
  return recentChanges.value.filter((item) => {
    const changedAt = new Date(item.changedAt)
    const inRange = changedAt >= start && changedAt <= end
    const matchedKeyword =
      !keyword ||
      item.tableName.toLowerCase().includes(keyword) ||
      (item.columnName ?? '').toLowerCase().includes(keyword)
    return inRange && matchedKeyword
  })
})

const summaryCards = computed<Array<{
  key: string
  label: string
  value: string | number
  clickable: boolean
  icon: object
  tone: string
}>>(() => [
  { key: 'databases', label: '数据库数量', value: databases.value.length, clickable: true, icon: DataBoard, tone: 'tone-green' },
  { key: 'tables', label: '表数量', value: summary.value.tableCount, clickable: false, icon: FolderOpened, tone: 'tone-blue' },
  { key: 'columns', label: '字段数量', value: summary.value.columnCount, clickable: false, icon: Tickets, tone: 'tone-purple' },
  { key: 'rows', label: '数据行数', value: summary.value.totalRows.toLocaleString(), clickable: false, icon: Coin, tone: 'tone-amber' },
  { key: 'abnormalTables', label: '异常表数', value: abnormalTables.value.length, clickable: true, icon: WarningFilled, tone: 'tone-red' },
  { key: 'abnormalColumns', label: '异常字段数', value: abnormalColumns.value.length, clickable: true, icon: Document, tone: 'tone-orange' },
  { key: 'recentChanges', label: '变更记录数', value: filteredRecentChanges.value.length, clickable: false, icon: Calendar, tone: 'tone-indigo' }
])

function timelineType(severity: string) {
  if (severity === 'P1') return 'danger'
  if (severity === 'P2') return 'warning'
  return 'primary'
}

function formatTime(value: string) {
  return new Date(value).toLocaleString('zh-CN')
}

function openCardDetail(type: string) {
  if (type !== 'databases' && type !== 'abnormalTables' && type !== 'abnormalColumns') {
    return
  }
  dialogType.value = type
  dialogVisible.value = true
}

async function buildRecentChanges() {
  const rows: RecentChangeRow[] = []
  const columnGroups = await Promise.all(
    tables.value.map(async (table) => ({
      table,
      columns: await api.getTableColumns(table.id)
    }))
  )

  const tableHistories = await Promise.all(
    tables.value.map(async (table) => ({
      table,
      history: await api.getTableHistory(table.id)
    }))
  )

  tableHistories.forEach(({ table, history }) => {
    history.forEach((item: AnnotationVersion) => {
      rows.push({
        id: item.id,
        severity: table.severity,
        changedAt: item.editedAt,
        databaseName: databases.value.find((database) => database.id === table.databaseId)?.name ?? '-',
        tableName: table.displayName,
        editor: item.editor,
        changeSummary: `${item.category}：${item.content}`
      })
    })
  })

  for (const group of columnGroups) {
    const databaseName = databases.value.find((database) => database.id === group.table.databaseId)?.name ?? '-'
    group.columns.forEach((column) => {
      if (column.severity !== 'NORMAL') {
        abnormalColumns.value.push({
          ...column,
          databaseName,
          tableName: group.table.tableName,
          tableDisplayName: group.table.displayName
        })
      }
    })
  }

  const columnHistoryGroups = await Promise.all(
    abnormalColumns.value.concat(
      columnGroups.flatMap((group) =>
        group.columns
          .filter((column) => column.severity === 'NORMAL')
          .map((column) => ({
            ...column,
            databaseName: databases.value.find((database) => database.id === group.table.databaseId)?.name ?? '-',
            tableName: group.table.tableName,
            tableDisplayName: group.table.displayName
          }))
      )
    ).map(async (column) => ({
      column,
      history: await api.getColumnHistory(column.id)
    }))
  )

  columnHistoryGroups.forEach(({ column, history }) => {
    history.forEach((item) => {
      rows.push({
        id: item.id,
        severity: column.severity,
        changedAt: item.editedAt,
        databaseName: column.databaseName,
        tableName: column.tableDisplayName,
        columnName: column.columnName,
        editor: item.editor,
        changeSummary: `${item.category}：${item.content}`
      })
    })
  })

  recentChanges.value = rows.sort((left, right) => new Date(right.changedAt).getTime() - new Date(left.changedAt).getTime())
}

async function refreshAll() {
  abnormalColumns.value = []
  const [summaryData, anomalyData, serverData, databaseData, tableData] = await Promise.all([
    api.getSummary(),
    api.getAnomalies(),
    api.getServers(),
    api.getDatabases(),
    api.getTables(undefined, '')
  ])

  summary.value = summaryData
  anomalies.value = anomalyData
  servers.value = serverData
  databases.value = databaseData
  tables.value = tableData
  abnormalTables.value = tableData
    .filter((table) => table.severity !== 'NORMAL')
    .map((table) => ({
      ...table,
      databaseName: databaseData.find((database) => database.id === table.databaseId)?.name ?? '-'
    }))

  await buildRecentChanges()
}

watch(filteredRecentChanges, (value) => {
  summary.value.recentChangeCount = value.length
})

onMounted(refreshAll)
</script>

<style scoped>
.dashboard-actions {
  display: flex;
  gap: 12px;
  align-items: center;
}

.summary-card-head {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  align-items: flex-start;
}

.summary-card-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.summary-icon-badge {
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border-radius: 14px;
  border: 1px solid transparent;
  font-size: 20px;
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

.tone-amber {
  color: #d97706;
  background: linear-gradient(135deg, rgba(253, 230, 138, 0.5), rgba(255, 255, 255, 0.96));
  border-color: rgba(251, 191, 36, 0.38);
}

.tone-red {
  color: #dc2626;
  background: linear-gradient(135deg, rgba(254, 202, 202, 0.52), rgba(255, 255, 255, 0.96));
  border-color: rgba(248, 113, 113, 0.38);
}

.tone-orange {
  color: #ea580c;
  background: linear-gradient(135deg, rgba(254, 215, 170, 0.52), rgba(255, 255, 255, 0.96));
  border-color: rgba(251, 146, 60, 0.38);
}

.tone-indigo {
  color: #4f46e5;
  background: linear-gradient(135deg, rgba(199, 210, 254, 0.52), rgba(255, 255, 255, 0.96));
  border-color: rgba(129, 140, 248, 0.38);
}

.changes-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.changes-tools {
  display: flex;
  align-items: center;
  gap: 12px;
}

.changes-filter-tip {
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
}

.change-search {
  width: 220px;
}

.change-range {
  width: 300px;
}

.recent-change-list {
  max-height: 380px;
  overflow: auto;
}

.change-title {
  font-weight: 700;
  color: #0f172a;
}

.change-meta {
  margin-top: 6px;
  color: #64748b;
  font-size: 12px;
}

:deep(.dashboard-panel-row > .el-col) {
  display: flex;
}

:deep(.dashboard-panel-row .section-card) {
  width: 100%;
  min-height: 520px;
}
</style>
