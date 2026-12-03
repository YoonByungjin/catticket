package com.catticket.surrounding.dto;

import java.util.List;

/**
 * API-05 の応答（03 の API-05）。会場・駅・コインロッカーはすべて現在地から 500m 以内。ページはない。
 */
public record LocationSurroundingsResponse(List<NearbyVenue> venues, List<StationItem> stations,
		List<LockerItem> lockers) {
}
