package com.campus.remarket.freetime.dto;

import java.util.Objects;

/**
 * 학생 공강 시간표의 1시간 슬롯(월~금: 1~5, 09:00~17:00 시작 시각: 9~17).
 */
public class FreeSlotDto {
    private Integer dayOfWeek;
    private Integer hourSlot;

    public FreeSlotDto() {}

    public FreeSlotDto(Integer dayOfWeek, Integer hourSlot) {
        this.dayOfWeek = dayOfWeek;
        this.hourSlot = hourSlot;
    }

    public Integer getDayOfWeek() {
        return dayOfWeek;
    }

    public void setDayOfWeek(Integer dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
    }

    public Integer getHourSlot() {
        return hourSlot;
    }

    public void setHourSlot(Integer hourSlot) {
        this.hourSlot = hourSlot;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FreeSlotDto that)) return false;
        return Objects.equals(dayOfWeek, that.dayOfWeek)
                && Objects.equals(hourSlot, that.hourSlot);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dayOfWeek, hourSlot);
    }
}
