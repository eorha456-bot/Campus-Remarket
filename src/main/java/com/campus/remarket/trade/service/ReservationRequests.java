package com.campus.remarket.trade.service;


import com.campus.remarket.trade.dto.TradeDto;

import org.springframework.http.HttpStatus;
import com.campus.remarket.trade.dao.ReservationDao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * 예약 요청의 멱등성 처리. 구매자와 요청 키별 입력·응답을 저장하여 네트워크 재시도가 새 예약을 만들지 않도록 한다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
public class ReservationRequests {
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9._:-]{1,80}");
    private final TradeService trades;
    private final ReservationDao dao;
    private final ObjectMapper json;

    public ReservationRequests(TradeService trades, ReservationDao dao, ObjectMapper json) {
        this.trades = trades;
        this.dao = dao;
        this.json = json;
    }

    /**
     * 같은 구매자가 같은 키·내용으로 재요청하면 최초 응답을 반환한다.
     * 키를 재사용하며 내용을 바꾸면 409를 반환한다. 학생 행 잠금으로 동시 요청도 직렬화한다.
     */
    @Transactional
    public TradeDto reserve(long memberId, String key, TradeDto request) {
        if (key == null) {
            return create(request); // 요청 키가 없는 기존 폼 요청도 지원한다.
        }
        if (!KEY.matcher(key).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "예약 요청 키 형식이 올바르지 않습니다.");
        }
        // 학생은 예약 전에 이미 존재한다. 서로 다른 상품에 같은 키가 동시에 사용되어도 잠금이 겹친다.
        if (dao.lockBuyer(memberId) == null) throw new IllegalStateException("학생 회원 연결을 확인해 주세요.");
        String payload =
                json.writeValueAsString(
                        Arrays.asList(
                                request.getSelno(),
                                request.getMeetingPlace(),
                                request.getMeetingTime(),
                                decimal(request.getLatitude()),
                                decimal(request.getLongitude())));
        var saved = dao.find(memberId, key);
        if (saved != null) {
            if (!saved.payload().equals(payload)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "같은 예약 요청 키에 다른 내용이 전달됐습니다.");
            }
            return json.readerFor(TradeDto.class)
                    .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(saved.response());
        }
        var response = create(request);
        dao.insert(memberId, key, payload, response.getOrderId(), json.writeValueAsString(response));
        return response;
    }

    private TradeDto create(TradeDto request) {
        trades.insert(request);
        return trades.selectOne(request.getOrderId());
    }

    private static String decimal(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toString();
    }

}
