package com.campus.remarket.notification;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 알림·사용자 설정·발송 대기열 저장소. SQL과 결과 매핑은 NotificationMapper.xml에 둔다.
 */
@Mapper
public interface NotificationDao {
    record Preferences(String email, String phone, boolean smsEnabled, boolean emailEnabled, boolean kakaoEnabled) {
    }

    record Notice(String id, long saleId, String title, String message, LocalDateTime createdAt, LocalDateTime readAt) {
    }

    record Delivery(String channel, String status) {
    }

    record DeliveryRow(String notificationId, String channel, String status) {
    }

    record Pending(String deliveryId, String channel, long memberId, String message, String title, String orderId) {
    }

    int insertNotice(@Param("id") String id, @Param("orderId") String orderId, @Param("memberId") long memberId, @Param("saleId") long saleId, @Param("title") String title, @Param("message") String message);

    int insertDelivery(@Param("id") String id, @Param("noticeId") String noticeId, @Param("channel") String channel);

    Preferences preferences(@Param("memberId") long memberId);

    int updatePreferences(@Param("memberId") long memberId, @Param("input") Preferences input);

    int insertPreferences(@Param("memberId") long memberId, @Param("input") Preferences input);

    List<Notice> notices(@Param("memberId") long memberId);

    List<Delivery> deliveries(@Param("id") String id);

    List<DeliveryRow> deliveriesForNotices(@Param("ids") List<String> ids);

    boolean owns(@Param("memberId") long memberId, @Param("id") String id);

    int markRead(@Param("memberId") long memberId, @Param("id") String id);

    int retry(@Param("id") String id);

    List<Pending> pending();

    int claim(@Param("id") String id);

    int finish(@Param("id") String id, @Param("status") String status, @Param("error") String error);
}
