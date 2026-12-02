package com.catticket.ranking.dto;

import java.util.List;

import com.catticket.common.code.PeriodType;
import com.catticket.common.display.Period;

/**
 * API-21 の応答（03 の API-21・9.3）。availability は RisingAvailability の名前。
 * NO_RANKING のとき両方の期間は null、NO_PREVIOUS_RANKING でも previousPeriod は暦から計算した値を入れる。
 */
public record RisingResponse(PeriodType periodType, String genre, String availability, Period currentPeriod,
		Period previousPeriod, List<RisingItem> items) {
}
