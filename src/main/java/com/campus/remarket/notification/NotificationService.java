package com.campus.remarket.notification;

import com.campus.remarket.member.dao.StudentDao;
import com.campus.remarket.member.dao.MemberDao;
import com.campus.remarket.member.model.Member;
import com.campus.remarket.trade.dto.TradeDto;

import java.util.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * 알림 생성·설정·읽음·재시도의 업무 규칙. DB 접근은 NotificationDao와 XML에 위임한다.
 */
@Service
public class NotificationService {
    public record Settings(String email, String phone, boolean smsEnabled, boolean emailEnabled, boolean kakaoEnabled,
                           boolean deliveryEnabled) {
    }

    private final NotificationDao dao;
    private final StudentDao students;
    private final MemberDao members;
    private final boolean enabled;

    public NotificationService(NotificationDao dao, StudentDao students, MemberDao members,
                               @Value("${campus.notifications.enabled:false}") boolean enabled) {
        this.dao = dao;
        this.students = students;
        this.members = members;
        this.enabled = enabled;
    }

    /**
     * 예약 트랜잭션 안에서 양 참여자의 알림과 발송 대기열을 저장한다. 예약 실패 시 함께 취소된다.
     */
    public void reservation(TradeDto trade, String seller, String product) {
        String message = product + "\n거래 장소: " + Objects.toString(trade.getMeetingPlace(), "장소 미정")
                + "\n약속 시간: " + Objects.toString(trade.getMeetingTime(), "시간 미정")
                + "\n약속 가격: " + trade.getAgreedPrice() + "원";
        var recipients = new LinkedHashMap<Long, String>();
        var sellerStudent = students.selectOne(seller);
        if (sellerStudent != null && sellerStudent.getMemberId() != null)
            recipients.put(sellerStudent.getMemberId(), "판매 거래 약속이 잡혔어요");
        var buyerStudent = students.selectOne(trade.getBuyer());
        if (buyerStudent != null && buyerStudent.getMemberId() != null)
            recipients.putIfAbsent(buyerStudent.getMemberId(), "구매 거래 약속이 잡혔어요");
        recipients.forEach((memberId, title) -> {
            String id = UUID.randomUUID().toString();
            dao.insertNotice(id, trade.getOrderId(), memberId, trade.getSelno(), title, message);
            for (String channel : List.of("SMS", "EMAIL", "KAKAO"))
                dao.insertDelivery(UUID.randomUUID().toString(), id, channel);
        });
    }

    public Settings settings(Member me) {
        var saved = dao.preferences(me.getId());
        return saved == null ? new Settings(Objects.toString(me.getEmail(), ""), Objects.toString(me.getPhone(), ""), true, true, true, enabled)
                : new Settings(saved.email(), saved.phone(), saved.smsEnabled(), saved.emailEnabled(), saved.kakaoEnabled(), enabled);
    }

    @Transactional
    public void settings(Member me, Settings input) {
        String email = Objects.toString(input.email(), "").trim();
        String phone = Objects.toString(input.phone(), "").replaceAll("[^0-9]", "");
        if (email.length() > 100 || !email.isEmpty() && !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                || !phone.isEmpty() && !phone.matches("0[0-9]{8,10}"))
            throw new IllegalArgumentException("이메일과 전화번호를 확인해 주세요.");
        // 회원 단위로 설정 생성·변경을 직렬화하여 최초 저장의 중복 INSERT도 방지한다.
        var preferences = new NotificationDao.Preferences(email, phone, input.smsEnabled(), input.emailEnabled(), input.kakaoEnabled());
        members.lockId(me.getId());
        if (dao.preferences(me.getId()) == null) dao.insertPreferences(me.getId(), preferences);
        else dao.updatePreferences(me.getId(), preferences);
    }

    public List<Map<String, Object>> list(long memberId) {
        var notices = dao.notices(memberId);
        if (notices.isEmpty()) return List.of();
        var ids = notices.stream().map(NotificationDao.Notice::id).toList();
        var grouped = new HashMap<String, List<NotificationDao.Delivery>>();
        for (var row : dao.deliveriesForNotices(ids)) {
            grouped.computeIfAbsent(row.notificationId(), k -> new ArrayList<>())
                    .add(new NotificationDao.Delivery(row.channel(), row.status()));
        }
        return notices.stream().map(notice -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", notice.id());
            item.put("saleId", notice.saleId());
            item.put("title", notice.title());
            item.put("message", notice.message());
            item.put("createdAt", notice.createdAt());
            item.put("readAt", notice.readAt());
            item.put("deliveries", grouped.getOrDefault(notice.id(), List.of()));
            return item;
        }).toList();
    }

    private void own(long memberId, String id) {
        if (!dao.owns(memberId, id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "알림을 찾을 수 없습니다.");
    }

    public void read(long memberId, String id) {
        own(memberId, id);
        dao.markRead(memberId, id);
    }

    public void retry(long memberId, String id) {
        own(memberId, id);
        dao.retry(id);
    }

    public Member recipient(long id) {
        return members.findById(id).orElseThrow();
    }
}