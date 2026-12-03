package com.campus.remarket.freetime.service;

import com.campus.remarket.freetime.dao.FreeTimeDao;
import com.campus.remarket.freetime.dto.FreeSlotDto;
import com.campus.remarket.market.service.SalesService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 학생 공강 시간표 관리와 판매자·구매자 간 겹치는 공강 시간 매칭을 처리한다.
 */
@Service
public class FreeTimeService {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter MEETING_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final Map<Integer, String> DAY_LABELS =
            Map.of(1, "월", 2, "화", 3, "수", 4, "목", 5, "금");

    public record TimeWindow(
            int dayOfWeek,
            String dayLabel,
            int startHour,
            int endHour,
            String label,
            String nextMeetingTime) {}

    public record MyFreeTimeResponse(List<FreeSlotDto> slots, List<TimeWindow> windows) {}

    public record ProductMatchResponse(
            Long saleId,
            boolean freetimeBookingEnabled,
            int mySlotCount,
            int sellerSlotCount,
            List<TimeWindow> sellerWindows,
            List<TimeWindow> overlaps) {}

    public record MatchingProductsResponse(int mySlotCount, List<Long> matchingSaleIds) {}

    private final FreeTimeDao dao;
    private final SalesService sales;

    public FreeTimeService(FreeTimeDao dao, SalesService sales) {
        this.dao = dao;
        this.sales = sales;
    }

    public MyFreeTimeResponse getMyFreeTime(Long memberId) {
        List<FreeSlotDto> slots = dao.findByMember(memberId);
        return new MyFreeTimeResponse(slots, mergeWindows(slots, LocalDateTime.now(SEOUL)));
    }

    @Transactional
    public MyFreeTimeResponse saveMyFreeTime(Long memberId, List<FreeSlotDto> requested) {
        Set<FreeSlotDto> normalized = new LinkedHashSet<>();
        if (requested != null) {
            for (FreeSlotDto slot : requested) {
                if (slot == null || slot.getDayOfWeek() == null || slot.getHourSlot() == null) {
                    throw new IllegalArgumentException("요일과 시간 슬롯을 올바르게 선택해 주세요.");
                }
                int day = slot.getDayOfWeek();
                int hour = slot.getHourSlot();
                if (day < 1 || day > 5 || hour < 9 || hour > 17) {
                    throw new IllegalArgumentException("공강 시간은 월~금, 09시~17시 범위로만 설정할 수 있어요.");
                }
                normalized.add(new FreeSlotDto(day, hour));
            }
        }
        List<FreeSlotDto> sorted =
                normalized.stream()
                        .sorted(
                                Comparator.comparingInt(FreeSlotDto::getDayOfWeek)
                                        .thenComparingInt(FreeSlotDto::getHourSlot))
                        .toList();

        dao.deleteByMember(memberId);
        for (FreeSlotDto slot : sorted) {
            dao.insertSlot(memberId, slot.getDayOfWeek(), slot.getHourSlot());
        }
        return new MyFreeTimeResponse(sorted, mergeWindows(sorted, LocalDateTime.now(SEOUL)));
    }

    public MatchingProductsResponse matchingProducts(Long buyerMemberId, Long schoolId) {
        List<FreeSlotDto> mySlots = dao.findByMember(buyerMemberId);
        if (mySlots.isEmpty() || schoolId == null) {
            return new MatchingProductsResponse(mySlots.size(), List.of());
        }
        return new MatchingProductsResponse(
                mySlots.size(), dao.findMatchingSaleIds(buyerMemberId, schoolId));
    }

    public ProductMatchResponse matchForSale(Long buyerMemberId, Long saleId) {
        var sale = sales.selectOne(saleId);
        List<FreeSlotDto> mySlots = dao.findByMember(buyerMemberId);
        boolean bookingEnabled = !Boolean.FALSE.equals(sale.getFreetimeBookingEnabled());
        Long sellerMemberId = sale.getSellerMemberId();
        if (!bookingEnabled || sellerMemberId == null || sellerMemberId.equals(buyerMemberId)) {
            return new ProductMatchResponse(
                    saleId, bookingEnabled, mySlots.size(), 0, List.of(), List.of());
        }
        List<FreeSlotDto> sellerSlots = dao.findByMember(sellerMemberId);
        LocalDateTime now = LocalDateTime.now(SEOUL);
        List<TimeWindow> sellerWindows = mergeWindows(sellerSlots, now);
        if (mySlots.isEmpty() || sellerSlots.isEmpty()) {
            return new ProductMatchResponse(
                    saleId, true, mySlots.size(), sellerSlots.size(), sellerWindows, List.of());
        }
        Set<FreeSlotDto> sellerSet = Set.copyOf(sellerSlots);
        List<FreeSlotDto> overlapSlots =
                mySlots.stream().filter(sellerSet::contains).toList();
        return new ProductMatchResponse(
                saleId,
                true,
                mySlots.size(),
                sellerSlots.size(),
                sellerWindows,
                mergeWindows(overlapSlots, now));
    }

    static List<TimeWindow> mergeWindows(List<FreeSlotDto> slots, LocalDateTime now) {
        if (slots == null || slots.isEmpty()) {
            return List.of();
        }
        List<TimeWindow> windows = new ArrayList<>();
        for (int day = 1; day <= 5; day++) {
            TreeSet<Integer> hours = new TreeSet<>();
            for (FreeSlotDto s : slots) {
                if (s.getDayOfWeek() != null && s.getDayOfWeek() == day && s.getHourSlot() != null) {
                    hours.add(s.getHourSlot());
                }
            }
            if (hours.isEmpty()) continue;

            Integer start = null;
            Integer prev = null;
            for (int hour : hours) {
                if (start == null) {
                    start = hour;
                    prev = hour;
                } else if (hour == prev + 1) {
                    prev = hour;
                } else {
                    windows.add(toWindow(day, start, prev + 1, now));
                    start = hour;
                    prev = hour;
                }
            }
            if (start != null) {
                windows.add(toWindow(day, start, prev + 1, now));
            }
        }
        return windows;
    }

    private static TimeWindow toWindow(int day, int startHour, int endHour, LocalDateTime now) {
        String dayLabel = DAY_LABELS.getOrDefault(day, "");
        String label = String.format("%s %02d:00~%02d:00", dayLabel, startHour, endHour);
        String nextMeeting = nextUpcomingMeeting(day, startHour, now);
        return new TimeWindow(day, dayLabel, startHour, endHour, label, nextMeeting);
    }

    static String nextUpcomingMeeting(int dayOfWeek, int startHour, LocalDateTime now) {
        DayOfWeek targetDay = DayOfWeek.of(dayOfWeek);
        LocalDate candidateDate = now.toLocalDate();
        int diff = (targetDay.getValue() - candidateDate.getDayOfWeek().getValue() + 7) % 7;
        candidateDate = candidateDate.plusDays(diff);
        LocalDateTime candidate = LocalDateTime.of(candidateDate, LocalTime.of(startHour, 0));
        if (!candidate.isAfter(now.plusMinutes(15))) {
            candidate = candidate.plusWeeks(1);
        }
        return candidate.format(MEETING_FORMAT);
    }
}
