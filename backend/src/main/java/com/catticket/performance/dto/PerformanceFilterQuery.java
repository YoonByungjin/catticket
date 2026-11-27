package com.catticket.performance.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;

import org.springframework.format.annotation.DateTimeFormat;

import com.catticket.common.code.Genre;
import com.catticket.common.code.Lang;
import com.catticket.common.code.SeoulDistrict;
import com.catticket.common.db.Likes;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.text.Texts;
import com.catticket.common.validation.CodePointLength;
import com.catticket.common.validation.NoControlChars;
import com.catticket.common.validation.OneOf;
import com.catticket.common.validation.OneOfEnum;
import com.catticket.common.validation.PerformanceFilterFields;
import com.catticket.common.validation.ValidPerformanceFilter;
import com.catticket.performance.row.PerformanceCondition;

/**
 * API-01・02 の検索の条件のクエリ（03 の 4.1・8.1。06 の 4.1）。
 */
@ValidPerformanceFilter
public record PerformanceFilterQuery(
		@OneOf({ "ko", "ja" }) String lang,
		@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
		List<@OneOfEnum(SeoulDistrict.class) String> district,
		@DecimalMin(value = "-90", message = "RANGE") @DecimalMax(value = "90", message = "RANGE") BigDecimal swLat,
		@DecimalMin(value = "-180", message = "RANGE") @DecimalMax(value = "180", message = "RANGE") BigDecimal swLng,
		@DecimalMin(value = "-90", message = "RANGE") @DecimalMax(value = "90", message = "RANGE") BigDecimal neLat,
		@DecimalMin(value = "-180", message = "RANGE") @DecimalMax(value = "180", message = "RANGE") BigDecimal neLng,
		@Pattern(regexp = "^[A-Za-z0-9]+$", message = "FORMAT") String venueId,
		List<@OneOfEnum(Genre.class) String> genre,
		List<@OneOf({ "ongoing", "upcoming" }) String> status,
		@CodePointLength(max = 100) @NoControlChars String keyword) implements PerformanceFilterFields {

	public PerformanceFilterQuery {
		// 繰り返しのクエリの同じ値は1つとみなす（03 の 7.1）
		district = distinct(district);
		genre = distinct(genre);
		status = distinct(status);
		// 前後の空白を除いて 0 文字なら指定なし（03 の API-01）
		keyword = Texts.stripToNull(keyword);
	}

	private static List<String> distinct(List<String> values) {
		return values == null ? List.of() : List.copyOf(new LinkedHashSet<>(values));
	}

	public Lang toLang() {
		return "ja".equals(lang) ? Lang.JA : Lang.KO;
	}

	/** 入力チェックの後に呼ぶ（status は ongoing / upcoming だけになっている） */
	public PerformanceCondition toCondition(LocalDate today) {
		List<PerformanceStatus> statuses = status.stream()
			.map(s -> PerformanceStatus.valueOf(s.toUpperCase(Locale.ROOT)))
			.toList();
		return new PerformanceCondition(today, from, to, district, swLat, swLng, neLat, neLng, venueId, genre,
				statuses, Likes.contains(keyword), toLang(), null, null);
	}

}
