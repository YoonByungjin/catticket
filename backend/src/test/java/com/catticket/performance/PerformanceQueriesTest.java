package com.catticket.performance;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

import com.catticket.common.code.Lang;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.performance.dto.PerformanceFilterQuery;
import com.catticket.performance.dto.VenueSearchQuery;
import com.catticket.performance.row.PerformanceCondition;

/**
 * API-01・02・06 のクエリの record（03 の 8.1）。組み合わせの検査は ValidPerformanceFilterTest。
 */
class PerformanceQueriesTest {

	private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

	private static <T> Set<String> errors(T q) {
		return VALIDATOR.validate(q)
			.stream()
			.map(v -> v.getPropertyPath().toString().replaceAll("\\[\\d+]", "").replaceAll("\\.<[^>]+>", "") + ":"
					+ v.getMessage())
			.collect(Collectors.toSet());
	}

	private static PerformanceFilterQuery filter(String lang, List<String> district, String venueId,
			List<String> genre, List<String> status, String keyword) {
		return new PerformanceFilterQuery(lang, null, null, district, null, null, null, null, venueId, genre, status,
				keyword);
	}

	@Test
	void repeatedValuesAreDeduplicatedAndKeywordIsStripped() {
		PerformanceFilterQuery q = filter(null, List.of("종로구", "종로구"), null, List.of("AAAA", "GGGA", "AAAA"),
				List.of("ongoing", "ongoing"), "  유령 ");
		assertThat(q.district()).containsExactly("종로구");
		assertThat(q.genre()).containsExactly("AAAA", "GGGA");
		assertThat(q.status()).containsExactly("ongoing");
		assertThat(q.keyword()).isEqualTo("유령");
		// 空白だけのキーワードは指定なし
		assertThat(filter(null, null, null, null, null, " 　 ").keyword()).isNull();
		assertThat(filter(null, null, null, null, null, null).district()).isEmpty();
	}

	@Test
	void fieldRules() {
		assertThat(errors(filter("ja", List.of("종로구"), null, List.of("GGGA"), List.of("ongoing", "upcoming"), "a")))
			.isEmpty();
		assertThat(errors(filter("en", null, null, null, null, null))).containsExactly("lang:INVALID_VALUE");
		assertThat(errors(filter(null, List.of("JONGNO"), null, null, null, null))).containsExactly("district:INVALID_VALUE");
		assertThat(errors(filter(null, null, "FC-01", null, null, null))).containsExactly("venueId:FORMAT");
		assertThat(errors(filter(null, null, null, List.of("ZZZZ"), null, null))).containsExactly("genre:INVALID_VALUE");
		// ended は検索の条件にない
		assertThat(errors(filter(null, null, null, null, List.of("ended"), null))).containsExactly("status:INVALID_VALUE");
		assertThat(errors(filter(null, null, null, null, null, "a".repeat(101)))).containsExactly("keyword:LENGTH");
		assertThat(errors(filter(null, null, null, null, null, "가".repeat(100)))).isEmpty();
		assertThat(errors(filter(null, null, null, null, null, "a\tb"))).containsExactly("keyword:FORMAT");
	}

	@Test
	void toConditionConvertsValues() {
		LocalDate today = LocalDate.of(2026, 11, 27);
		PerformanceCondition c = new PerformanceFilterQuery("ja", today, today.plusDays(7), null, null, null, null,
				null, "FC1", List.of("AAAA"), List.of("upcoming", "ongoing"), "100%_x")
			.toCondition(today);

		assertThat(c.today()).isEqualTo(today);
		assertThat(c.from()).isEqualTo(today);
		assertThat(c.to()).isEqualTo(today.plusDays(7));
		assertThat(c.venueId()).isEqualTo("FC1");
		assertThat(c.genres()).containsExactly("AAAA");
		assertThat(c.statuses()).containsExactly(PerformanceStatus.UPCOMING, PerformanceStatus.ONGOING);
		assertThat(c.keywordLike()).isEqualTo("%100\\%\\_x%");
		assertThat(c.lang()).isEqualTo(Lang.JA);
		assertThat(c.searchesTranslation()).isTrue();
		assertThat(c.hasBounds()).isFalse();
		assertThat(c.limit()).isNull();

		PerformanceCondition none = filter(null, null, null, null, null, null).toCondition(today);
		assertThat(none.lang()).isEqualTo(Lang.KO);
		assertThat(none.keywordLike()).isNull();
		assertThat(none.searchesTranslation()).isFalse();
	}

	@Test
	void venueSearchKeywordRules() {
		assertThat(errors(new VenueSearchQuery("샤롯데", "ja"))).isEmpty();
		assertThat(new VenueSearchQuery(" 샤롯데 ", null).keyword()).isEqualTo("샤롯데");
		assertThat(errors(new VenueSearchQuery(null, null))).containsExactly("keyword:REQUIRED");
		assertThat(errors(new VenueSearchQuery("   ", null))).containsExactly("keyword:REQUIRED");
		assertThat(errors(new VenueSearchQuery("가".repeat(50), null))).isEmpty();
		assertThat(errors(new VenueSearchQuery("가".repeat(51), null))).containsExactly("keyword:LENGTH");
		assertThat(errors(new VenueSearchQuery("a\u0000", null))).containsExactly("keyword:FORMAT");
		assertThat(errors(new VenueSearchQuery("a", "ko-KR"))).containsExactly("lang:INVALID_VALUE");
		assertThat(new VenueSearchQuery("a", "ja").toLang()).isEqualTo(Lang.JA);
		assertThat(new VenueSearchQuery("a", null).toLang()).isEqualTo(Lang.KO);
	}

}
