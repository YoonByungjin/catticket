package com.catticket.performance.dto;

import java.time.LocalDate;
import java.util.List;

import com.catticket.common.display.LocalizedText;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.display.Rating;
import com.catticket.common.display.ReviewItem;
import com.catticket.ranking.dto.RankingBadge;

/**
 * API-03 の応答（03 の API-03）。viewer は一般ユーザーでログインしているときだけ（未ログイン・管理者は null）。
 */
public record PerformanceDetailResponse(String performanceId, LocalizedText title, PerformanceStatus status,
		LocalDate startDate, LocalDate endDate, String genre, VenueDetail venue, LocalizedText cast,
		LocalizedText ticketPrice, LocalizedText schedule, LocalizedText runtime, LocalizedText ageLimit,
		String posterUrl, boolean isOpenRun, boolean hasAward, List<BookingSiteItem> bookingSites, Rating rating,
		boolean reviewOpen, List<RankingBadge> rankings, Viewer viewer) {

	public PerformanceDetailResponse {
		// 配列は値がなくても []（03 の 7.2）
		bookingSites = bookingSites == null ? List.of() : List.copyOf(bookingSites);
		rankings = rankings == null ? List.of() : List.copyOf(rankings);
	}

	/** 会場。hasLocation = false なら画面は API-04 を呼ばない（P-11） */
	public record VenueDetail(String venueId, LocalizedText name, LocalizedText address, boolean hasLocation) {
	}

	/** 予約サイト。name は KOPIS に名前がなければ null（画面の辞書の固定の文言で出す） */
	public record BookingSiteItem(LocalizedText name, String url) {
	}

	/** ログインした一般ユーザーだけの項目（F-19・F-21） */
	public record Viewer(boolean isFavorite, ReviewItem myReview) {
	}

}
