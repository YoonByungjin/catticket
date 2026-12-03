package com.catticket.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

import com.catticket.performance.dto.PerformanceFilterQuery;

/**
 * API-01・02 の条件の組み合わせ（03 の 4.1・8.1。06 の 3.3）。
 */
class ValidPerformanceFilterTest {

	private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

	private static final BigDecimal SW_LAT = new BigDecimal("37.50");

	private static final BigDecimal SW_LNG = new BigDecimal("126.90");

	private static final BigDecimal NE_LAT = new BigDecimal("37.60");

	private static final BigDecimal NE_LNG = new BigDecimal("127.10");

	private static PerformanceFilterQuery query(LocalDate from, LocalDate to, List<String> district, BigDecimal swLat,
			BigDecimal swLng, BigDecimal neLat, BigDecimal neLng, String venueId) {
		return new PerformanceFilterQuery(null, from, to, district, swLat, swLng, neLat, neLng, venueId, null, null,
				null);
	}

	private static Set<String> errors(PerformanceFilterQuery q) {
		return VALIDATOR.validate(q)
			.stream()
			.map(v -> v.getPropertyPath() + ":" + v.getMessage())
			.collect(Collectors.toSet());
	}

	@Test
	void noConditionIsValid() {
		assertThat(errors(query(null, null, null, null, null, null, null, null))).isEmpty();
	}

	@Test
	void eachPlaceAloneIsValid() {
		assertThat(errors(query(null, null, List.of("종로구"), null, null, null, null, null))).isEmpty();
		assertThat(errors(query(null, null, null, SW_LAT, SW_LNG, NE_LAT, NE_LNG, null))).isEmpty();
		assertThat(errors(query(null, null, null, null, null, null, null, "FC001247"))).isEmpty();
	}

	@Test
	void fromAfterToIsDateOrderOnTo() {
		LocalDate d = LocalDate.of(2026, 11, 5);
		assertThat(errors(query(d.plusDays(1), d, null, null, null, null, null, null))).containsExactly("to:DATE_ORDER");
		// 同じ日・片方だけは通す
		assertThat(errors(query(d, d, null, null, null, null, null, null))).isEmpty();
		assertThat(errors(query(d, null, null, null, null, null, null, null))).isEmpty();
		assertThat(errors(query(null, d, null, null, null, null, null, null))).isEmpty();
	}

	@Test
	void placesTogetherAreConflictOnEach() {
		assertThat(errors(query(null, null, List.of("종로구"), null, null, null, null, "FC001247")))
			.containsExactlyInAnyOrder("district:CONFLICT", "venueId:CONFLICT");
		// 地図の範囲は swLat に付ける
		assertThat(errors(query(null, null, List.of("종로구"), SW_LAT, SW_LNG, NE_LAT, NE_LNG, null)))
			.containsExactlyInAnyOrder("district:CONFLICT", "swLat:CONFLICT");
		assertThat(errors(query(null, null, List.of("종로구"), SW_LAT, SW_LNG, NE_LAT, NE_LNG, "FC001247")))
			.containsExactlyInAnyOrder("district:CONFLICT", "swLat:CONFLICT", "venueId:CONFLICT");
	}

	@Test
	void partialBoundsAreIncompleteOnMissing() {
		assertThat(errors(query(null, null, null, SW_LAT, null, NE_LAT, null, null)))
			.containsExactlyInAnyOrder("swLng:INCOMPLETE", "neLng:INCOMPLETE");
		assertThat(errors(query(null, null, null, null, null, null, NE_LNG, null)))
			.containsExactlyInAnyOrder("swLat:INCOMPLETE", "swLng:INCOMPLETE", "neLat:INCOMPLETE");
	}

	@Test
	void partialBoundsWithVenueAreAlsoConflict() {
		assertThat(errors(query(null, null, null, SW_LAT, SW_LNG, NE_LAT, null, "FC001247")))
			.containsExactlyInAnyOrder("neLng:INCOMPLETE", "swLat:CONFLICT", "venueId:CONFLICT");
	}

	@Test
	void southWestBeyondNorthEastIsRangeOnNorthEast() {
		assertThat(errors(query(null, null, null, NE_LAT, SW_LNG, SW_LAT, NE_LNG, null))).containsExactly("neLat:RANGE");
		assertThat(errors(query(null, null, null, SW_LAT, NE_LNG, NE_LAT, SW_LNG, null))).containsExactly("neLng:RANGE");
		// 同じ値は通す
		assertThat(errors(query(null, null, null, SW_LAT, SW_LNG, SW_LAT, SW_LNG, null))).isEmpty();
	}

	@Test
	void coordinateRangeIsChecked() {
		assertThat(errors(query(null, null, null, new BigDecimal("-90.1"), new BigDecimal("-180"), new BigDecimal("90"),
				new BigDecimal("180.1"), null)))
			.containsExactlyInAnyOrder("swLat:RANGE", "neLng:RANGE");
	}

	@Test
	void allErrorsAreReturnedTogether() {
		LocalDate d = LocalDate.of(2026, 11, 5);
		assertThat(errors(query(d, d.minusDays(1), List.of("종로구"), SW_LAT, null, null, null, null)))
			.containsExactlyInAnyOrder("to:DATE_ORDER", "swLng:INCOMPLETE", "neLat:INCOMPLETE", "neLng:INCOMPLETE",
					"district:CONFLICT", "swLat:CONFLICT");
	}

}
