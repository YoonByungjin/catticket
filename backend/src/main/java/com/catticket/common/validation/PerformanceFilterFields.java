package com.catticket.common.validation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * {@link ValidPerformanceFilter} が調べる項目（API-01・02 の検索の条件。03 の 4.1・8.1）。
 * {@code common} は機能パッケージに依存しない（06 の 2.2）ので、検査はこの形を通して行い、
 * {@code performance.dto.PerformanceFilterQuery} がこれを実装する。
 */
public interface PerformanceFilterFields {

	LocalDate from();

	LocalDate to();

	List<String> district();

	BigDecimal swLat();

	BigDecimal swLng();

	BigDecimal neLat();

	BigDecimal neLng();

	String venueId();

}
