package com.catticket.performance.row;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * API-03 の公演の行（06 の 4.1 の findVisibleDetail）。値は管理者の修正を反映したもの（performance_effective）。
 * id は内部の ID（performance.id）で API に出さない。文の項目は原文で、値がなければ null。
 * hasBookingSiteOverride は予約サイトの修正があるか（あれば ADMIN の行を読む。04 の DB-02）。
 */
public record PerformanceDetailRow(long id, String performanceId, String title, LocalDate startDate,
		LocalDate endDate, String genreCode, String castText, String ticketPrice, String scheduleText, String runtime,
		String ageLimit, String posterUrl, boolean openRun, boolean hasAward, boolean hasBookingSiteOverride,
		String venueId, String venueName, String venueAddress, BigDecimal venueLatitude, BigDecimal venueLongitude) {

	/** 会場の座標があるか（P-11） */
	public boolean hasLocation() {
		return venueLatitude != null && venueLongitude != null;
	}

}
