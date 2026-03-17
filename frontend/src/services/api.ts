import axios from 'axios'

export interface DashboardSummary {
  databaseCount: number
  tableCount: number
  columnCount: number
  totalRows: number
  abnormalTableCount: number
  abnormalColumnCount: number
  recentChangeCount: number
}

export interface SourceServer {
  id: string
  name: string
  host: string
  environment: string
}

export interface SourceDatabase {
  id: string
  serverId: string
  name: string
  type: string
}

export interface MetricDefinition {
  id: string
  name: string
  definition: string
  editor: string
  editedAt: string
  remark: string
}

export interface TableMetadata {
  id: string
  serverId: string
  databaseId: string
  schemaName: string
  tableName: string
  displayName: string
  objectType: string
  description: string
  theme: string
  businessSystem: string
  refreshFrequency: string
  lastStatus: string
  lastUpdated: string
  rowCount: number
  severity: string
  changed: boolean
  ownerEmails: string[]
  metrics: MetricDefinition[]
}

export interface ColumnMetadata {
  id: string
  tableId: string
  columnName: string
  dataType: string
  nullable: boolean
  description: string
  severity: string
  changed: boolean
}

export interface AnnotationVersion {
  id: string
  targetType: string
  targetId: string
  category: string
  content: string
  editor: string
  editedAt: string
}

export interface TableDetailResponse {
  table: TableMetadata
  columns: ColumnMetadata[]
  history: AnnotationVersion[]
}

export interface ChangeEvent {
  id: string
  severity: string
  type: string
  title: string
  description: string
  occurredAt: string
  status: string
  impactedTableIds: string[]
  impactedColumnIds: string[]
}

export interface JobDefinition {
  id: string
  name: string
  schedulerType: string
  projectName: string
  schedule: string
  lastRunAt: string
  lastRunStatus: string
  rawSql: string
}

export interface TableLineageEdge {
  id: string
  sourceTableId: string
  targetTableId: string
  jobId: string
  logicSummary: string
  frequency: string
  lastRunAt: string
  lastRunStatus: string
}

export interface LineageLogicResponse {
  table: TableMetadata
  jobs: JobDefinition[]
  edges: TableLineageEdge[]
}

export interface GraphNode {
  id: string
  label: string
  type: string
  severity: string
  changed: boolean
  selected: boolean
  subtitle: string
  kind?: string
  status?: string
  timestamp?: string
  parentId?: string
  details?: string[]
}

export interface GraphEdge {
  id: string
  source: string
  target: string
  label: string
  type: string
  status: string
}

export interface GraphResponse {
  nodes: GraphNode[]
  edges: GraphEdge[]
}

export interface NotificationRule {
  id: string
  enabled: boolean
  realtimeSeverities: string[]
  digestWindowHours: number
  recoveryNoticeEnabled: boolean
}

export interface NotificationSubscription {
  id: string
  scopeType: string
  scopeId: string
  email: string
}

export interface NotificationMessage {
  id: string
  eventId: string
  severity: string
  deliveryType: string
  subject: string
  recipients: string[]
  content: string
  status: string
  createdAt: string
  deliveredAt: string
}

const http = axios.create({
  baseURL: '/api',
  headers: {
    'X-User-Name': 'product.owner'
  }
})

export const api = {
  getSummary: () => http.get<DashboardSummary>('/dashboard/summary').then((r) => r.data),
  getAnomalies: () => http.get<ChangeEvent[]>('/dashboard/anomalies').then((r) => r.data),
  getRecentChanges: () => http.get<ChangeEvent[]>('/dashboard/recent-changes').then((r) => r.data),
  getServers: () => http.get<SourceServer[]>('/catalog/servers').then((r) => r.data),
  getDatabases: (serverId?: string) => http.get<SourceDatabase[]>('/catalog/databases', { params: { serverId } }).then((r) => r.data),
  getTables: (databaseId?: string, keyword?: string) => http.get<TableMetadata[]>('/catalog/tables', { params: { databaseId, keyword } }).then((r) => r.data),
  getTableDetail: (tableId: string) => http.get<TableDetailResponse>(`/catalog/tables/${tableId}`).then((r) => r.data),
  getTableColumns: (tableId: string) => http.get<ColumnMetadata[]>(`/catalog/tables/${tableId}/columns`).then((r) => r.data),
  getTableGraph: (tableIds: string[], depth: number) => http.post<GraphResponse>('/lineage/graph/table', { tableIds, depth }).then((r) => r.data),
  getColumnGraph: (tableIds: string[], depth: number) => http.post<GraphResponse>('/lineage/graph/column', { tableIds, depth }).then((r) => r.data),
  getLineageLogic: (tableId: string) => http.get<LineageLogicResponse>(`/lineage/table/${tableId}/logic`).then((r) => r.data),
  getChangeEvents: () => http.get<ChangeEvent[]>('/impact/change-events').then((r) => r.data),
  getTableHistory: (tableId: string) => http.get<AnnotationVersion[]>(`/history/table/${tableId}`).then((r) => r.data),
  getColumnHistory: (columnId: string) => http.get<AnnotationVersion[]>(`/history/column/${columnId}`).then((r) => r.data),
  updateTableDescription: (tableId: string, content: string) => http.put<TableMetadata>(`/metadata/tables/${tableId}/description`, { content }).then((r) => r.data),
  updateColumnDescription: (columnId: string, content: string) => http.put<ColumnMetadata>(`/metadata/columns/${columnId}/description`, { content }).then((r) => r.data),
  updateMetric: (tableId: string, payload: { name: string; definition: string; remark: string }) => http.put<TableMetadata>(`/metadata/tables/${tableId}/metrics`, payload).then((r) => r.data),
  updateTheme: (tableId: string, theme: string) => http.put<TableMetadata>(`/metadata/tables/${tableId}/theme`, { theme }).then((r) => r.data),
  updateBusinessSystem: (tableId: string, businessSystem: string) => http.put<TableMetadata>(`/metadata/tables/${tableId}/business-system`, { businessSystem }).then((r) => r.data),
  getNotificationRule: () => http.get<NotificationRule>('/notifications/rules').then((r) => r.data),
  updateNotificationRule: (payload: NotificationRule) => http.put<NotificationRule>('/notifications/rules', payload).then((r) => r.data),
  getSubscriptions: () => http.get<NotificationSubscription[]>('/notifications/subscriptions').then((r) => r.data),
  addSubscription: (payload: { scopeType: string; scopeId: string; email: string }) => http.post<NotificationSubscription>('/notifications/subscriptions', payload).then((r) => r.data),
  getMessages: () => http.get<NotificationMessage[]>('/notifications/messages').then((r) => r.data),
  sendTestEmail: (email: string) => http.post<NotificationMessage>('/notifications/test-email', { email }).then((r) => r.data),
  testSqlServer: (payload: Record<string, unknown>) => http.post('/sources/sqlserver/test', payload).then((r) => r.data),
  createSqlServer: (payload: Record<string, unknown>) => http.post('/sources/sqlserver', payload).then((r) => r.data),
  createScheduler: (payload: Record<string, unknown>) => http.post('/sources/dolphinscheduler', payload).then((r) => r.data),
  fullHarvest: (sourceId: string) => http.post('/harvest/full', { sourceId }).then((r) => r.data),
  incrementalHarvest: (sourceId: string) => http.post('/harvest/incremental', { sourceId }).then((r) => r.data)
}
