package com.catticket.performance.row;

/**
 * 予約サイトの行（06 の 4.1 の findBookingSites）。名前は原文で、KOPIS に名前がなければ null（05 の 3.3 の 9.）。
 */
public record BookingSiteRow(String name, String url) {
}
