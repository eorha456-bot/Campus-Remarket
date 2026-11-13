package com.campus.remarket.shop.service;

import com.campus.remarket.campus.service.CampusScope;

import com.campus.remarket.shop.dao.ShopDao;
import com.campus.remarket.shop.dto.ShopDto;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * 가게의 기본 조회·등록·수정·삭제를 처리한다. 입력값을 검증하고 ShopDao를 호출한다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
public class ShopService {
    private final ShopDao dao;
    private final CampusScope scope;

    public ShopService(ShopDao dao, CampusScope scope) {
        this.dao = dao;
        this.scope = scope;
    }

    public List<ShopDto> selectAll() {
        return dao.selectAll().stream().filter(x -> scope.visible(x.getSchoolId())).toList();
    }

    public ShopDto selectOne(Long id) {
        var dto = dao.selectOne(id);
        if (dto == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "가게을 찾을 수 없습니다.");
        scope.require(dto.getSchoolId());
        return dto;
    }

    private void validate(ShopDto dto) {
        requireText(dto.getShopname(), "가게명");
        if (dto.getStatus() == null || dto.getStatus().isBlank()) dto.setStatus("영업종료");
        if (!List.of("영업중", "혼잡", "영업종료", "휴무").contains(dto.getStatus()))
            throw new IllegalArgumentException("가게 상태를 확인하세요.");
    }

    private void requireText(String value, String label) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(label + "을 입력하세요.");
    }

    @Transactional
    public void insert(ShopDto dto) {
        if (dto.getSchoolId() == null) dto.setSchoolId(scope.id());
        validate(dto);
        dao.insert(dto);
    }

    @Transactional
    public void update(ShopDto dto) {
        validate(dto);
        selectOne(dto.getShopId());
        dao.update(dto);
    }

    @Transactional
    public void delete(Long id) {
        selectOne(id);
        dao.delete(id);
    }
}
