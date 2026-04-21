package com.example.lineage;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import javax.annotation.PostConstruct;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class LineageStore {

    private final NotificationService notificationService;

    private final Map<String, SourceServer> servers = new LinkedHashMap<String, SourceServer>();
    private final Map<String, SourceDatabase> databases = new LinkedHashMap<String, SourceDatabase>();
    private final Map<String, TableMetadata> tables = new LinkedHashMap<String, TableMetadata>();
    private final Map<String, ColumnMetadata> columns = new LinkedHashMap<String, ColumnMetadata>();
    private final Map<String, JobDefinition> jobs = new LinkedHashMap<String, JobDefinition>();
    private final Map<String, TableLineageEdge> tableEdges = new LinkedHashMap<String, TableLineageEdge>();
    private final Map<String, ColumnLineageEdge> columnEdges = new LinkedHashMap<String, ColumnLineageEdge>();
    private final Map<String, ChangeEvent> changeEvents = new LinkedHashMap<String, ChangeEvent>();
    private final Map<String, List<AnnotationVersion>> annotations = new ConcurrentHashMap<String, List<AnnotationVersion>>();
    private final Map<String, NotificationSubscription> subscriptions = new LinkedHashMap<String, NotificationSubscription>();
    private final Map<String, NotificationMessage> notificationMessages = new LinkedHashMap<String, NotificationMessage>();
    private final Map<String, SourceConfig> sourceConfigs = new LinkedHashMap<String, SourceConfig>();
    private final NotificationRule notificationRule = new NotificationRule();
    private final Deque<ChangeEvent> digestQueue = new ArrayDeque<ChangeEvent>();

    public LineageStore(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostConstruct
    public void init() {
        notificationService.attachStore(this);
        seedDemoData();
    }

    public List<SourceServer> listServers() {
        return new ArrayList<SourceServer>(servers.values());
    }

    public List<SourceDatabase> listDatabases(String serverId) {
        return databases.values().stream()
            .filter(database -> !StringUtils.hasText(serverId) || serverId.equals(database.serverId))
            .collect(Collectors.toList());
    }

    public List<TableMetadata> listTables(String databaseId, String keyword) {
        return tables.values().stream()
            .filter(table -> !StringUtils.hasText(databaseId) || databaseId.equals(table.databaseId))
            .filter(table -> !StringUtils.hasText(keyword)
                || table.tableName.toLowerCase().contains(keyword.toLowerCase())
                || table.displayName.toLowerCase().contains(keyword.toLowerCase()))
            .sorted(Comparator.comparing(table -> table.displayName))
            .collect(Collectors.toList());
    }

    public TableDetailResponse getTableDetail(String tableId) {
        TableDetailResponse response = new TableDetailResponse();
        response.table = tables.get(tableId);
        response.columns = getColumns(tableId);
        response.history = getHistory(tableId);
        return response;
    }

    public List<ColumnMetadata> getColumns(String tableId) {
        return columns.values().stream()
            .filter(column -> tableId.equals(column.tableId))
            .collect(Collectors.toList());
    }

    public GraphResponse buildTableGraph(GraphRequest request) {
        Set<String> selectedTableIds = new LinkedHashSet<String>(request.tableIds);
        int depth = request.depth == null ? 2 : request.depth.intValue();
        Set<String> closure = new LinkedHashSet<String>(selectedTableIds);
        Set<String> frontier = new LinkedHashSet<String>(selectedTableIds);

        for (int level = 0; level < depth; level++) {
            Set<String> next = new LinkedHashSet<String>();
            for (TableLineageEdge edge : tableEdges.values()) {
                if (frontier.contains(edge.sourceTableId)) {
                    closure.add(edge.targetTableId);
                    next.add(edge.targetTableId);
                }
                if (frontier.contains(edge.targetTableId)) {
                    closure.add(edge.sourceTableId);
                    next.add(edge.sourceTableId);
                }
            }
            frontier = next;
        }

        GraphResponse response = new GraphResponse();
        for (String tableId : closure) {
            TableMetadata table = tables.get(tableId);
            if (table == null) {
                continue;
            }
            GraphNode node = new GraphNode();
            node.id = table.id;
            node.label = table.displayName;
            node.type = "table";
            node.severity = table.severity;
            node.changed = table.changed;
            node.selected = selectedTableIds.contains(table.id);
            node.subtitle = table.refreshFrequency;
            node.kind = table.objectType;
            node.status = table.lastStatus;
            node.timestamp = table.lastUpdated == null ? null : table.lastUpdated.toString();
            node.details.add(table.schemaName + "." + table.tableName);
            node.details.add("频率：" + table.refreshFrequency);
            List<ColumnMetadata> previewColumns = getColumns(table.id).stream().limit(3).collect(Collectors.toList());
            for (ColumnMetadata previewColumn : previewColumns) {
                node.details.add(previewColumn.columnName + " · " + previewColumn.dataType);
            }
            response.nodes.add(node);
        }
        for (TableLineageEdge edge : tableEdges.values()) {
            if (closure.contains(edge.sourceTableId) && closure.contains(edge.targetTableId)) {
                GraphEdge graphEdge = new GraphEdge();
                graphEdge.id = edge.id;
                graphEdge.source = edge.sourceTableId;
                graphEdge.target = edge.targetTableId;
                graphEdge.label = edge.logicSummary;
                graphEdge.type = "table";
                graphEdge.status = edge.lastRunStatus;
                response.edges.add(graphEdge);
            }
        }
        return response;
    }

    public GraphResponse buildColumnGraph(GraphRequest request) {
        GraphResponse tableGraph = buildTableGraph(request);
        Set<String> tableIds = tableGraph.nodes.stream().map(node -> node.id).collect(Collectors.toSet());
        GraphResponse response = new GraphResponse();
        for (ColumnMetadata column : columns.values()) {
            if (!tableIds.contains(column.tableId)) {
                continue;
            }
            TableMetadata table = tables.get(column.tableId);
            GraphNode node = new GraphNode();
            node.id = column.id;
            node.label = table.tableName + "." + column.columnName;
            node.type = "column";
            node.severity = column.severity;
            node.changed = column.changed;
            node.selected = request.tableIds.contains(column.tableId);
            node.subtitle = column.dataType;
            node.kind = "COLUMN";
            node.status = column.changed ? "CHANGED" : "ACTIVE";
            node.parentId = column.tableId;
            node.details.add(table.displayName);
            node.details.add("类型：" + column.dataType);
            node.details.add(column.nullable ? "允许为空" : "非空字段");
            response.nodes.add(node);
        }
        for (ColumnLineageEdge edge : columnEdges.values()) {
            ColumnMetadata source = columns.get(edge.sourceColumnId);
            ColumnMetadata target = columns.get(edge.targetColumnId);
            if (source != null && target != null && tableIds.contains(source.tableId) && tableIds.contains(target.tableId)) {
                GraphEdge graphEdge = new GraphEdge();
                graphEdge.id = edge.id;
                graphEdge.source = edge.sourceColumnId;
                graphEdge.target = edge.targetColumnId;
                graphEdge.label = edge.transformation;
                graphEdge.type = edge.manual ? "manual" : "auto";
                graphEdge.status = edge.manual ? "MANUAL" : "AUTO";
                response.edges.add(graphEdge);
            }
        }
        return response;
    }

    public LineageLogicResponse getLineageLogic(String tableId) {
        LineageLogicResponse response = new LineageLogicResponse();
        response.table = tables.get(tableId);
        response.edges = tableEdges.values().stream()
            .filter(edge -> tableId.equals(edge.sourceTableId) || tableId.equals(edge.targetTableId))
            .collect(Collectors.toList());
        Set<String> jobIds = response.edges.stream().map(edge -> edge.jobId).collect(Collectors.toSet());
        response.jobs = jobIds.stream().map(jobs::get).filter(job -> job != null).collect(Collectors.toList());
        return response;
    }

    public List<ChangeEvent> listChangeEvents() {
        return changeEvents.values().stream()
            .sorted((left, right) -> right.occurredAt.compareTo(left.occurredAt))
            .collect(Collectors.toList());
    }

    public ChangeEvent getChangeEvent(String eventId) {
        return changeEvents.get(eventId);
    }

    public DashboardSummary getDashboardSummary() {
        DashboardSummary summary = new DashboardSummary();
        summary.databaseCount = databases.size();
        summary.tableCount = tables.size();
        summary.columnCount = columns.size();
        summary.totalRows = tables.values().stream().mapToLong(table -> table.rowCount).sum();
        summary.abnormalTableCount = (int) tables.values().stream().filter(table -> !"NORMAL".equals(table.severity)).count();
        summary.abnormalColumnCount = (int) columns.values().stream().filter(column -> !"NORMAL".equals(column.severity)).count();
        summary.recentChangeCount = (int) changeEvents.values().stream()
            .filter(event -> event.occurredAt.isAfter(LocalDateTime.now().minusDays(7)))
            .count();
        return summary;
    }

    public List<ChangeEvent> getAnomalies() {
        return listChangeEvents().stream()
            .filter(event -> !"INFO".equals(event.severity))
            .collect(Collectors.toList());
    }

    public List<ChangeEvent> getRecentChanges() {
        return listChangeEvents().stream().limit(6).collect(Collectors.toList());
    }

    public List<AnnotationVersion> getHistory(String targetId) {
        List<AnnotationVersion> list = annotations.get(targetId);
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream()
            .sorted((left, right) -> right.editedAt.compareTo(left.editedAt))
            .collect(Collectors.toList());
    }

    public TableMetadata updateTableDescription(String tableId, String content, String editor) {
        TableMetadata table = tables.get(tableId);
        table.description = content;
        pushAnnotation("TABLE", tableId, "DESCRIPTION", content, editor);
        return table;
    }

    public ColumnMetadata updateColumnDescription(String columnId, String content, String editor) {
        ColumnMetadata column = columns.get(columnId);
        column.description = content;
        pushAnnotation("COLUMN", columnId, "DESCRIPTION", content, editor);
        return column;
    }

    public TableMetadata updateTheme(String tableId, String theme, String editor) {
        TableMetadata table = tables.get(tableId);
        table.theme = theme;
        pushAnnotation("TABLE", tableId, "THEME", theme, editor);
        return table;
    }

    public TableMetadata updateBusinessSystem(String tableId, String businessSystem, String editor) {
        TableMetadata table = tables.get(tableId);
        table.businessSystem = businessSystem;
        pushAnnotation("TABLE", tableId, "BUSINESS_SYSTEM", businessSystem, editor);
        return table;
    }

    public TableMetadata updateMetric(String tableId, MetricUpdateRequest request, String editor) {
        TableMetadata table = tables.get(tableId);
        MetricDefinition metric = new MetricDefinition();
        metric.id = UUID.randomUUID().toString();
        metric.tableId = tableId;
        metric.name = request.name;
        metric.definition = request.definition;
        metric.remark = request.remark;
        metric.editor = editor;
        metric.editedAt = LocalDateTime.now();
        table.metrics.add(0, metric);
        pushAnnotation("TABLE", tableId, "METRIC", metric.name + "｜" + metric.definition, editor);
        return table;
    }

    public NotificationRule getNotificationRule() {
        return notificationRule;
    }

    public NotificationRule updateNotificationRule(NotificationRule request) {
        notificationRule.enabled = request.enabled;
        notificationRule.digestWindowHours = request.digestWindowHours;
        notificationRule.realtimeSeverities = new ArrayList<String>(request.realtimeSeverities);
        notificationRule.recoveryNoticeEnabled = request.recoveryNoticeEnabled;
        return notificationRule;
    }

    public List<NotificationSubscription> getSubscriptions() {
        return new ArrayList<NotificationSubscription>(subscriptions.values());
    }

    public NotificationSubscription addSubscription(SubscriptionRequest request) {
        NotificationSubscription subscription = new NotificationSubscription();
        subscription.id = UUID.randomUUID().toString();
        subscription.scopeType = request.scopeType;
        subscription.scopeId = request.scopeId;
        subscription.email = request.email;
        subscriptions.put(subscription.id, subscription);
        return subscription;
    }

    public List<NotificationMessage> getNotificationMessages() {
        return notificationMessages.values().stream()
            .sorted((left, right) -> right.createdAt.compareTo(left.createdAt))
            .collect(Collectors.toList());
    }

    public void recordNotification(NotificationMessage message) {
        notificationMessages.put(message.id, message);
    }

    public SourceTestResult testSource(String sourceType, SourceRequest request) {
        SourceTestResult result = new SourceTestResult();
        result.success = true;
        result.message = sourceType + " 连接测试成功（MVP 模拟）。目标：" + request.host;
        return result;
    }

    public SourceConfig saveSource(String sourceType, SourceRequest request) {
        SourceConfig config = new SourceConfig();
        config.id = UUID.randomUUID().toString();
        config.sourceType = sourceType;
        config.name = request.name;
        config.host = request.host;
        config.port = request.port;
        config.username = request.username;
        config.databaseName = request.databaseName;
        config.note = request.note;
        config.enabled = true;
        sourceConfigs.put(config.id, config);
        return config;
    }

    public HarvestResult harvest(String mode, HarvestRequest request) {
        HarvestResult result = new HarvestResult();
        result.mode = mode;
        result.startedAt = LocalDateTime.now();
        result.finishedAt = result.startedAt.plusSeconds(2);
        result.summary = "已完成" + mode + "采集，处理源 " + request.sourceId + "，检测到 1 个结构变更与 1 个异常事件。";

        ChangeEvent event = new ChangeEvent();
        event.id = UUID.randomUUID().toString();
        event.severity = "P2";
        event.type = "SCHEMA_CHANGE";
        event.title = "订单明细表字段类型发生变更";
        event.description = "列 amount 从 decimal(18,2) 调整为 decimal(20,4)，请关注下游指标精度。";
        event.occurredAt = LocalDateTime.now();
        event.status = "OPEN";
        event.impactedTableIds = Arrays.asList("tbl-dwd-order-detail", "tbl-dws-sales-metric");
        event.impactedColumnIds = Arrays.asList("col-dwd-order-detail-amount", "col-dws-sales-metric-gmv");
        changeEvents.put(event.id, event);

        tables.get("tbl-dwd-order-detail").severity = "P2";
        tables.get("tbl-dwd-order-detail").changed = true;
        columns.get("col-dwd-order-detail-amount").severity = "P2";
        columns.get("col-dwd-order-detail-amount").changed = true;

        enqueueNotification(event);
        return result;
    }

    public List<ChangeEvent> pullDigestEvents() {
        if (!notificationRule.enabled) {
            return Collections.emptyList();
        }
        List<ChangeEvent> result = new ArrayList<ChangeEvent>();
        while (!digestQueue.isEmpty()) {
            result.add(digestQueue.pollFirst());
        }
        return result;
    }

    public TableMetadata resolveAnchorTable(ChangeEvent event) {
        if (event.impactedTableIds.isEmpty()) {
            return null;
        }
        return tables.get(event.impactedTableIds.get(0));
    }

    public List<String> resolveRecipients(ChangeEvent event, TableMetadata table) {
        Set<String> recipients = new LinkedHashSet<String>();
        recipients.add("admin@datalineage.local");
        recipients.addAll(table.ownerEmails);
        for (NotificationSubscription subscription : subscriptions.values()) {
            boolean matched = false;
            if ("TABLE".equals(subscription.scopeType) && table.id.equals(subscription.scopeId)) {
                matched = true;
            }
            if ("DATABASE".equals(subscription.scopeType) && table.databaseId.equals(subscription.scopeId)) {
                matched = true;
            }
            if ("THEME".equals(subscription.scopeType) && table.theme.equals(subscription.scopeId)) {
                matched = true;
            }
            if (matched) {
                recipients.add(subscription.email);
            }
        }
        return new ArrayList<String>(recipients);
    }

    private void enqueueNotification(ChangeEvent event) {
        TableMetadata anchorTable = resolveAnchorTable(event);
        if (anchorTable == null || !notificationRule.enabled) {
            return;
        }
        List<String> recipients = resolveRecipients(event, anchorTable);
        if (notificationRule.realtimeSeverities.contains(event.severity)) {
            NotificationMessage message = notificationService.publishChange(event, anchorTable, recipients, "REALTIME");
            recordNotification(message);
            return;
        }
        digestQueue.addLast(event);
    }

    private void pushAnnotation(String targetType, String targetId, String category, String content, String editor) {
        AnnotationVersion version = new AnnotationVersion();
        version.id = UUID.randomUUID().toString();
        version.targetType = targetType;
        version.targetId = targetId;
        version.category = category;
        version.content = content;
        version.editor = editor;
        version.editedAt = LocalDateTime.now();
        List<AnnotationVersion> versions = annotations.get(targetId);
        if (versions == null) {
            versions = new ArrayList<AnnotationVersion>();
            annotations.put(targetId, versions);
        }
        versions.add(version);
    }

    private void seedDemoData() {
        notificationRule.id = "default-rule";
        notificationRule.enabled = true;
        notificationRule.digestWindowHours = 4;
        notificationRule.realtimeSeverities = new ArrayList<String>(Arrays.asList("P1", "P2"));
        notificationRule.recoveryNoticeEnabled = true;

        SourceServer server1 = server("srv-sh-01", "上海生产 SQL01", "10.20.0.15", "PROD");
        SourceServer server2 = server("srv-sh-02", "上海生产 SQL02", "10.20.0.16", "PROD");
        servers.put(server1.id, server1);
        servers.put(server2.id, server2);

        SourceDatabase db1 = database("db-ods", server1.id, "ODS", "SQLSERVER");
        SourceDatabase db2 = database("db-dw", server1.id, "DW", "SQLSERVER");
        SourceDatabase db3 = database("db-app", server2.id, "CRM", "SQLSERVER");
        databases.put(db1.id, db1);
        databases.put(db2.id, db2);
        databases.put(db3.id, db3);

        table("tbl-ods-order", server1.id, db1.id, "dbo", "ods_order", "ODS 订单表", "TABLE",
            "来自 CRM 的原始订单明细，按小时同步。", "销售域", "CRM", "每小时", "SUCCESS",
            LocalDateTime.now().minusMinutes(23), 486523L, "NORMAL", false,
            Arrays.asList("owner-order@datalineage.local"));
        table("tbl-dim-customer", server2.id, db3.id, "dbo", "dim_customer", "客户维表", "TABLE",
            "客户主数据，日更。", "客户域", "CRM", "每天 02:00", "SUCCESS",
            LocalDateTime.now().minusHours(8), 10243L, "NORMAL", false,
            Arrays.asList("owner-customer@datalineage.local"));
        table("tbl-dwd-order-detail", server1.id, db2.id, "dwd", "dwd_order_detail", "DWD 订单明细", "TABLE",
            "订单清洗宽表，聚合支付、客户和渠道信息。", "销售域", "ERP", "每小时", "FAILED",
            LocalDateTime.now().minusHours(2), 486523L, "P1", true,
            Arrays.asList("owner-order@datalineage.local", "data-admin@datalineage.local"));
        table("tbl-dws-sales-metric", server1.id, db2.id, "dws", "dws_sales_metric", "销售指标宽表", "TABLE",
            "供经营分析使用的 GMV、订单数、客单价指标。", "经营分析", "BI", "每小时", "RUNNING",
            LocalDateTime.now().minusHours(1), 1280L, "P2", true,
            Arrays.asList("owner-bi@datalineage.local"));
        table("tbl-rpt-exec-dashboard", server1.id, db2.id, "rpt", "rpt_exec_dashboard", "高管经营看板", "VIEW",
            "高管看板展示层。", "经营分析", "BI", "每小时", "SUCCESS",
            LocalDateTime.now().minusMinutes(45), 120L, "NORMAL", false,
            Arrays.asList("owner-bi@datalineage.local"));

        column("col-ods-order-order-id", "tbl-ods-order", "order_id", "varchar(64)", false, "订单唯一键", "NORMAL", false);
        column("col-ods-order-customer-id", "tbl-ods-order", "customer_id", "varchar(64)", false, "客户主键", "NORMAL", false);
        column("col-ods-order-amount", "tbl-ods-order", "amount", "decimal(18,2)", false, "订单金额", "NORMAL", false);
        column("col-dim-customer-id", "tbl-dim-customer", "customer_id", "varchar(64)", false, "客户主键", "NORMAL", false);
        column("col-dim-customer-level", "tbl-dim-customer", "customer_level", "varchar(32)", true, "客户等级", "NORMAL", false);
        column("col-dwd-order-detail-order-id", "tbl-dwd-order-detail", "order_id", "varchar(64)", false, "订单唯一键，用于串联订单明细、支付流水与下游指标宽表。", "NORMAL", false);
        column("col-dwd-order-detail-customer-level", "tbl-dwd-order-detail", "customer_level", "varchar(32)", true, "客户等级标签，来自客户维表，用于分层经营和客群分析。", "NORMAL", false);
        column("col-dwd-order-detail-amount", "tbl-dwd-order-detail", "amount", "decimal(20,4)", false, "清洗后的订单金额，已统一币种、剔除脏数据并提升精度。", "P2", true);
        column("col-dwd-order-detail-pay-status", "tbl-dwd-order-detail", "pay_status", "varchar(32)", false, "订单支付状态，区分待支付、支付成功、退款完成等关键业务阶段。", "NORMAL", false);
        column("col-dwd-order-detail-channel-code", "tbl-dwd-order-detail", "channel_code", "varchar(32)", true, "订单来源渠道编码，用于渠道归因分析与投放效果复盘。", "NORMAL", false);
        column("col-dwd-order-detail-paid-at", "tbl-dwd-order-detail", "paid_at", "datetime", true, "订单支付完成时间，用于计算支付转化时长和小时级成交波峰。", "NORMAL", false);
        column("col-dws-sales-metric-gmv", "tbl-dws-sales-metric", "gmv", "decimal(20,4)", false, "GMV 指标", "P2", true);
        column("col-dws-sales-metric-order-cnt", "tbl-dws-sales-metric", "order_cnt", "bigint", false, "订单数", "NORMAL", false);
        column("col-rpt-exec-dashboard-gmv", "tbl-rpt-exec-dashboard", "gmv", "decimal(20,4)", false, "展示 GMV", "NORMAL", false);

        metric("tbl-dwd-order-detail", "支付成功订单金额", "基于支付成功且未关闭订单汇总的成交金额，作为 GMV 口径计算的明细基础。", "owner.order", LocalDateTime.now().minusDays(3), "用于支撑销售域小时级成交分析");
        metric("tbl-dwd-order-detail", "支付成功订单数", "统计支付成功订单数，用于转化率、客单价和成交趋势的明细层核算。", "analyst.zhou", LocalDateTime.now().minusDays(2), "与 amount 字段共同支撑下游宽表指标");
        metric("tbl-dws-sales-metric", "销售 GMV", "按支付成功订单汇总金额，剔除退款。", "analyst.wang", LocalDateTime.now().minusDays(2), "经营分析核心指标");
        metric("tbl-rpt-exec-dashboard", "经营看板 GMV", "引用销售指标宽表 gmv 字段。", "analyst.li", LocalDateTime.now().minusDays(1), "展示用途");

        job("job-hourly-order", "订单 DWD 清洗", "DolphinScheduler", "sales_dw", "0 5 * * * ?", LocalDateTime.now().minusHours(2), "FAILED",
            "insert overwrite dwd_order_detail select o.order_id, c.customer_level, sum(o.amount) amount from ods_order o left join dim_customer c on o.customer_id = c.customer_id group by o.order_id, c.customer_level");
        job("job-hourly-metric", "销售指标汇总", "DolphinScheduler", "sales_dw", "0 15 * * * ?", LocalDateTime.now().minusMinutes(70), "SUCCESS",
            "insert overwrite dws_sales_metric select sum(amount) gmv, count(1) order_cnt from dwd_order_detail");
        job("job-hourly-rpt", "高管看板刷新", "DolphinScheduler", "sales_dw", "0 25 * * * ?", LocalDateTime.now().minusMinutes(40), "SUCCESS",
            "refresh materialized view rpt_exec_dashboard");

        tableEdge("edge-1", "tbl-ods-order", "tbl-dwd-order-detail", "job-hourly-order", "订单源表清洗并补充客户等级", "每小时", LocalDateTime.now().minusHours(2), "FAILED");
        tableEdge("edge-2", "tbl-dim-customer", "tbl-dwd-order-detail", "job-hourly-order", "客户维度补齐客户等级", "每天", LocalDateTime.now().minusHours(8), "SUCCESS");
        tableEdge("edge-3", "tbl-dwd-order-detail", "tbl-dws-sales-metric", "job-hourly-metric", "聚合 GMV 与订单数指标", "每小时", LocalDateTime.now().minusMinutes(70), "SUCCESS");
        tableEdge("edge-4", "tbl-dws-sales-metric", "tbl-rpt-exec-dashboard", "job-hourly-rpt", "看板刷新读取指标宽表", "每小时", LocalDateTime.now().minusMinutes(40), "SUCCESS");

        columnEdge("cedge-1", "col-ods-order-order-id", "col-dwd-order-detail-order-id", "直接映射", false);
        columnEdge("cedge-2", "col-dim-customer-level", "col-dwd-order-detail-customer-level", "left join 维度补齐", false);
        columnEdge("cedge-3", "col-ods-order-amount", "col-dwd-order-detail-amount", "sum(amount) by order_id", false);
        columnEdge("cedge-4", "col-dwd-order-detail-amount", "col-dws-sales-metric-gmv", "sum(amount)", false);
        columnEdge("cedge-5", "col-dws-sales-metric-gmv", "col-rpt-exec-dashboard-gmv", "展示层透传", true);

        ChangeEvent event1 = change("evt-1", "P1", "JOB_FAILURE", "订单 DWD 清洗任务失败",
            "DolphinScheduler 最近一次执行失败，导致下游销售指标与看板延迟。", LocalDateTime.now().minusHours(2), "OPEN",
            Arrays.asList("tbl-dwd-order-detail", "tbl-dws-sales-metric", "tbl-rpt-exec-dashboard"),
            Arrays.asList("col-dwd-order-detail-amount", "col-dws-sales-metric-gmv"));
        ChangeEvent event2 = change("evt-2", "P2", "SCHEMA_CHANGE", "订单金额字段精度提升",
            "amount 字段由 decimal(18,2) 调整为 decimal(20,4)，影响 GMV 口径展示。", LocalDateTime.now().minusHours(6), "ACK",
            Arrays.asList("tbl-dwd-order-detail", "tbl-dws-sales-metric"),
            Arrays.asList("col-dwd-order-detail-amount", "col-dws-sales-metric-gmv"));
        ChangeEvent event3 = change("evt-3", "P3", "STALE_DATA", "高管看板最近一小时未刷新",
            "看板视图最近更新时间超过 90 分钟。", LocalDateTime.now().minusMinutes(95), "OPEN",
            Arrays.asList("tbl-rpt-exec-dashboard"),
            Arrays.asList("col-rpt-exec-dashboard-gmv"));

        changeEvents.put(event1.id, event1);
        changeEvents.put(event2.id, event2);
        changeEvents.put(event3.id, event3);

        pushAnnotation("TABLE", "tbl-dwd-order-detail", "DESCRIPTION", tables.get("tbl-dwd-order-detail").description, "system");
        pushAnnotation("TABLE", "tbl-dwd-order-detail", "THEME", tables.get("tbl-dwd-order-detail").theme, "system");
        pushAnnotation("TABLE", "tbl-dwd-order-detail", "BUSINESS_SYSTEM", tables.get("tbl-dwd-order-detail").businessSystem, "system");
        pushAnnotation("TABLE", "tbl-dwd-order-detail", "METRIC", "支付成功订单金额｜基于支付成功且未关闭订单汇总的成交金额，作为 GMV 口径计算的明细基础。", "owner.order");
        pushAnnotation("TABLE", "tbl-dwd-order-detail", "METRIC", "支付成功订单数｜统计支付成功订单数，用于转化率、客单价和成交趋势的明细层核算。", "analyst.zhou");
        pushAnnotation("TABLE", "tbl-dws-sales-metric", "DESCRIPTION", tables.get("tbl-dws-sales-metric").description, "system");
        pushAnnotation("COLUMN", "col-dwd-order-detail-order-id", "DESCRIPTION", columns.get("col-dwd-order-detail-order-id").description, "system");
        pushAnnotation("COLUMN", "col-dwd-order-detail-customer-level", "DESCRIPTION", columns.get("col-dwd-order-detail-customer-level").description, "system");
        pushAnnotation("COLUMN", "col-dwd-order-detail-amount", "DESCRIPTION", columns.get("col-dwd-order-detail-amount").description, "system");
        pushAnnotation("COLUMN", "col-dwd-order-detail-pay-status", "DESCRIPTION", columns.get("col-dwd-order-detail-pay-status").description, "system");
        pushAnnotation("COLUMN", "col-dwd-order-detail-channel-code", "DESCRIPTION", columns.get("col-dwd-order-detail-channel-code").description, "system");
        pushAnnotation("COLUMN", "col-dwd-order-detail-paid-at", "DESCRIPTION", columns.get("col-dwd-order-detail-paid-at").description, "system");
        pushAnnotation("TABLE", "tbl-dws-sales-metric", "THEME", tables.get("tbl-dws-sales-metric").theme, "system");
        pushAnnotation("TABLE", "tbl-dws-sales-metric", "BUSINESS_SYSTEM", tables.get("tbl-dws-sales-metric").businessSystem, "system");

        addSeedSubscription(subscription("sub-1", "TABLE", "tbl-dws-sales-metric", "bi-alert@datalineage.local"));
        addSeedSubscription(subscription("sub-2", "DATABASE", "db-dw", "dw-owner@datalineage.local"));
        addSeedSubscription(subscription("sub-3", "THEME", "经营分析", "leader@datalineage.local"));

        recordNotification(simulatedMessage("msg-1", event1, tables.get("tbl-dwd-order-detail"), Arrays.asList("admin@datalineage.local", "owner-order@datalineage.local"), "REALTIME", "SENT"));
        recordNotification(simulatedMessage("msg-2", event3, tables.get("tbl-rpt-exec-dashboard"), Arrays.asList("admin@datalineage.local", "leader@datalineage.local"), "DIGEST", "SIMULATED"));
    }

    private SourceServer server(String id, String name, String host, String environment) {
        SourceServer server = new SourceServer();
        server.id = id;
        server.name = name;
        server.host = host;
        server.environment = environment;
        return server;
    }

    private SourceDatabase database(String id, String serverId, String name, String type) {
        SourceDatabase database = new SourceDatabase();
        database.id = id;
        database.serverId = serverId;
        database.name = name;
        database.type = type;
        return database;
    }

    private void table(String id, String serverId, String databaseId, String schemaName, String tableName,
                       String displayName, String objectType, String description, String theme,
                       String businessSystem, String refreshFrequency, String lastStatus,
                       LocalDateTime lastUpdated, long rowCount, String severity, boolean changed,
                       List<String> ownerEmails) {
        TableMetadata table = new TableMetadata();
        table.id = id;
        table.serverId = serverId;
        table.databaseId = databaseId;
        table.schemaName = schemaName;
        table.tableName = tableName;
        table.displayName = displayName;
        table.objectType = objectType;
        table.description = description;
        table.theme = theme;
        table.businessSystem = businessSystem;
        table.refreshFrequency = refreshFrequency;
        table.lastStatus = lastStatus;
        table.lastUpdated = lastUpdated;
        table.rowCount = rowCount;
        table.severity = severity;
        table.changed = changed;
        table.ownerEmails = new ArrayList<String>(ownerEmails);
        tables.put(table.id, table);
    }

    private void column(String id, String tableId, String columnName, String dataType, boolean nullable,
                        String description, String severity, boolean changed) {
        ColumnMetadata column = new ColumnMetadata();
        column.id = id;
        column.tableId = tableId;
        column.columnName = columnName;
        column.dataType = dataType;
        column.nullable = nullable;
        column.description = description;
        column.severity = severity;
        column.changed = changed;
        columns.put(column.id, column);
    }

    private void metric(String tableId, String name, String definition, String editor, LocalDateTime editedAt, String remark) {
        MetricDefinition metric = new MetricDefinition();
        metric.id = UUID.randomUUID().toString();
        metric.tableId = tableId;
        metric.name = name;
        metric.definition = definition;
        metric.editor = editor;
        metric.editedAt = editedAt;
        metric.remark = remark;
        tables.get(tableId).metrics.add(metric);
    }

    private void job(String id, String name, String schedulerType, String projectName, String schedule,
                     LocalDateTime lastRunAt, String lastRunStatus, String rawSql) {
        JobDefinition job = new JobDefinition();
        job.id = id;
        job.name = name;
        job.schedulerType = schedulerType;
        job.projectName = projectName;
        job.schedule = schedule;
        job.lastRunAt = lastRunAt;
        job.lastRunStatus = lastRunStatus;
        job.rawSql = rawSql;
        jobs.put(job.id, job);
    }

    private void tableEdge(String id, String sourceTableId, String targetTableId, String jobId,
                           String logicSummary, String frequency, LocalDateTime lastRunAt, String lastRunStatus) {
        TableLineageEdge edge = new TableLineageEdge();
        edge.id = id;
        edge.sourceTableId = sourceTableId;
        edge.targetTableId = targetTableId;
        edge.jobId = jobId;
        edge.logicSummary = logicSummary;
        edge.frequency = frequency;
        edge.lastRunAt = lastRunAt;
        edge.lastRunStatus = lastRunStatus;
        tableEdges.put(edge.id, edge);
    }

    private void columnEdge(String id, String sourceColumnId, String targetColumnId, String transformation, boolean manual) {
        ColumnLineageEdge edge = new ColumnLineageEdge();
        edge.id = id;
        edge.sourceColumnId = sourceColumnId;
        edge.targetColumnId = targetColumnId;
        edge.transformation = transformation;
        edge.manual = manual;
        columnEdges.put(edge.id, edge);
    }

    private ChangeEvent change(String id, String severity, String type, String title, String description,
                               LocalDateTime occurredAt, String status, List<String> impactedTableIds,
                               List<String> impactedColumnIds) {
        ChangeEvent event = new ChangeEvent();
        event.id = id;
        event.severity = severity;
        event.type = type;
        event.title = title;
        event.description = description;
        event.occurredAt = occurredAt;
        event.status = status;
        event.impactedTableIds = new ArrayList<String>(impactedTableIds);
        event.impactedColumnIds = new ArrayList<String>(impactedColumnIds);
        return event;
    }

    private NotificationSubscription subscription(String id, String scopeType, String scopeId, String email) {
        NotificationSubscription subscription = new NotificationSubscription();
        subscription.id = id;
        subscription.scopeType = scopeType;
        subscription.scopeId = scopeId;
        subscription.email = email;
        return subscription;
    }

    private void addSeedSubscription(NotificationSubscription subscription) {
        subscriptions.put(subscription.id, subscription);
    }

    private NotificationMessage simulatedMessage(String id, ChangeEvent event, TableMetadata table, List<String> recipients, String deliveryType, String status) {
        NotificationMessage message = new NotificationMessage();
        message.id = id;
        message.eventId = event.id;
        message.severity = event.severity;
        message.deliveryType = deliveryType;
        message.subject = "[" + event.severity + "] " + event.title + " - " + table.tableName;
        message.content = event.description;
        message.recipients = new ArrayList<String>(recipients);
        message.status = status;
        message.createdAt = event.occurredAt.plusMinutes(2);
        message.deliveredAt = event.occurredAt.plusMinutes(3);
        return message;
    }
}
