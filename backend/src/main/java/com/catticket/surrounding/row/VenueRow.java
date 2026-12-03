package com.catticket.surrounding.row;

import java.math.BigDecimal;

/**
 * API-04 の会場（06 の 4.2 の findVenue）。名前・住所は原文。座標がなければ緯度・経度とも null（P-11）。
 */
public record VenueRow(String venueId, String name, String address, BigDecimal latitude, BigDecimal longitude) {

	public boolean hasLocation() {
		return latitude != null && longitude != null;
	}

}
