package com.campus.remarket.notification;


import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 발송 대기 알림을 주기적으로 처리한다. 설정에 따라 메일·문자 채널로 보내고 성공·실패·재시도 상태를 기록한다.
 */
@Component
@EnableScheduling
public class NotificationDispatcher {
    private final NotificationDao dao;
    private final NotificationService notifications;
    private final Environment env;
    private final ObjectProvider<JavaMailSender> mail;
    private final ObjectMapper json;
    private final HttpClient http =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public NotificationDispatcher(
            NotificationDao dao,
            NotificationService notifications,
            Environment env,
            ObjectProvider<JavaMailSender> mail,
            ObjectMapper json) {
        this.dao = dao;
        this.notifications = notifications;
        this.env = env;
        this.mail = mail;
        this.json = json;
    }

    private String config(String key) {
        return env.getProperty(key, "");
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }

    @Scheduled(
            fixedDelayString = "${campus.notifications.poll-ms:5000}",
            initialDelayString = "${campus.notifications.initial-delay-ms:5000}")
    public void dispatch() {
        var rows = dao.pending();
        var settingsCache = new HashMap<Long, NotificationService.Settings>();
        for (var row : rows) {
            String id = row.deliveryId(), channel = row.channel();
            if (dao.claim(id) != 1) continue;
            if (env.matchesProfiles("local-demo") && !channel.equals("EMAIL")) {
                finish(id, "DISABLED", null);
                continue;
            }
            try {
                var prefs =
                        settingsCache.computeIfAbsent(
                                row.memberId(),
                                memberId -> notifications.settings(notifications.recipient(memberId)));
                boolean subscribed =
                        switch (channel) {
                            case "SMS" -> prefs.smsEnabled();
                            case "EMAIL" -> prefs.emailEnabled();
                            default -> prefs.kakaoEnabled();
                        };
                String recipient =
                        channel.equals("EMAIL")
                                ? prefs.email()
                                : prefs.phone().replaceAll("[^0-9]", "");
                if (!subscribed) {
                    finish(id, "DISABLED", null);
                    continue;
                }
                if (blank(recipient)) {
                    finish(id, "CONTACT_REQUIRED", null);
                    continue;
                }
                if (!prefs.deliveryEnabled() || !configured(channel)) {
                    finish(id, "SETUP_REQUIRED", null);
                    continue;
                }
                if (channel.equals("EMAIL"))
                    sendEmail(recipient, row.title(), row.message());
                else
                    sendSolapi(
                            channel,
                            recipient,
                            row.message(),
                            row.orderId());
                // Accepted by SMTP/provider. Delivery to the handset/inbox is not asserted.
                finish(id, "ACCEPTED", null);
            } catch (Exception e) {
                finish(id, "FAILED", "외부 서비스 접수 실패. 설정과 서비스 발송 이력을 확인한 뒤 다시 시도하세요.");
            }
        }
    }

    private boolean configured(String channel) {
        if (channel.equals("EMAIL"))
            return mail.getIfAvailable() != null
                    && !blank(config("campus.notifications.mail-from"));
        return !blank(config("campus.notifications.solapi-key"))
                && !blank(config("campus.notifications.solapi-secret"))
                && !blank(config("campus.notifications.sms-from"))
                && (!channel.equals("KAKAO")
                || !blank(config("campus.notifications.kakao-pf-id"))
                && !blank(config("campus.notifications.kakao-template-id")));
    }

    private void finish(String id, String status, String error) {
        dao.finish(id, status, error);
    }

    private void sendEmail(String recipient, String title, String body) {
        var message = new SimpleMailMessage();
        message.setFrom(config("campus.notifications.mail-from"));
        message.setTo(recipient);
        message.setSubject("[캠퍼스 리마켓] " + title);
        message.setText(body);
        mail.getObject().send(message);
    }

    private void sendSolapi(String channel, String recipient, String body, String orderId)
            throws Exception {
        String date = Instant.now().toString(),
                salt = UUID.randomUUID().toString().replace("-", "");
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(
                new SecretKeySpec(
                        config("campus.notifications.solapi-secret")
                                .getBytes(StandardCharsets.UTF_8),
                        "HmacSHA256"));
        String signature =
                HexFormat.of()
                        .formatHex(mac.doFinal((date + salt).getBytes(StandardCharsets.UTF_8)));
        var message = new LinkedHashMap<String, Object>();
        message.put("to", recipient);
        message.put("from", config("campus.notifications.sms-from"));
        message.put("text", body);
        message.put("type", channel.equals("KAKAO") ? "ATA" : "LMS");
        if (channel.equals("KAKAO"))
            message.put(
                    "kakaoOptions",
                    Map.of(
                            "pfId",
                            config("campus.notifications.kakao-pf-id"),
                            "templateId",
                            config("campus.notifications.kakao-template-id"),
                            "disableSms",
                            true,
                            "variables",
                            Map.of("#{약속정보}", body, "#{주문번호}", orderId)));
        var req =
                HttpRequest.newBuilder(URI.create(config("campus.notifications.solapi-url")))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json;charset=UTF-8")
                        .header(
                                "Authorization",
                                "HMAC-SHA256 apiKey="
                                        + config("campus.notifications.solapi-key")
                                        + ", date="
                                        + date
                                        + ", salt="
                                        + salt
                                        + ", signature="
                                        + signature)
                        .POST(
                                HttpRequest.BodyPublishers.ofString(
                                        json.writeValueAsString(
                                                Map.of(
                                                        "messages",
                                                        List.of(message),
                                                        "allowDuplicates",
                                                        false))))
                        .build();
        var response = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) throw new IllegalStateException("provider response");
        var result = json.readTree(response.body());
        if (result.path("failedMessageList").size() > 0
                || result.path("groupInfo").path("count").path("registeredFailed").asInt(0) > 0
                || result.path("errorCount").asInt(0) > 0)
            throw new IllegalStateException("provider rejected");
        if (result.path("groupInfo").path("groupId").asText("").isBlank()
                && result.path("groupId").asText("").isBlank())
            throw new IllegalStateException("provider receipt missing");
    }
}
