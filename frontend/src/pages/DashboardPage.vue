<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">资产管理</div>
        <div class="page-subtitle">展示 SQL Server 资产总览、异常与最近变更。</div>
      </div>
      <el-button type="primary" @click="refreshAll">刷新首页</el-button>
    </div>

    <div class="summary-grid">
      <div v-for="item in summaryCards" :key="item.label" class="summary-card">
        <div class="label">{{ item.label }}</div>
        <div class="value">{{ item.value }}</div>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :span="12">
        <el-card class="section-card">
          <template #header>异常提醒</template>
          <el-table :data="anomalies" height="380">
            <el-table-column prop="severity" label="等级" width="90" />
            <el-table-column prop="title" label="标题" />
            <el-table-column prop="status" label="状态" width="90" />
            <el-table-column prop="occurredAt" label="发生时间" width="180" />
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card class="section-card">
          <template #header>最近变更</template>
          <el-timeline>
            <el-timeline-item
              v-for="item in recentChanges"
              :key="item.id"
              :timestamp="formatTime(item.occurredAt)"
              :type="timelineType(item.severity)"
            >
              <div style="font-weight: 600">{{ item.title }}</div>
              <div style="color: #64748b">{{ item.description }}</div>
            </el-timeline-item>
          </el-timeline>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api, type ChangeEvent, type DashboardSummary } from '../services/api'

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
const recentChanges = ref<ChangeEvent[]>([])

const summaryCards = computed(() => [
  { label: '数据库数量', value: summary.value.databaseCount },
  { label: '表数量', value: summary.value.tableCount },
  { label: '字段数量', value: summary.value.columnCount },
  { label: '数据行数', value: summary.value.totalRows.toLocaleString() },
  { label: '异常表数', value: summary.value.abnormalTableCount },
  { label: '异常字段数', value: summary.value.abnormalColumnCount },
  { label: '近 7 日变更', value: summary.value.recentChangeCount }
])

function timelineType(severity: string) {
  if (severity === 'P1') return 'danger'
  if (severity === 'P2') return 'warning'
  return 'primary'
}

function formatTime(value: string) {
  return new Date(value).toLocaleString('zh-CN')
}

async function refreshAll() {
  const [summaryData, anomalyData, changes] = await Promise.all([
    api.getSummary(),
    api.getAnomalies(),
    api.getRecentChanges()
  ])
  summary.value = summaryData
  anomalies.value = anomalyData
  recentChanges.value = changes
}

onMounted(refreshAll)
</script>
