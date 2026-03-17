package com.example.lineage;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String baseUrl;
    private LineageStore lineageStore;

    public NotificationService(ObjectProvider<JavaMailSender> mailSenderProvider,
                               @Value("${lineage.app.base-url}") String baseUrl) {
        this.mailSenderProvider = mailSenderProvider;
        this.baseUrl = baseUrl;
    }

    public void attachStore(LineageStore lineageStore) {
        this.lineageStore = lineageStore;
    }

    public NotificationMessage publishChange(ChangeEvent event, TableMetadata anchorTable, List<String> recipients, String deliveryType) {
        NotificationMessage message = new NotificationMessage();
        message.id = UUID.randomUUID().toString();
        message.eventId = event.id;
        message.severity = event.severity;
        message.deliveryType = deliveryType;
        message.subject = String.format("[%s] %s - %s.%s", event.severity, event.title, anchorTable.schemaName, anchorTable.tableName);
        message.content = buildBody(event, anchorTable);
        message.recipients = new ArrayList<String>(new LinkedHashSet<String>(recipients));
        message.createdAt = LocalDateTime.now();
        send(message);
        return message;
    }

    public NotificationMessage sendTestEmail(String recipient) {
        NotificationMessage message = new NotificationMessage();
        message.id = UUID.randomUUID().toString();
        message.eventId = "TEST";
        message.severity = "INFO";
        message.deliveryType = "TEST";
        message.subject = "数据血缘平台测试邮件";
        message.content = "这是一封来自数据血缘平台的测试邮件。访问平台：" + baseUrl;
        message.recipients.add(recipient);
        message.createdAt = LocalDateTime.now();
        send(message);
        return message;
    }

    @Scheduled(fixedDelayString = "${lineage.notification.digest-interval-ms:3600000}")
    public void flushDigestNotifications() {
        if (lineageStore == null) {
            return;
        }
        List<ChangeEvent> digestEvents = lineageStore.pullDigestEvents();
        for (ChangeEvent event : digestEvents) {
            TableMetadata anchorTable = lineageStore.resolveAnchorTable(event);
            if (anchorTable == null) {
                continue;
            }
            List<String> recipients = lineageStore.resolveRecipients(event, anchorTable);
            NotificationMessage message = publishChange(event, anchorTable, recipients, "DIGEST");
            message.status = "DIGEST_SENT";
            lineageStore.recordNotification(message);
        }
    }

    private void send(NotificationMessage message) {
        try {
            JavaMailSender sender = mailSenderProvider.getIfAvailable();
            if (sender != null && !message.recipients.isEmpty()) {
                SimpleMailMessage mail = new SimpleMailMessage();
                mail.setTo(message.recipients.toArray(new String[0]));
                mail.setSubject(message.subject);
                mail.setText(message.content);
                sender.send(mail);
                message.status = "SENT";
                message.deliveredAt = LocalDateTime.now();
                return;
            }
        } catch (Exception ex) {
            log.warn("Failed to send email notification: {}", ex.getMessage());
            message.status = "FAILED";
            message.deliveredAt = LocalDateTime.now();
            return;
        }
        log.info("SMTP not configured, simulated notification to {}", message.recipients);
        message.status = "SIMULATED";
        message.deliveredAt = LocalDateTime.now();
    }

    private String buildBody(ChangeEvent event, TableMetadata anchorTable) {
        StringBuilder builder = new StringBuilder();
        builder.append("异常标题：").append(event.title).append('\n');
        builder.append("异常等级：").append(event.severity).append('\n');
        builder.append("发生时间：").append(event.occurredAt).append('\n');
        builder.append("对象：").append(anchorTable.displayName).append('\n');
        builder.append("说明：").append(event.description).append('\n');
        builder.append("查看详情：").append(baseUrl).append("/changes").append('\n');
        return builder.toString();
    }
}
