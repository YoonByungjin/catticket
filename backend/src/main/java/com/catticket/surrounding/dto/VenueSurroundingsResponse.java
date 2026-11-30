package com.catticket.surrounding.dto;

import java.util.List;

/**
 * API-04 の応答（03 の API-04）。座標がなければ hasLocation = false で、駅・ロッカーは []（P-11）。
 */
public record VenueSurroundingsResponse(VenueInfo venue, boolean hasLocation, List<StationItem> stations,
		List<LockerItem> lockers) {
}
