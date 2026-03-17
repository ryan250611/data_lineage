package com.example.lineage;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

class DashboardSummary {
    public int databaseCount;
    public int tableCount;
    public int columnCount;
    public long totalRows;
    public int abnormalTableCount;
    public int abnormalColumnCount;
    public int recentChangeCount;
}

class SourceServer {
    public String id;
    public String name;
    public String host;
    public String environment;
}

class SourceDatabase {
    public String id;
    public String serverId;
    public String name;
    public String type;
}

class TableMetadata {
    public String id;
    public String serverId;
    public String databaseId;
    public String schemaName;
    public String tableName;
    public String displayName;
    public String objectType;
    public String description;
    public String theme;
    public String businessSystem;
    public String refreshFrequency;
    public String lastStatus;
    public LocalDateTime lastUpdated;
    public long rowCount;
    public String severity;
    public boolean changed;
    public List<String> ownerEmails = new ArrayList<String>();
    public List<MetricDefinition> metrics = new ArrayList<MetricDefinition>();
}

class ColumnMetadata {
    public String id;
    public String tableId;
    public String columnName;
    public String dataType;
    public boolean nullable;
    public String description;
    public String severity;
    public boolean changed;
}

class MetricDefinition {
    public String id;
    public String tableId;
    public String name;
    public String definition;
    public String editor;
    public LocalDateTime editedAt;
    public String remark;
}

class JobDefinition {
    public String id;
    public String name;
    public String schedulerType;
    public String projectName;
    public String schedule;
    public LocalDateTime lastRunAt;
    public String lastRunStatus;
    public String rawSql;
}

class TableLineageEdge {
    public String id;
    public String sourceTableId;
    public String targetTableId;
    public String jobId;
    public String logicSummary;
    public String frequency;
    public LocalDateTime lastRunAt;
    public String lastRunStatus;
}

class ColumnLineageEdge {
    public String id;
    public String sourceColumnId;
    public String targetColumnId;
    public String transformation;
    public boolean manual;
}

class ChangeEvent {
    public String id;
    public String severity;
    public String type;
    public String title;
    public String description;
    public LocalDateTime occurredAt;
    public String status;
    public List<String> impactedTableIds = new ArrayList<String>();
    public List<String> impactedColumnIds = new ArrayList<String>();
}

class AnnotationVersion {
    public String id;
    public String targetType;
    public String targetId;
    public String category;
    public String content;
    public String editor;
    public LocalDateTime editedAt;
}

class NotificationRule {
    public String id;
    public boolean enabled;
    public List<String> realtimeSeverities = new ArrayList<String>();
    public int digestWindowHours;
    public boolean recoveryNoticeEnabled;
}

class NotificationSubscription {
    public String id;
    public String scopeType;
    public String scopeId;
    public String email;
}

class NotificationMessage {
    public String id;
    public String eventId;
    public String severity;
    public String deliveryType;
    public String subject;
    public List<String> recipients = new ArrayList<String>();
    public String content;
    public String status;
    public LocalDateTime createdAt;
    public LocalDateTime deliveredAt;
}

class SourceConfig {
    public String id;
    public String sourceType;
    public String name;
    public String host;
    public Integer port;
    public String username;
    public String databaseName;
    public String note;
    public boolean enabled;
}

class GraphRequest {
    public List<String> tableIds = new ArrayList<String>();
    public Integer depth;
}

class GraphNode {
    public String id;
    public String label;
    public String type;
    public String severity;
    public boolean changed;
    public boolean selected;
    public String subtitle;
    public String kind;
    public String status;
    public String timestamp;
    public String parentId;
    public List<String> details = new ArrayList<String>();
}

class GraphEdge {
    public String id;
    public String source;
    public String target;
    public String label;
    public String type;
    public String status;
}

class GraphResponse {
    public List<GraphNode> nodes = new ArrayList<GraphNode>();
    public List<GraphEdge> edges = new ArrayList<GraphEdge>();
}

class SourceRequest {
    public String name;
    public String host;
    public Integer port;
    public String username;
    public String password;
    public String databaseName;
    public String note;
}

class SourceTestResult {
    public boolean success;
    public String message;
}

class HarvestRequest {
    public String sourceId;
}

class HarvestResult {
    public String mode;
    public LocalDateTime startedAt;
    public LocalDateTime finishedAt;
    public String summary;
}

class TableDetailResponse {
    public TableMetadata table;
    public List<ColumnMetadata> columns = new ArrayList<ColumnMetadata>();
    public List<AnnotationVersion> history = new ArrayList<AnnotationVersion>();
}

class LineageLogicResponse {
    public TableMetadata table;
    public List<JobDefinition> jobs = new ArrayList<JobDefinition>();
    public List<TableLineageEdge> edges = new ArrayList<TableLineageEdge>();
}

class UpdateTextRequest {
    public String content;
}

class UpdateThemeRequest {
    public String theme;
}

class UpdateBusinessSystemRequest {
    public String businessSystem;
}

class MetricUpdateRequest {
    public String name;
    public String definition;
    public String remark;
}

class SubscriptionRequest {
    public String scopeType;
    public String scopeId;
    public String email;
}

class TestEmailRequest {
    public String email;
}
