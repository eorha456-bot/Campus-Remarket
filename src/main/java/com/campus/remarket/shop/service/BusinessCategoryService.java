package com.campus.remarket.shop.service;

import com.campus.remarket.shop.dao.BusinessCategoryDao;

import java.util.List;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * 업종 분류 관리. 행 잠금과 버전 검사 후 분류명·가게 업종명을 같은 트랜잭션에서 갱신한다.
 */
@Service
public class BusinessCategoryService {
    public record Category(long id, String name, long version, long shops) {
    }

    private final BusinessCategoryDao dao;

    public BusinessCategoryService(BusinessCategoryDao dao) {
        this.dao = dao;
    }

    public List<Category> list() {
        return dao.list();
    }

    public void require(String name) {
        if (name == null || dao.lockByName(name.strip()) == null)
            throw new IllegalArgumentException("등록된 업종을 선택해 주세요. 목록을 새로고침하세요.");
    }

    @Transactional
    public void save(Long id, String name, Long version) {
        if (name == null || name.strip().isEmpty() || name.strip().length() > 50)
            throw new IllegalArgumentException("업종명은 1~50자로 입력하세요.");
        name = name.strip();
        if (id == null) {
            dao.insert(name);
            return;
        }
        Category old = locked(id, version);
        dao.update(id, name);
        dao.renameShops(name, old.name());
    }

    @Transactional
    public void delete(long id, Long version) {
        Category old = locked(id, version);
        if (dao.countShops(old.name()) > 0) throw error(409, "가게에서 사용 중인 업종은 삭제할 수 없습니다. 가게 업종을 먼저 변경하세요.");
        dao.delete(id);
    }

    private Category locked(long id, Long version) {
        Category category = dao.lockById(id);
        if (category == null) throw error(404, "업종이 없습니다.");
        if (!Objects.equals(category.version(), version)) throw error(409, "업종이 변경되었습니다. 새로고침하세요.");
        return category;
    }

    private ResponseStatusException error(int code, String message) {
        return new ResponseStatusException(HttpStatus.valueOf(code), message);
    }
}