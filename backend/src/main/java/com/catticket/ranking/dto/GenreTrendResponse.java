package com.catticket.ranking.dto;

import java.util.List;

import com.catticket.common.display.Period;

/**
 * API-22 の応答（03 の API-22）。データがなければ period・basis は null、items は []。basis は SEOUL / NATIONAL。
 */
public record GenreTrendResponse(Period period, String basis, List<GenreTrendItem> items) {
}
