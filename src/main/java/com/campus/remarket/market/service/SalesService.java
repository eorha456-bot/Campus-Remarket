package com.campus.remarket.market.service;

import com.campus.remarket.campus.service.CampusScope;

import com.campus.remarket.market.dao.SalesDao;
import com.campus.remarket.member.dao.StudentDao;
import com.campus.remarket.market.dto.SalesDto;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 판매글의 등록·수정·삭제, 할인과 끌어올리기를 처리한다. 학교 공개 범위와 거래 진행 상태를 검사한 뒤 MyBatis 저장소를 호출한다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
public class SalesService {
    private final SalesDao dao;
    private final CampusScope scope;
    private final StudentDao students;

    public SalesService(SalesDao dao, StudentDao students, CampusScope scope) {
        this.dao = dao;
        this.students = students;
        this.scope = scope;
    }

    /**
     * 비로그인·관리자는 공개 목록, 로그인한 일반 회원은 소속 학교 상품 목록을 조회한다.
     */
    public List<SalesDto> selectAll() {
        var viewer = scope.member();
        var sales = dao.selectAll();
        if (viewer == null || viewer.isAdmin()) {
            return sales;
        }
        Long schoolId = scope.id();
        return sales.stream().filter(sale -> schoolId.equals(sale.getSchoolId())).toList();
    }

    public SalesDto selectOne(Long id) {
        var dto = dao.selectOne(id);
        if (dto == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "판매글을 찾을 수 없습니다.");
        if (scope.member() != null) scope.require(dto.getSchoolId());
        return dto;
    }

    private void validate(SalesDto dto) {
        requireText(dto.getSeller(), "판매자 ID");
        requireText(dto.getCategory(), "카테고리");
        requireText(dto.getName(), "상품명");
        if (dto.getOprice() == null || dto.getOprice() < 0 || dto.getOprice() > 99999999)
            throw new IllegalArgumentException("표시가는 0~99,999,999원으로 입력하세요.");
        if (dto.getBuyprice() != null && dto.getBuyprice() < 0
                || dto.getWishprice() != null && dto.getWishprice() < 0)
            throw new IllegalArgumentException("구입가·희망 매가는 음수일 수 없습니다.");
        if (dto.getLocation() == null || dto.getLocation().isBlank())
            dto.setLocation(scope.school().getName());
        dto.setIcon("book");
    }

    private void requireText(String value, String label) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(label + "을 입력하세요.");
    }

    /**
     * 학교를 세션 기준으로 지정하고 판매자와 회원의 연결을 검증한 뒤 상품을 등록한다.
     */
    @Transactional
    public void insert(SalesDto dto) {
        dto.setSchoolId(scope.id());
        validate(dto);
        var student = students.selectOne(dto.getSeller());
        if (dto.getSellerMemberId() != null
                && (student == null || !dto.getSellerMemberId().equals(student.getMemberId())))
            throw new IllegalArgumentException("판매자와 회원 연결이 일치하지 않습니다.");
        if (student != null) dto.setSellerMemberId(student.getMemberId());
        dao.insert(dto);
    }

    /**
     * 상품을 잠그고 수정한다. 예약·완료 또는 할인 중에는 합의 가격과의 충돌을 피하도록 원가 변경을 막는다.
     */
    @Transactional
    public void update(SalesDto dto) {
        validate(dto);
        dao.lockSale(dto.getSelno());
        var existing = selectOne(dto.getSelno());
        boolean priceChanged = !existing.getOprice().equals(dto.getOprice());
        boolean onSale = "판매중".equals(existing.getStatus());
        boolean discountActive =
                existing.getDiscount() != null
                        && existing.getDiscount() > 0
                        && existing.getEndtime() != null
                        && existing.getEndtime().isAfter(LocalDateTime.now());
        if (priceChanged && (!onSale || discountActive)) {
            throw new IllegalStateException("예약·완료 또는 할인 중인 글의 가격은 변경할 수 없습니다.");
        }
        dao.update(dto);
    }

    /**
     * 거래 기록이 없는 상품만 삭제한다. 예약·후기의 참조를 끊지 않도록 기록이 있으면 거부한다.
     */
    @Transactional
    public void delete(Long id) {
        dao.lockSale(id);
        selectOne(id);
        if (dao.orderCount(id) > 0) throw new IllegalStateException("거래 기록이 있는 글은 삭제할 수 없습니다.");
        dao.delete(id);
    }

    /**
     * 1~99% 할인을 시작한다. 적용 후 가격이 1원 이상이고 판매 중이며 기존 할인이 끝난 상품만 허용한다.
     */
    @Transactional
    public void startDiscount(Long id, int rate) {
        SalesDto dto = selectOne(id);
        if (rate < 1 || rate > 99) throw new IllegalArgumentException("할인율은 1~99% 정수입니다.");
        if ((long) dto.getOprice() * (100 - rate) / 100 < 1)
            throw new IllegalArgumentException("할인 후 가격은 1원 이상이어야 합니다.");
        if (dao.discountStart(id, rate) != 1)
            throw new IllegalStateException("판매 중인 글만 할인할 수 있고, 진행 중인 할인은 연장할 수 없습니다.");
    }

    /**
     * 판매 중인 상품의 할인을 종료한다. 이미 저장된 거래의 합의 가격은 바꾸지 않는다.
     */
    @Transactional
    public void endDiscount(Long id) {
        selectOne(id);
        if (dao.discountEnd(id) != 1) throw new IllegalStateException("판매 중인 글만 할인 종료할 수 있습니다.");
    }

    /**
     * 판매 중인 글을 목록 위로 올린다. 최근 24시간 안의 중복 끌어올리기는 SQL 조건으로 차단한다.
     */
    @Transactional
    public void bump(Long id) {
        selectOne(id);
        if (dao.bump(id) != 1)
            throw new IllegalStateException("판매 중이며 최근 24시간 내 끌어올리지 않은 글만 가능합니다.");
    }
}
