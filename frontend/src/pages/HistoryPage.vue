<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">历史记录</div>
        <div class="page-subtitle">查看表和字段描述、主题、来源系统、指标说明的版本变更。</div>
      </div>
      <el-button @click="loadData">刷新</el-button>
    </div>

    <el-card class="section-card" style="margin-bottom: 16px">
      <el-form inline>
        <el-form-item label="表">
          <el-select v-model="selectedTableId" style="width: 320px" @change="loadHistory">
            <el-option v-for="table in tables" :key="table.id" :label="table.displayName" :value="table.id" />
          </el-select>
        </el-form-item>
      </el-form>
    </el-card>

    <el-row :gutter="16">
      <el-col :span="12">
        <el-card class="section-card">
          <template #header>表历史</template>
          <el-timeline>
            <el-timeline-item v-for="item in tableHistory" :key="item.id" :timestamp="formatTime(item.editedAt)">
              <div style="font-weight: 600">{{ item.category }}</div>
              <div>{{ item.content }}</div>
              <div style="color: #64748b">{{ item.editor }}</div>
            </el-timeline-item>
          </el-timeline>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card class="section-card">
          <template #header>字段历史</template>
          <el-table :data="columnHistoryRows" height="620">
            <el-table-column prop="columnName" label="字段" width="160" />
            <el-table-column prop="category" label="类别" width="120" />
            <el-table-column prop="content" label="内容" min-width="220" />
            <el-table-column prop="editor" label="编辑人" width="120" />
            <el-table-column prop="editedAt" label="时间" width="180" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api, type AnnotationVersion, type ColumnMetadata, type TableMetadata } from '../services/api'

const tables = ref<TableMetadata[]>([])
const columns = ref<ColumnMetadata[]>([])
const selectedTableId = ref('')
const tableHistory = ref<AnnotationVersion[]>([])
const columnHistoryRows = ref<Array<AnnotationVersion & { columnName: string }>>([])

function formatTime(value: string) {
  return new Date(value).toLocaleString('zh-CN')
}

async function loadData() {
  tables.value = await api.getTables(undefined, '')
  selectedTableId.value = tables.value[0]?.id ?? ''
  await loadHistory()
}

async function loadHistory() {
  if (!selectedTableId.value) return
  tableHistory.value = await api.getTableHistory(selectedTableId.value)
  columns.value = await api.getTableColumns(selectedTableId.value)
  const histories = await Promise.all(columns.value.map((column) => api.getColumnHistory(column.id)))
  columnHistoryRows.value = histories.flatMap((items, index) =>
    items.map((item) => ({
      ...item,
      columnName: columns.value[index].columnName,
      editedAt: formatTime(item.editedAt)
    }))
  )
}

onMounted(loadData)
</script>
