<template>
  <div>
    <div class="page-header">
      <div>
        <div class="page-title">通知订阅</div>
        <div class="page-subtitle">配置异常邮件规则、订阅范围，并查看发送记录。</div>
      </div>
      <div style="display: flex; gap: 12px">
        <el-input v-model="testEmail" placeholder="测试邮箱" style="width: 240px" />
        <el-button type="primary" @click="sendTestEmail">发送测试邮件</el-button>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :span="10">
        <el-card class="section-card" style="margin-bottom: 16px">
          <template #header>告警规则</template>
          <el-form label-position="top">
            <el-form-item label="启用告警">
              <el-switch v-model="rule.enabled" />
            </el-form-item>
            <el-form-item label="实时发送等级">
              <el-checkbox-group v-model="rule.realtimeSeverities">
                <el-checkbox label="P1" />
                <el-checkbox label="P2" />
                <el-checkbox label="P3" />
              </el-checkbox-group>
            </el-form-item>
            <el-form-item label="汇总窗口（小时）">
              <el-input-number v-model="rule.digestWindowHours" :min="1" :max="24" />
            </el-form-item>
            <el-form-item label="恢复通知">
              <el-switch v-model="rule.recoveryNoticeEnabled" />
            </el-form-item>
            <el-button type="primary" @click="saveRule">保存规则</el-button>
          </el-form>
        </el-card>

        <el-card class="section-card">
          <template #header>订阅管理</template>
          <el-form label-position="top">
            <el-form-item label="订阅范围">
              <el-select v-model="subscriptionForm.scopeType">
                <el-option label="数据表" value="TABLE" />
                <el-option label="数据库" value="DATABASE" />
                <el-option label="主题" value="THEME" />
              </el-select>
            </el-form-item>
            <el-form-item label="订阅对象">
              <el-select
                v-model="subscriptionForm.scopeId"
                filterable
                clearable
                placeholder="请选择订阅对象"
                :disabled="!scopeOptions.length"
              >
                <el-option
                  v-for="option in scopeOptions"
                  :key="option.value"
                  :label="option.label"
                  :value="option.value"
                >
                  <div class="scope-option">
                    <span>{{ option.label }}</span>
                    <small v-if="option.description">{{ option.description }}</small>
                  </div>
                </el-option>
              </el-select>
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="subscriptionForm.email" />
            </el-form-item>
            <el-button type="primary" @click="addSubscription">新增订阅</el-button>
          </el-form>
          <el-table :data="subscriptions" style="margin-top: 16px" height="240">
            <el-table-column prop="scopeType" label="范围" width="100" />
            <el-table-column label="对象" min-width="200">
              <template #default="{ row }">
                <div class="scope-option">
                  <span>{{ getScopeLabel(row) }}</span>
                  <small>{{ row.scopeId }}</small>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="email" label="邮箱" />
          </el-table>
        </el-card>
      </el-col>

      <el-col :span="14">
        <el-card class="section-card">
          <template #header>邮件发送记录</template>
          <el-table :data="messages" height="720">
            <el-table-column prop="severity" label="等级" width="90" />
            <el-table-column prop="deliveryType" label="发送方式" width="110" />
            <el-table-column prop="subject" label="标题" min-width="220" />
            <el-table-column label="收件人" min-width="220">
              <template #default="{ row }">{{ row.recipients.join(', ') }}</template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="100" />
            <el-table-column prop="deliveredAt" label="发送时间" width="180" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  api,
  type NotificationMessage,
  type NotificationRule,
  type NotificationSubscription,
  type SourceDatabase,
  type TableMetadata
} from '../services/api'
import {
  buildSubscriptionScopeOptions,
  resolveSubscriptionScopeLabel,
  type SubscriptionScopeType
} from './notification-subscription-options'

const rule = ref<NotificationRule>({
  id: '',
  enabled: true,
  realtimeSeverities: [],
  digestWindowHours: 4,
  recoveryNoticeEnabled: true
})
const subscriptions = ref<NotificationSubscription[]>([])
const messages = ref<NotificationMessage[]>([])
const tables = ref<TableMetadata[]>([])
const databases = ref<SourceDatabase[]>([])
const testEmail = ref('admin@datalineage.local')
const subscriptionForm = reactive({
  scopeType: 'TABLE' as SubscriptionScopeType,
  scopeId: '',
  email: ''
})

const scopeOptions = computed(() =>
  buildSubscriptionScopeOptions(subscriptionForm.scopeType, tables.value, databases.value)
)

async function loadAll() {
  const [ruleData, subscriptionData, messageData, tableData, databaseData] = await Promise.all([
    api.getNotificationRule(),
    api.getSubscriptions(),
    api.getMessages(),
    api.getTables(undefined, ''),
    api.getDatabases(undefined)
  ])
  rule.value = ruleData
  subscriptions.value = subscriptionData
  messages.value = messageData
  tables.value = tableData
  databases.value = databaseData
}

async function saveRule() {
  rule.value = await api.updateNotificationRule(rule.value)
  ElMessage.success('通知规则已保存')
}

async function addSubscription() {
  if (!subscriptionForm.scopeId || !subscriptionForm.email) return
  await api.addSubscription(subscriptionForm)
  ElMessage.success('订阅已新增')
  subscriptionForm.scopeId = ''
  subscriptionForm.email = ''
  await loadAll()
}

async function sendTestEmail() {
  await api.sendTestEmail(testEmail.value)
  ElMessage.success('测试邮件已触发')
  await loadAll()
}

function getScopeLabel(subscription: NotificationSubscription) {
  return resolveSubscriptionScopeLabel(
    subscription.scopeType as SubscriptionScopeType,
    subscription.scopeId,
    tables.value,
    databases.value
  )
}

watch(
  () => subscriptionForm.scopeType,
  () => {
    subscriptionForm.scopeId = ''
  }
)

onMounted(loadAll)
</script>

<style scoped>
.scope-option {
  display: grid;
  gap: 2px;
}

.scope-option span {
  color: #0f172a;
}

.scope-option small {
  color: #64748b;
  font-size: 12px;
}
</style>
