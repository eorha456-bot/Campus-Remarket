package com.campus.remarket.shared.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 사용자 입력 텍스트의 비속어 및 중고거래 금지·불법 품목 키워드를 검사한다.
 *
 * <p>공백·특수문자·숫자를 끼워 넣는 단순 우회 입력(예: {@code 씨.발}, {@code 전 자 담 배})도
 * 정규화 비교로 차단하며, 정상 캠퍼스 어휘({@code 시발점}, {@code 전자공학} 등)의 오탐을 방지한다.
 */
@Service
public class ContentModerationService {
    private static final Pattern STRIP_NOISE = Pattern.compile("[\\s\\p{P}\\p{S}0-9]+");

    private static final List<String> SAFE_ALLOWLIST = List.of("시발점");

    private static final Map<String, Pattern> BOUNDARY_PROHIBITED_CATEGORIES =
            Map.of(
                    "무기·위험물", Pattern.compile("(?<![가-힣])(도검|총기|실탄)(류|판매|거래)?(?![가-힣])"),
                    "담배·주류", Pattern.compile("(?<![가-힣])양주(판매|거래)?(?![가-힣])"),
                    "위조품·불법복제", Pattern.compile("(?<![가-힣])가품(판매|거래)?(?![가-힣])"));

    private static final List<String> PROFANITY_TERMS =
            List.of(
                    "씨발",
                    "시발",
                    "씨팔",
                    "시팔",
                    "씨바",
                    "시바새끼",
                    "병신",
                    "븅신",
                    "빙신",
                    "개새끼",
                    "개새",
                    "개자식",
                    "개년",
                    "개놈",
                    "미친놈",
                    "미친년",
                    "미친새끼",
                    "지랄",
                    "존나",
                    "좆",
                    "썅",
                    "쌍년",
                    "쌍놈",
                    "느금마",
                    "니애미",
                    "창녀",
                    "걸레년",
                    "호로새끼",
                    "ㅅㅂ",
                    "ㅆㅂ",
                    "ㅂㅅ",
                    "ㅈㄹ",
                    "ㅄ",
                    "ㄲㅈ",
                    "fuck",
                    "shit",
                    "bitch",
                    "bastard",
                    "asshole");

    private static final Map<String, List<String>> PROHIBITED_LISTING_CATEGORIES =
            createProhibitedCategories();

    private static Map<String, List<String>> createProhibitedCategories() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put(
                "담배·주류",
                List.of(
                        "담배",
                        "전자담배",
                        "아이코스",
                        "릴하이브리드",
                        "액상니코틴",
                        "니코틴",
                        "소주판매",
                        "맥주판매",
                        "주류판매",
                        "와인판매",
                        "위스키"));
        map.put(
                "의약품·마약류",
                List.of(
                        "전문의약품",
                        "처방약",
                        "수면제",
                        "식욕억제제",
                        "항생제",
                        "향정신성",
                        "마약",
                        "대마초",
                        "필로폰",
                        "케타민",
                        "졸피뎀",
                        "프로포폴"));
        map.put(
                "위조품·불법복제",
                List.of(
                        "짝퉁",
                        "레플리카",
                        "미러급",
                        "이미테이션",
                        "위조품",
                        "불법복제",
                        "크랙판",
                        "해킹툴"));
        map.put(
                "무기·위험물",
                List.of("가스총", "전기충격기", "테이저건", "최루스프레이", "불법무기", "불법도검"));
        map.put(
                "개인정보·학사부정",
                List.of(
                        "계정판매",
                        "아이디판매",
                        "주민등록증",
                        "학생증판매",
                        "대리시험",
                        "대리출석",
                        "과제대행",
                        "시험지유출"));
        return Map.copyOf(map);
    }

    /**
     * 비속어 포함 여부를 검사한다. null·공백 입력은 통과시킨다.
     */
    public void requireCleanText(String text, String fieldLabel) {
        if (text == null || text.isBlank()) return;
        String normalized = normalize(text);
        if (normalized.isEmpty()) return;
        for (String term : PROFANITY_TERMS) {
            if (normalized.contains(term)) {
                throw new IllegalArgumentException(
                        fieldLabel + "에 부적절한 표현(비속어)이 포함되어 등록할 수 없습니다.");
            }
        }
    }

    /**
     * 중고거래 판매글 제목·설명에 거래 금지·불법 품목 키워드가 포함되어 있는지 검사한다.
     */
    public void requireSafeListing(String title, String detail) {
        String combined = (title == null ? "" : title) + " " + (detail == null ? "" : detail);
        if (combined.isBlank()) return;
        for (var entry : BOUNDARY_PROHIBITED_CATEGORIES.entrySet()) {
            if (entry.getValue().matcher(combined).find()) {
                throw new IllegalArgumentException(
                        "안전한 캠퍼스 거래를 위해 거래 금지·불법 품목("
                                + entry.getKey()
                                + ")은 등록할 수 없습니다.");
            }
        }
        String normalized = normalize(combined);
        if (normalized.isEmpty()) return;
        for (var entry : PROHIBITED_LISTING_CATEGORIES.entrySet()) {
            for (String keyword : entry.getValue()) {
                if (normalized.contains(keyword)) {
                    throw new IllegalArgumentException(
                            "안전한 캠퍼스 거래를 위해 거래 금지·불법 품목("
                                    + entry.getKey()
                                    + ")은 등록할 수 없습니다.");
                }
            }
        }
    }

    private String normalize(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (String safe : SAFE_ALLOWLIST) {
            lower = lower.replace(safe, "");
        }
        return STRIP_NOISE.matcher(lower).replaceAll("");
    }
}
