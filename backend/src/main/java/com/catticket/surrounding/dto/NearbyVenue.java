package com.catticket.surrounding.dto;

import java.math.BigDecimal;
import java.util.List;

import com.catticket.common.display.LocalizedText;
import com.catticket.common.display.PerformanceSummary;

/**
 * API-05 の会場（03 の API-05）。距離は現在地から（四捨五入した m）。公演は公開中のものが1件以上で、並び順は API-01 と同じ。
 */
public record NearbyVenue(String venueId, LocalizedText name, BigDecimal latitude, BigDecimal longitude,
		int distanceMeters, List<PerformanceSummary> performances) {

	public NearbyVenue {
		performances = performances == null ? List.of() : List.copyOf(performances);
	}

}
