<template>
  <el-dialog
    :model-value="modelValue"
    :fullscreen="isFullscreen"
    width="min(1200px, calc(100vw - 48px))"
    top="3vh"
    append-to-body
    class="lineage-detail-dialog"
    @close="closeDialog"
  >
    <template #header>
      <div class="dialog-header">
        <div>
          <div class="dialog-title">{{ detail.table.displayName || '表详情' }}</div>
          <div class="dialog-subtitle">{{ detail.table.schemaName }}.{{ detail.table.tableName }}</div>
        </div>
        <div class="dialog-actions">
          <el-tag :type="tagType(detail.table.severity)" effect="dark">{{ detail.table.severity || 'NORMAL' }}</el-tag>
          <el-button circle @click="toggleFullscreen">
            <el-icon>
              <component :is="isFullscreen ? ScaleToOriginal : FullScreen" />
            </el-icon>
          </el-button>
          <el-button circle @click="closeDialog">
            <el-icon><Close /></el-icon>
          </el-button>
        </div>
      </div>
    </template>

    <div class="dialog-body">
      <div class="meta-summary">
        <div class="meta-item">
          <span>刷新频率</span>
          <strong>{{ detail.table.refreshFrequency || '-' }}</strong>
        </div>
        <div class="meta-item">
          <span>最近状态</span>
          <strong>{{ detail.table.lastStatus || '-' }}</strong>
        </div>
        <div class="meta-item">
          <span>主题分类</span>
          <strong>{{ detail.table.theme || '-' }}</strong>
        </div>
        <div class="meta-item">
          <span>来源系统</span>
          <strong>{{ detail.table.businessSystem || '-' }}</strong>
        </div>
      </div>

      <el-tabs v-model="activeTab" class="detail-tabs">
        <el-tab-pane label="表信息" name="overview">
          <div class="detail-grid">
            <section class="detail-section">
              <div class="section-head">
                <h4>表描述</h4>
                <el-button type="primary" @click="emit('save-description', descriptionDraft)">保存表描述</el-button>
              </div>
              <el-input v-model="descriptionDraft" type="textarea" :rows="5" />
            </section>

            <section class="detail-section two-col">
              <div>
                <div class="section-head">
                  <h4>主题分类</h4>
                </div>
                <el-input v-model="themeDraft" />
                <div class="section-actions">
                  <el-button type="primary" @click="emit('save-theme', themeDraft)">保存主题</el-button>
                </div>
              </div>

              <div>
                <div class="section-head">
                  <h4>来源业务系统</h4>
                </div>
                <el-input v-model="businessDraft" />
                <div class="section-actions">
                  <el-button type="primary" @click="emit('save-business-system', businessDraft)">保存来源系统</el-button>
                </div>
              </div>
            </section>
          </div>
        </el-tab-pane>

        <el-tab-pane label="字段解释" name="columns">
          <el-table
            :data="detail.columns"
            row-key="id"
            max-height="560"
            :row-class-name="columnRowClassName"
          >
            <el-table-column prop="columnName" label="字段名" min-width="180" />
            <el-table-column prop="dataType" label="类型" width="150" />
            <el-table-column label="可空" width="90">
              <template #default="{ row }">{{ row.nullable ? '是' : '否' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="110">
              <template #default="{ row }">
                <el-tag size="small" :type="tagType(row.severity)">{{ row.severity }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="字段解释" min-width="320">
              <template #default="{ row }">
                <el-input
                  v-model="columnDrafts[row.id]"
                  type="textarea"
                  :rows="2"
                  resize="none"
                />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button size="small" @click="emit('save-column', { columnId: row.id, content: columnDrafts[row.id] })">
                  保存
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane :label="`指标标记 (${(detail.table.metrics || []).length})`" name="metrics">
          <div class="detail-grid">
            <section class="detail-section">
              <div class="section-head">
                <h4>新增指标</h4>
                <el-button type="primary" @click="saveMetric">新增指标</el-button>
              </div>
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
              </el-form>
            </section>

            <section class="detail-section">
              <div class="section-head">
                <h4>已维护指标</h4>
              </div>
              <div class="metric-list">
                <div v-for="metric in detail.table.metrics || []" :key="metric.id" class="metric-card">
                  <div class="metric-name">{{ metric.name }}</div>
                  <div class="metric-definition">{{ metric.definition }}</div>
                  <div class="metric-meta">{{ metric.editor }} · {{ formatTime(metric.editedAt) }}</div>
                  <div v-if="metric.remark" class="metric-remark">{{ metric.remark }}</div>
                </div>
              </div>
            </section>
          </div>
        </el-tab-pane>

        <el-tab-pane label="清洗逻辑" name="logic">
          <div class="logic-layout">
            <section class="detail-section">
              <div class="section-head">
                <h4>血缘边逻辑</h4>
              </div>
              <div class="logic-list">
                <div v-for="edge in logic.edges" :key="edge.id" class="logic-card">
                  <div class="logic-title">{{ edge.logicSummary }}</div>
                  <div class="logic-meta">{{ edge.frequency }} · {{ edge.lastRunStatus }} · {{ formatTime(edge.lastRunAt) }}</div>
                </div>
              </div>
            </section>

            <section class="detail-section">
              <div class="section-head">
                <h4>关联任务与 SQL</h4>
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
            </section>
          </div>
        </el-tab-pane>

        <el-tab-pane label="历史记录" name="history">
          <el-timeline>
            <el-timeline-item
              v-for="item in detail.history"
              :key="item.id"
              :timestamp="formatTime(item.editedAt)"
            >
              <div class="history-title">{{ item.category }}</div>
              <div>{{ item.content }}</div>
              <div class="history-editor">{{ item.editor }}</div>
            </el-timeline-item>
          </el-timeline>
        </el-tab-pane>
      </el-tabs>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { Close, FullScreen, ScaleToOriginal } from '@element-plus/icons-vue'
import { reactive, ref, watch } from 'vue'
import type { LineageLogicResponse, TableDetailResponse } from '../services/api'

const props = defineProps<{
  modelValue: boolean
  detail: TableDetailResponse
  logic: LineageLogicResponse
  highlightColumnId: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'save-description', content: string): void
  (e: 'save-theme', theme: string): void
  (e: 'save-business-system', businessSystem: string): void
  (e: 'save-metric', payload: { name: string; definition: string; remark: string }): void
  (e: 'save-column', payload: { columnId: string; content: string }): void
}>()

const isFullscreen = ref(false)
const activeTab = ref('columns')
const descriptionDraft = ref('')
const themeDraft = ref('')
const businessDraft = ref('')
const columnDrafts = reactive<Record<string, string>>({})
const metricForm = reactive({
  name: '',
  definition: '',
  remark: ''
})

watch(
  () => props.detail,
  (detail) => {
    activeTab.value = 'columns'
    descriptionDraft.value = detail.table?.description || ''
    themeDraft.value = detail.table?.theme || ''
    businessDraft.value = detail.table?.businessSystem || ''
    Object.keys(columnDrafts).forEach((key) => delete columnDrafts[key])
    detail.columns.forEach((column) => {
      columnDrafts[column.id] = column.description
    })
  },
  { immediate: true, deep: true }
)

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      activeTab.value = 'columns'
    }
  }
)

function closeDialog() {
  isFullscreen.value = false
  emit('update:modelValue', false)
}

function toggleFullscreen() {
  isFullscreen.value = !isFullscreen.value
}

function tagType(severity: string) {
  if (severity === 'P1') return 'danger'
  if (severity === 'P2') return 'warning'
  if (severity === 'P3') return ''
  return 'success'
}

function formatTime(value?: string) {
  return value ? new Date(value).toLocaleString('zh-CN') : '-'
}

function saveMetric() {
  if (!metricForm.name || !metricForm.definition) return
  emit('save-metric', {
    name: metricForm.name,
    definition: metricForm.definition,
    remark: metricForm.remark
  })
  metricForm.name = ''
  metricForm.definition = ''
  metricForm.remark = ''
}

function columnRowClassName({ row }: { row: { id: string } }) {
  return row.id === props.highlightColumnId ? 'highlighted-column-row' : ''
}
</script>

<style scoped>
.dialog-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.dialog-title {
  font-size: 20px;
  font-weight: 700;
  color: #0f172a;
}

.dialog-subtitle {
  margin-top: 4px;
  color: #64748b;
  font-size: 13px;
}

.dialog-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.dialog-body {
  display: grid;
  gap: 18px;
}

.meta-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.meta-item {
  padding: 14px 16px;
  border-radius: 18px;
  background: linear-gradient(180deg, #f8fbff, #f4f7fb);
  border: 1px solid #e2e8f0;
}

.meta-item span {
  display: block;
  margin-bottom: 8px;
  color: #64748b;
  font-size: 12px;
}

.meta-item strong {
  color: #0f172a;
  font-size: 16px;
}

.detail-grid,
.logic-layout {
  display: grid;
  gap: 16px;
}

.detail-grid {
  grid-template-columns: 1.05fr 0.95fr;
}

.logic-layout {
  grid-template-columns: 0.92fr 1.08fr;
}

.detail-section {
  padding: 18px;
  border-radius: 20px;
  border: 1px solid #e2e8f0;
  background: linear-gradient(180deg, rgba(248, 250, 252, 0.9), rgba(255, 255, 255, 0.98));
}

.detail-section.two-col {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.section-head h4 {
  margin: 0;
  font-size: 16px;
  color: #0f172a;
}

.section-actions {
  margin-top: 12px;
}

.metric-list,
.logic-list,
.job-list {
  display: grid;
  gap: 12px;
}

.metric-card,
.logic-card,
.job-card {
  padding: 14px 16px;
  border-radius: 16px;
  border: 1px solid #e2e8f0;
  background: #ffffff;
}

.metric-name,
.logic-title,
.job-name,
.history-title {
  font-weight: 700;
  color: #0f172a;
}

.metric-definition,
.metric-remark {
  margin-top: 8px;
  color: #334155;
  line-height: 1.6;
}

.metric-meta,
.logic-meta,
.job-meta,
.history-editor {
  margin-top: 8px;
  color: #64748b;
  font-size: 12px;
}

.job-card-header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
  margin-bottom: 8px;
}

:deep(.highlighted-column-row) {
  --el-table-tr-bg-color: rgba(59, 130, 246, 0.08);
}

@media (max-width: 1100px) {
  .meta-summary,
  .detail-grid,
  .logic-layout,
  .detail-section.two-col {
    grid-template-columns: 1fr;
  }
}
</style>
