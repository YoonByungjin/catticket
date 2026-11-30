package com.catticket.surrounding.dto;

import com.catticket.common.display.LocalizedText;

/**
 * 500m 以内のコインロッカー（03 の 8.2）。距離は属する駅の座標で決める。
 */
public record LockerItem(LocalizedText stationName, int line, LocalizedText location, int distanceMeters) {
}
