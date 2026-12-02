package com.catticket.ranking.dto;

import java.math.BigDecimal;

/**
 * API-22 の items の1つ。share は % を小数第1位に HALF_UP で丸めた値（03 の API-22）。
 */
public record GenreTrendItem(String genre, long bookingCount, BigDecimal share) {
}
