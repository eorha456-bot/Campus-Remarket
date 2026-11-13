package com.campus.remarket.engagement.service;

import com.campus.remarket.campus.service.CampusScope;
import com.campus.remarket.engagement.dao.EngagementDao;
import com.campus.remarket.member.dao.MemberDao;

import java.util.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * 콘텐츠 좋아요와 내 목록의 업무 규칙. 학교 범위·중복을 검증하고 SQL은 EngagementDao에 위임한다.
 */
@Service
public class EngagementService {
    public record Target(String type, long id) {
        public Target {
            if (!Set.of("SALE", "POST", "SHOP", "COMMENT").contains(type) || id < 1)
                throw new IllegalArgumentException("콘텐츠 종류와 번호를 확인하세요.");
        }
    }

    public record State(String type, long id, long likeCount, boolean liked, boolean bookmarked, boolean available) {
    }

    private final EngagementDao dao;
    private final CampusScope scope;
    private final MemberDao members;

    public EngagementService(EngagementDao dao, CampusScope scope, MemberDao members) {
        this.dao = dao;
        this.scope = scope;
        this.members = members;
    }

    public List<State> states(String query, Long memberId) {
        if (query == null || query.isBlank()) return List.of();
        String[] parts = query.split(",", -1);
        if (parts.length > 100) throw new IllegalArgumentException("한 번에 100개까지 조회할 수 있어요.");
        var targets = new LinkedHashSet<Target>();
        for (String part : parts) {
            String[] pair = part.split(":", -1);
            if (pair.length != 2) throw new IllegalArgumentException("콘텐츠 번호를 확인하세요.");
            targets.add(new Target(pair[0], Long.parseLong(pair[1])));
        }
        var found = dao.states(List.copyOf(targets), memberId, scope.id(), scope.admin(), scope.member() == null);
        Map<Target, State> index = new HashMap<>();
        found.forEach(state -> index.put(new Target(state.type(), state.id()), state));
        return targets.stream().map(target -> index.getOrDefault(target, new State(target.type(), target.id(), 0, false, false, false))).toList();
    }

    /**
     * 같은 회원의 동시 요청은 회원 행 잠금으로 직렬화한다. 이전 북마크 요청도 하나의 좋아요로 취급한다.
     */
    @Transactional
    public State set(long memberId, Target target, String kind, boolean active) {
        if (!Set.of("LIKE", "BOOKMARK").contains(kind)) throw new IllegalArgumentException("반응 종류를 확인하세요.");
        members.lockId(memberId);
        if (active) {
            if (dao.visible(target, scope.id(), scope.admin()) != 1)
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "삭제되었거나 공개되지 않은 콘텐츠예요.");
            if (dao.reactions(memberId, target) == 0) dao.insert(memberId, target);
        } else dao.delete(memberId, target);
        return states(target.type() + ":" + target.id(), memberId).getFirst();
    }

    @Transactional
    public void consolidateBookmarks() {
        dao.copyBookmarks();
        dao.deleteBookmarks();
    }

    public Map<String, Object> bookmarks(long memberId, int page, String type) {
        if (page < 0 || page > 100000) throw new IllegalArgumentException("페이지 번호를 확인하세요.");
        if (!type.equals("ALL")) new Target(type, 1);
        long total = dao.countSaved(memberId, type, scope.id(), scope.admin());
        var items = dao.saved(memberId, type, scope.id(), scope.admin(), page * 24);
        return Map.of("items", items, "total", total, "page", page, "pageSize", 24);
    }
}