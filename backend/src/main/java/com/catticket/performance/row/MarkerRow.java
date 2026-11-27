package com.catticket.performance.row;

import java.math.BigDecimal;

/**
 * API-02 の地図の印の行（会場ごとに1行。06 の 4.1 の findMarkers）。会場名は原文。
 */
public record MarkerRow(String venueId, String name, BigDecimal latitude, BigDecimal longitude,
		long performanceCount) {
}
