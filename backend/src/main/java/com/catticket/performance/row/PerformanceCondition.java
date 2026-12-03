package com.catticket.performance.row;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.catticket.common.code.Lang;
import com.catticket.common.display.PerformanceStatus;

/**
 * 公演の検索の条件（API-01・02。03 の 4.1。06 の 4.1）。PerformanceMapper の SQL に渡す。
 * 指定のない条件は null（リストは空）。{@code keywordLike} は {@code Likes.contains} 済み。
 * {@code limit}・{@code offset} は API-01 だけで使い、API-02 は null。
 */
public record PerformanceCondition(LocalDate today, LocalDate from, LocalDate to, List<String> districts,
		BigDecimal swLat, BigDecimal swLng, BigDecimal neLat, BigDecimal neLng, String venueId, List<String> genres,
		List<PerformanceStatus> statuses, String keywordLike, Lang lang, Integer limit, Integer offset) {

	public PerformanceCondition {
		districts = districts == null ? List.of() : List.copyOf(districts);
		genres = genres == null ? List.of() : List.copyOf(genres);
		statuses = statuses == null ? List.of() : List.copyOf(statuses);
	}

	/** API-01 のページの位置を付けた同じ条件（count と search で条件を食い違わせないため） */
	public PerformanceCondition withPage(int pageLimit, int pageOffset) {
		return new PerformanceCondition(today, from, to, districts, swLat, swLng, neLat, neLng, venueId, genres,
				statuses, keywordLike, lang, pageLimit, pageOffset);
	}

	// 以下は Mapper XML の <if> から _parameter.xxx() で呼ぶ（条件の判定を Java の側にまとめる）

	public boolean hasDistricts() {
		return !districts.isEmpty();
	}

	public boolean hasGenres() {
		return !genres.isEmpty();
	}

	public boolean hasStatuses() {
		return !statuses.isEmpty();
	}

	/** 地図の範囲は 4 つそろったときだけ条件にする（そろわない入力は検査で 400） */
	public boolean hasBounds() {
		return swLat != null && swLng != null && neLat != null && neLng != null;
	}

	/** lang = ja のときだけ翻訳した公演名でも探す（03 の 4.1） */
	public boolean searchesTranslation() {
		return keywordLike != null && lang == Lang.JA;
	}

}
