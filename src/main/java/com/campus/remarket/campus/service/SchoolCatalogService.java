package com.campus.remarket.campus.service;


import com.campus.remarket.member.model.School;
import com.campus.remarket.member.dao.SchoolDao;

import org.springframework.http.HttpStatus;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

/**
 * 서비스 학교 목록과 학교 정보 변경을 관리한다. 학교 소속 회원 수와 version으로 삭제·동시 수정 조건을 확인한다.
 *
 * <p>업무 규칙을 변경할 때의 진입점이다. @Transactional 메서드는 DB 변경을 하나의 작업으로 묶는다.
 */
@Service
public class SchoolCatalogService {
    public record Input(
            String name,
            String region,
            String address,
            BigDecimal latitude,
            BigDecimal longitude,
            String emailDomain,
            String photo,
            String mapImage,
            Long version) {
    }

    public record View(
            Long id,
            String name,
            String region,
            String address,
            BigDecimal latitude,
            BigDecimal longitude,
            String emailDomain,
            String photo,
            String mapImage,
            String campusCode,
            Long version,
            long members) {
    }

    private final SchoolDao schools;
    private final SchoolImages images;


    public SchoolCatalogService(SchoolDao schools, SchoolImages images) {
        this.schools = schools;
        this.images = images;

    }

    public View view(School s) {
        return view(s, schools.countMembers(s.getId()));
    }

    private View view(School s, long memberCount) {
        return new View(
                s.getId(),
                s.getName(),
                s.getRegion(),
                s.getAddress(),
                s.getLatitude(),
                s.getLongitude(),
                s.getEmailDomain(),
                s.getPhoto(),
                s.getMapImage(),
                s.getCampusCode(),
                s.getVersion(),
                memberCount);
    }

    public List<View> list() {
        var counts = new HashMap<Long, Long>();
        for (var row : schools.memberCounts()) {
            counts.put(row.schoolId(), row.count());
        }
        return schools.findAllByOrderByNameAsc().stream()
                .map(s -> view(s, counts.getOrDefault(s.getId(), 0L)))
                .toList();
    }

    private String text(String s, int max, boolean required) {
        String v = Objects.toString(s, "").strip();
        if (required && v.isBlank() || v.length() > max)
            throw new IllegalArgumentException("학교명·주소·지역 입력 길이를 확인하세요.");
        return v;
    }

    public static String domains(String value) {
        String input = Objects.toString(value, "").strip().toLowerCase(Locale.ROOT);
        if (input.isEmpty() || input.length() > 100)
            throw new IllegalArgumentException("학교 인증용 이메일 도메인을 100자 이내로 입력하세요.");
        var result = new LinkedHashSet<String>();
        for (String part : input.split(",", -1)) {
            String d = part.strip();
            if (!d.matches("(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}"))
                throw new IllegalArgumentException("이메일 주소가 아닌 도메인만 입력하세요. 예: inha.edu,inha.ac.kr");
            result.add(d);
        }
        return String.join(",", result);
    }

    @Transactional
    public View save(Long id, Input in) {
        String name = text(in.name(), 50, true),
                address = text(in.address(), 200, true),
                region = text(in.region(), 50, false);
        if (region.isEmpty()) region = address.substring(0, Math.min(50, address.length()));
        AddressLocator.validate(in.latitude(), in.longitude());
        if (in.latitude() == null) throw new IllegalArgumentException("학교의 위도·경도를 함께 입력하세요.");
        String domain = domains(in.emailDomain()),
                photo = images.validate(in.photo()),
                map = images.validate(in.mapImage());
        School school;
        if (id == null) {
            school = new School(name, region, domain);
            school.campus(
                    switch (name) {
                        case "인하대학교" -> "INHA";
                        case "인천대학교" -> "INU";
                        case "청운대학교 인천캠퍼스" -> "CHUNGWOON";
                        default -> null;
                    });
        } else {
            school =
                    schools.lockById(id)
                            .orElseThrow(
                                    () ->
                                            new ResponseStatusException(
                                                    HttpStatus.NOT_FOUND, "학교가 없습니다."));
            if (!Objects.equals(school.getVersion(), in.version()))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "학교 정보가 변경되었습니다. 새로고침하세요.");
        }
        school.update(name, region, domain, address, in.latitude(), in.longitude(), photo, map);
        school = schools.save(school);
        schools.updateBoardSchoolName(school);
        schools.updateBoardCommentSchoolName(school);
        schools.updateShopReviewSchoolName(school);
        return view(school);
    }

    @Transactional
    public void delete(long id, Long version) {
        var school =
                schools.lockById(id)
                        .orElseThrow(
                                () ->
                                        new ResponseStatusException(
                                                HttpStatus.NOT_FOUND, "학교가 없습니다."));
        if (!Objects.equals(school.getVersion(), version))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "학교 정보가 변경되었습니다. 새로고침하세요.");
        long used = schools.countUsages(id);
        if (used > 0)
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "회원·게시글·가게에서 사용 중인 학교는 삭제할 수 없습니다.");
        schools.delete(school);

    }
}
