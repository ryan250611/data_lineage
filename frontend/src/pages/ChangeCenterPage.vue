<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">变更中心</div>
        <div class="page-subtitle">统一查看结构变更、任务失败、陈旧数据与影响范围。</div>
      </div>
      <el-button @click="loadEvents">刷新</el-button>
    </div>

    <el-card class="section-card">
      <el-table :data="events" height="700">
        <el-table-column prop="severity" label="等级" width="90">
          <template #default="{ row }">
            <el-tag :type="tagType(row.severity)">{{ row.severity }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="type" label="类型" width="150" />
        <el-table-column prop="title" label="标题" min-width="220" />
        <el-table-column prop="description" label="说明" min-width="280" />
        <el-table-column label="影响表" width="120">
          <template #default="{ row }">
            <el-button link type="primary" @click="openImpactTables(row)">
              {{ row.impactedTableIds.length }}
            </el-button>
          </template>
        </el-table-column>
        <el-table-column label="影响字段" width="120">
          <template #default="{ row }">
            <el-button link type="primary" @click="openImpactColumns(row)">
              {{ row.impactedColumnIds.length }}
            </el-button>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" />
        <el-table-column label="发生时间" width="180">
          <template #default="{ row }">{{ formatTime(row.occurredAt) }}</template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="impactTableDialogVisible" title="受影响表清单" width="720px">
      <el-table :data="impactTables" max-height="420">
        <el-table-column prop="displayName" label="表名" min-width="200" />
        <el-table-column label="库表" min-width="220">
          <template #default="{ row }">{{ row.schemaName }}.{{ row.tableName }}</template>
        </el-table-column>
        <el-table-column prop="refreshFrequency" label="频率" width="110" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button link type="primary" @click="goToLineage(row.id)">查看血缘</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="impactColumnDialogVisible" title="受影响字段清单" width="820px">
      <el-table :data="impactColumns" max-height="420">
        <el-table-column prop="tableDisplayName" label="所属表" min-width="180" />
        <el-table-column prop="columnName" label="字段" min-width="180" />
        <el-table-column prop="dataType" label="类型" width="140" />
        <el-table-column prop="description" label="说明" min-width="200" />
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" @click="goToColumnLineage(row.tableId, row.id)">查看字段血缘</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api, type ChangeEvent, type ColumnMetadata, type TableMetadata } from '../services/api'

type ImpactColumnRow = ColumnMetadata & {
  tableDisplayName: string
}

const router = useRouter()
const events = ref<ChangeEvent[]>([])
const allTables = ref<TableMetadata[]>([])
const columnMap = ref<Record<string, ImpactColumnRow>>({})
const impactTables = ref<TableMetadata[]>([])
const impactColumns = ref<ImpactColumnRow[]>([])
const impactTableDialogVisible = ref(false)
const impactColumnDialogVisible = ref(false)

function tagType(severity: string) {
  if (severity === 'P1') return 'danger'
  if (severity === 'P2') return 'warning'
  if (severity === 'P3') return ''
  return 'info'
}

function formatTime(value: string) {
  return new Date(value).toLocaleString('zh-CN')
}

async function ensureAssetsLoaded() {
  if (allTables.value.length > 0) return
  allTables.value = await api.getTables(undefined, '')
  const columnsGroup = await Promise.all(
    allTables.value.map(async (table) => ({
      table,
      columns: await api.getTableColumns(table.id)
    }))
  )
  const nextMap: Record<string, ImpactColumnRow> = {}
  columnsGroup.forEach(({ table, columns }) => {
    columns.forEach((column) => {
      nextMap[column.id] = {
        ...column,
        tableDisplayName: table.displayName
      }
    })
  })
  columnMap.value = nextMap
}

async function loadEvents() {
  await ensureAssetsLoaded()
  events.value = await api.getChangeEvents()
}

function openImpactTables(row: ChangeEvent) {
  impactTables.value = row.impactedTableIds
    .map((id) => allTables.value.find((table) => table.id === id))
    .filter((table): table is TableMetadata => Boolean(table))
  impactTableDialogVisible.value = true
}

function openImpactColumns(row: ChangeEvent) {
  impactColumns.value = row.impactedColumnIds
    .map((id) => columnMap.value[id])
    .filter((column): column is ImpactColumnRow => Boolean(column))
  impactColumnDialogVisible.value = true
}

function goToLineage(tableId: string) {
  impactTableDialogVisible.value = false
  router.push({
    path: '/lineage',
    query: { tableId, mode: 'table' }
  })
}

function goToColumnLineage(tableId: string, columnId: string) {
  impactColumnDialogVisible.value = false
  router.push({
    path: '/lineage',
    query: { tableId, columnId, mode: 'column' }
  })
}

onMounted(loadEvents)
</script>
