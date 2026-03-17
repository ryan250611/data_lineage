package com.example.lineage;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class LineageController {

    private final LineageStore lineageStore;
    private final NotificationService notificationService;

    public LineageController(LineageStore lineageStore, NotificationService notificationService) {
        this.lineageStore = lineageStore;
        this.notificationService = notificationService;
    }

    @GetMapping("/catalog/servers")
    public List<SourceServer> servers() {
        return lineageStore.listServers();
    }

    @GetMapping("/catalog/databases")
    public List<SourceDatabase> databases(@RequestParam(value = "serverId", required = false) String serverId) {
        return lineageStore.listDatabases(serverId);
    }

    @GetMapping("/catalog/tables")
    public List<TableMetadata> tables(@RequestParam(value = "databaseId", required = false) String databaseId,
                                      @RequestParam(value = "keyword", required = false) String keyword) {
        return lineageStore.listTables(databaseId, keyword);
    }

    @GetMapping("/catalog/tables/{tableId}")
    public TableDetailResponse tableDetail(@PathVariable String tableId) {
        return lineageStore.getTableDetail(tableId);
    }

    @GetMapping("/catalog/tables/{tableId}/columns")
    public List<ColumnMetadata> columns(@PathVariable String tableId) {
        return lineageStore.getColumns(tableId);
    }

    @PostMapping("/lineage/graph/table")
    public GraphResponse tableGraph(@RequestBody GraphRequest request) {
        return lineageStore.buildTableGraph(request);
    }

    @PostMapping("/lineage/graph/column")
    public GraphResponse columnGraph(@RequestBody GraphRequest request) {
        return lineageStore.buildColumnGraph(request);
    }

    @GetMapping("/lineage/table/{tableId}/logic")
    public LineageLogicResponse lineageLogic(@PathVariable String tableId) {
        return lineageStore.getLineageLogic(tableId);
    }

    @GetMapping("/impact/change-events")
    public List<ChangeEvent> changeEvents() {
        return lineageStore.listChangeEvents();
    }

    @GetMapping("/impact/change-events/{eventId}")
    public ChangeEvent changeEvent(@PathVariable String eventId) {
        return lineageStore.getChangeEvent(eventId);
    }

    @PutMapping("/metadata/tables/{tableId}/description")
    public TableMetadata updateTableDescription(@PathVariable String tableId,
                                                @RequestBody UpdateTextRequest request,
                                                @RequestHeader(value = "X-User-Name", defaultValue = "demo.user") String editor) {
        return lineageStore.updateTableDescription(tableId, request.content, editor);
    }

    @PutMapping("/metadata/columns/{columnId}/description")
    public ColumnMetadata updateColumnDescription(@PathVariable String columnId,
                                                  @RequestBody UpdateTextRequest request,
                                                  @RequestHeader(value = "X-User-Name", defaultValue = "demo.user") String editor) {
        return lineageStore.updateColumnDescription(columnId, request.content, editor);
    }

    @PutMapping("/metadata/tables/{tableId}/metrics")
    public TableMetadata updateMetrics(@PathVariable String tableId,
                                       @RequestBody MetricUpdateRequest request,
                                       @RequestHeader(value = "X-User-Name", defaultValue = "demo.user") String editor) {
        return lineageStore.updateMetric(tableId, request, editor);
    }

    @PutMapping("/metadata/tables/{tableId}/theme")
    public TableMetadata updateTheme(@PathVariable String tableId,
                                     @RequestBody UpdateThemeRequest request,
                                     @RequestHeader(value = "X-User-Name", defaultValue = "demo.user") String editor) {
        return lineageStore.updateTheme(tableId, request.theme, editor);
    }

    @PutMapping("/metadata/tables/{tableId}/business-system")
    public TableMetadata updateBusinessSystem(@PathVariable String tableId,
                                              @RequestBody UpdateBusinessSystemRequest request,
                                              @RequestHeader(value = "X-User-Name", defaultValue = "demo.user") String editor) {
        return lineageStore.updateBusinessSystem(tableId, request.businessSystem, editor);
    }

    @GetMapping("/history/table/{tableId}")
    public List<AnnotationVersion> tableHistory(@PathVariable String tableId) {
        return lineageStore.getHistory(tableId);
    }

    @GetMapping("/history/column/{columnId}")
    public List<AnnotationVersion> columnHistory(@PathVariable String columnId) {
        return lineageStore.getHistory(columnId);
    }

    @GetMapping("/dashboard/summary")
    public DashboardSummary dashboardSummary() {
        return lineageStore.getDashboardSummary();
    }

    @GetMapping("/dashboard/anomalies")
    public List<ChangeEvent> anomalies() {
        return lineageStore.getAnomalies();
    }

    @GetMapping("/dashboard/recent-changes")
    public List<ChangeEvent> recentChanges() {
        return lineageStore.getRecentChanges();
    }

    @GetMapping("/notifications/rules")
    public NotificationRule notificationRule() {
        return lineageStore.getNotificationRule();
    }

    @PutMapping("/notifications/rules")
    public NotificationRule updateNotificationRule(@RequestBody NotificationRule request) {
        return lineageStore.updateNotificationRule(request);
    }

    @GetMapping("/notifications/subscriptions")
    public List<NotificationSubscription> subscriptions() {
        return lineageStore.getSubscriptions();
    }

    @PostMapping("/notifications/subscriptions")
    @ResponseStatus(HttpStatus.CREATED)
    public NotificationSubscription addSubscription(@RequestBody SubscriptionRequest request) {
        return lineageStore.addSubscription(request);
    }

    @GetMapping("/notifications/messages")
    public List<NotificationMessage> messages() {
        return lineageStore.getNotificationMessages();
    }

    @PostMapping("/notifications/test-email")
    @ResponseStatus(HttpStatus.CREATED)
    public NotificationMessage sendTestEmail(@RequestBody TestEmailRequest request) {
        NotificationMessage message = notificationService.sendTestEmail(request.email);
        lineageStore.recordNotification(message);
        return message;
    }

    @PostMapping("/sources/sqlserver/test")
    public SourceTestResult testSqlServer(@RequestBody SourceRequest request) {
        return lineageStore.testSource("SQLSERVER", request);
    }

    @PostMapping("/sources/sqlserver")
    @ResponseStatus(HttpStatus.CREATED)
    public SourceConfig createSqlServerSource(@RequestBody SourceRequest request) {
        return lineageStore.saveSource("SQLSERVER", request);
    }

    @PostMapping("/sources/dolphinscheduler")
    @ResponseStatus(HttpStatus.CREATED)
    public SourceConfig createDolphinSchedulerSource(@RequestBody SourceRequest request) {
        return lineageStore.saveSource("DOLPHINSCHEDULER", request);
    }

    @PostMapping("/harvest/full")
    public HarvestResult fullHarvest(@RequestBody HarvestRequest request) {
        return lineageStore.harvest("FULL", request);
    }

    @PostMapping("/harvest/incremental")
    public HarvestResult incrementalHarvest(@RequestBody HarvestRequest request) {
        return lineageStore.harvest("INCREMENTAL", request);
    }
}
