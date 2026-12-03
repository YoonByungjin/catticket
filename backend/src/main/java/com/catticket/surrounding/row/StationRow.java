package com.catticket.surrounding.row;

import java.math.BigDecimal;

/**
 * 駅の行（06 の 4.2 の findStationsInBounds）。乗り換え駅は路線ごとに1行。nameJa は公式の日本語表記（なければ null）。
 */
public record StationRow(long id, String nameKo, String nameJa, int line, BigDecimal latitude, BigDecimal longitude) {
}
