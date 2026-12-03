package com.catticket.performance.dto;

import java.math.BigDecimal;

import com.catticket.common.display.LocalizedText;

/**
 * API-02 の印（会場ごとに1つ。03 の API-02）。
 */
public record MarkerItem(String venueId, LocalizedText name, BigDecimal latitude, BigDecimal longitude,
		int performanceCount) {
}
