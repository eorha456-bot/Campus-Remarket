package com.campus.remarket.trade.service;

import com.campus.remarket.campus.service.CampusScope;

import com.campus.remarket.market.dao.SalesDao;
import com.campus.remarket.trade.dao.TradeDao;
import com.campus.remarket.trade.dto.TradeDto;
import com.campus.remarket.notification.NotificationService;

import com.campus.remarket.member.model.Member;
import com.campus.remarket.member.dao.MemberDao;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * 직거래 예약·장소 변경·취소·완료의 업무 규칙. 거래와 상품을 잠그고 같은 트랜잭션에서 상태를 갱신하여 중복 예약을 막는다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
public class TradeService {
    private final TradeDao trades;
    private final SalesDao sales;
    private final NotificationService notifications;
    private final CampusScope scope;
    private final MemberDao members;

    public TradeService(
            TradeDao trades,
            SalesDao sales,
            NotificationService notifications,
            CampusScope scope,
            MemberDao members) {
        this.trades = trades;
        this.sales = sales;
        this.notifications = notifications;
        this.scope = scope;
        this.members = members;
    }

    /**
     * 현재 학교에서 볼 수 있는 거래를 조회한다. 개인별 참여자 필터는 API의 MarketMember가 적용한다.
     */
    public List<TradeDto> selectAll() {
        return scope.admin() ? trades.selectAll() : trades.selectBySchool(scope.id());
    }

    /**
     * 거래가 없거나 다른 학교 소속이면 조회를 거부한다.
     */
    public TradeDto selectOne(String id) {
        var order = trades.selectOne(id);
        if (order == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "거래가 없습니다.");
        }
        scope.require(order.getSchoolId());
        return order;
    }

    /**
     * 상품 행을 잠근 후 예약을 생성한다. 요청 금액 대신 서버가 계산한 현재 가격을 고정한다.
     * 주문 생성·상품 예약 상태·알림 저장은 함께 커밋되거나 함께 취소된다.
     */
    @Transactional
    public void insert(TradeDto order) {
        String buyer = order.getBuyer();
        if (buyer == null || buyer.isBlank() || buyer.length() > 50) {
            throw new IllegalArgumentException("구매자 ID를 입력하세요.");
        }
        if (order.getSelno() == null || sales.lockSale(order.getSelno()) == null) {
            throw new IllegalArgumentException("상품을 선택하세요.");
        }
        var sale = sales.selectOne(order.getSelno());
        scope.require(sale.getSchoolId());
        if (sale.getSellerMemberId() != null
                && members.findById(sale.getSellerMemberId())
                .map(Member::isWithdrawn)
                .orElse(false)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "탈퇴한 판매자의 상품은 예약할 수 없습니다.");
        }
        if (!"판매중".equals(sale.getStatus())) {
            throw new IllegalStateException("이미 예약되었거나 완료된 상품입니다.");
        }
        if (order.getMeetingPlace() != null && order.getMeetingPlace().length() > 150) {
            throw new IllegalArgumentException("거래 장소는 150자 이내로 입력하세요.");
        }
        validateCoordinates(order);

        order.setOrderId("campus_" + UUID.randomUUID().toString().replace("-", ""));
        // 예약 시점의 실제 상품 가격을 보관합니다.
        order.setAgreedPrice(sale.getCurrentPrice());
        trades.insert(order);
        sales.statusUpdate(order.getSelno(), "예약중");
        notifications.reservation(order, sale.getSeller(), sale.getName());
    }

    /**
     * RESERVED 거래만 취소하고 상품을 판매중으로 되돌린다. 거래 기록 자체는 남긴다.
     */
    @Transactional
    public void cancel(String id) {
        var found = trades.selectOne(id);
        if (found == null) {
            throw new IllegalArgumentException("거래가 없습니다.");
        }
        sales.lockSale(found.getSelno());
        var order = lockOrder(id);
        if (trades.cancel(id) != 1) {
            throw new IllegalStateException("예약 중인 거래만 취소할 수 있습니다.");
        }
        sales.statusUpdate(order.getSelno(), "판매중");
    }

    /**
     * 대면 물품 전달 뒤 RESERVED → COMPLETED로 바꾸고 상품도 거래완료로 맞춘다.
     */
    @Transactional
    public void complete(String id) {
        var found = trades.selectOne(id);
        if (found == null) {
            throw new IllegalArgumentException("거래가 없습니다.");
        }
        sales.lockSale(found.getSelno());
        var order = lockOrder(id);
        if (trades.complete(id) != 1) {
            throw new IllegalStateException("진행 중인 거래만 완료할 수 있습니다.");
        }
        sales.statusUpdate(order.getSelno(), "거래완료");
    }

    /**
     * 예약 중인 거래의 장소·시간·좌표를 변경한다. 위도·경도는 둘 다 있거나 둘 다 없어야 한다.
     */
    @Transactional
    public void meeting(TradeDto order) {
        lockOrder(order.getOrderId());
        String place = order.getMeetingPlace();
        if (place == null || place.isBlank() || place.length() > 150) {
            throw new IllegalArgumentException("150자 이내의 거래 장소를 선택하세요.");
        }
        validateCoordinates(order);
        if (trades.meeting(order) != 1) {
            throw new IllegalStateException("예약 중인 거래의 장소만 변경할 수 있습니다.");
        }
    }

    private TradeDto lockOrder(String id) {
        var order = trades.lockOne(id);
        if (order == null) {
            throw new IllegalArgumentException("거래가 없습니다.");
        }
        return order;
    }

    private void validateCoordinates(TradeDto order) {
        var latitude = order.getLatitude();
        var longitude = order.getLongitude();
        if ((latitude == null) != (longitude == null)) {
            throw new IllegalArgumentException("위도와 경도는 함께 선택하세요.");
        }
        if (latitude != null
                && (latitude.abs().doubleValue() > 90 || longitude.abs().doubleValue() > 180)) {
            throw new IllegalArgumentException("지도 좌표를 확인하세요.");
        }
    }
}
