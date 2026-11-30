package com.catticket.surrounding.dto;

import java.math.BigDecimal;

import com.catticket.common.display.LocalizedText;

/**
 * 500m 以内の駅（03 の 8.2）。距離は四捨五入した m。座標は地図の駅の印に使う（station の値のまま。M-8）。
 */
public record StationItem(LocalizedText name, int line, int distanceMeters, BigDecimal latitude,
		BigDecimal longitude) {
}
