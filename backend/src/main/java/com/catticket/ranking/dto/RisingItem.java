package com.catticket.ranking.dto;

import com.catticket.common.display.PerformanceSummary;

/**
 * API-21 の items の1つ。rank は現在の期間の振り直した順位、movement は NEW / UP / NONE、rise は UP のときだけ値がある（03 の API-21）。
 */
public record RisingItem(int rank, String movement, Integer rise, PerformanceSummary performance) {
}
