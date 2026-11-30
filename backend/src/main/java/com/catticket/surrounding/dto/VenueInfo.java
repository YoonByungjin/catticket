package com.catticket.surrounding.dto;

import java.math.BigDecimal;

import com.catticket.common.display.LocalizedText;

/**
 * API-04 の会場（03 の API-04）。住所・座標は値がなければ null。
 */
public record VenueInfo(String venueId, LocalizedText name, LocalizedText address, BigDecimal latitude,
		BigDecimal longitude) {
}
