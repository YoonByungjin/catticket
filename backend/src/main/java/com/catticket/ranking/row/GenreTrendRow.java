package com.catticket.ranking.row;

import java.math.BigDecimal;

/**
 * 保存したジャンル別トレンドの1行（04 の genre_trend）。share は保存した値（小数第6位）のまま。
 * collect.row.GenreTrendRow とは別（ranking → collect の参照でパッケージが循環するため。06 の 4.4）。
 */
public record GenreTrendRow(String genreCode, long bookingCount, BigDecimal share, String basis) {
}
