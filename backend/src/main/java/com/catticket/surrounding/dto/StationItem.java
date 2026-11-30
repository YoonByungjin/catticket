package com.catticket.surrounding.dto;

import com.catticket.common.display.LocalizedText;

/**
 * 500m 以内の駅（03 の 8.2）。距離は四捨五入した m。
 */
public record StationItem(LocalizedText name, int line, int distanceMeters) {
}
