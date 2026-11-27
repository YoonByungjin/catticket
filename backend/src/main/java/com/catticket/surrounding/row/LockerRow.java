package com.catticket.surrounding.row;

/**
 * コインロッカーの行（06 の 4.2 の findLockersByStationIds）。距離は属する駅の座標で決める（03 の 4.5）。
 */
public record LockerRow(long stationId, String locationText) {
}
