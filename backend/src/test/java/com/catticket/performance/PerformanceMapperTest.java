package com.catticket.performance;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.catticket.common.code.Lang;
import com.catticket.common.db.Likes;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.text.Hashes;
import com.catticket.performance.row.MarkerRow;
import com.catticket.performance.row.PerformanceCondition;
import com.catticket.performance.row.VenueCandidateRow;

/**
 * PerformanceMapper（実際の MySQL のテスト用 DB）。各テストはロールバックされる。
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PerformanceMapperTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 11, 27);

	@Autowired
	PerformanceMapper mapper;

	@Autowired
	JdbcTemplate jdbc;

	private long venue(String kopisId, String name, String district, String lat, String lng) {
		jdbc.update("INSERT INTO venue (kopis_venue_id, name, district, latitude, longitude) VALUES (?, ?, ?, ?, ?)",
				kopisId, name, district, lat == null ? null : new BigDecimal(lat),
				lng == null ? null : new BigDecimal(lng));
		return jdbc.queryForObject("SELECT id FROM venue WHERE kopis_venue_id = ?", Long.class, kopisId);
	}

	private long performance(String kopisId, long venueId, String title, LocalDate start, LocalDate end, String genre,
			boolean seoul, boolean hidden) {
		jdbc.update("INSERT INTO performance (kopis_performance_id, venue_id, title, start_date, end_date, genre_code,"
				+ " is_seoul, is_hidden, collected_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, '2026-11-27 06:00:00')", kopisId,
				venueId, title, start, end, genre, seoul, hidden);
		return jdbc.queryForObject("SELECT id FROM performance WHERE kopis_performance_id = ?", Long.class, kopisId);
	}

	private long performance(String kopisId, long venueId, String title, LocalDate start, LocalDate end, String genre) {
		return performance(kopisId, venueId, title, start, end, genre, true, false);
	}

	private void override(long performanceId, String field, String value) {
		jdbc.update("INSERT INTO performance_override (performance_id, field_name, override_value) VALUES (?, ?, ?)",
				performanceId, field, value);
	}

	private void translation(String source, String translated) {
		jdbc.update("INSERT INTO translation (source_hash, source_text, translated_text) VALUES (?, ?, ?)",
				Hashes.sha256Hex(source), source, translated);
	}

	private static ConditionBuilder condition() {
		return new ConditionBuilder();
	}

	/** テストで条件を1つずつ足すための部品（指定しない条件は null・空） */
	private static final class ConditionBuilder {

		private LocalDate from;

		private LocalDate to;

		private List<String> districts = List.of();

		private BigDecimal swLat;

		private BigDecimal swLng;

		private BigDecimal neLat;

		private BigDecimal neLng;

		private String venueId;

		private List<String> genres = List.of();

		private List<PerformanceStatus> statuses = List.of();

		private String keywordLike;

		private Lang lang = Lang.KO;

		ConditionBuilder from(LocalDate v) {
			from = v;
			return this;
		}

		ConditionBuilder to(LocalDate v) {
			to = v;
			return this;
		}

		ConditionBuilder districts(List<String> v) {
			districts = v;
			return this;
		}

		ConditionBuilder bounds(String swLatValue, String swLngValue, String neLatValue, String neLngValue) {
			swLat = new BigDecimal(swLatValue);
			swLng = new BigDecimal(swLngValue);
			neLat = new BigDecimal(neLatValue);
			neLng = new BigDecimal(neLngValue);
			return this;
		}

		ConditionBuilder venueId(String v) {
			venueId = v;
			return this;
		}

		ConditionBuilder genres(List<String> v) {
			genres = v;
			return this;
		}

		ConditionBuilder statuses(List<PerformanceStatus> v) {
			statuses = v;
			return this;
		}

		ConditionBuilder keywordLike(String v) {
			keywordLike = v;
			return this;
		}

		ConditionBuilder lang(Lang v) {
			lang = v;
			return this;
		}

		PerformanceCondition build() {
			return new PerformanceCondition(TODAY, from, to, districts, swLat, swLng, neLat, neLng, venueId, genres,
					statuses, keywordLike, lang, null, null);
		}

	}

	private long jongno;

	private long gangnam;

	private long noLocation;

	@BeforeEach
	void setUp() {
		jongno = venue("FC000002", "대학로 극장", "종로구", "37.582000", "127.002000");
		gangnam = venue("FC000001", "샤롯데씨어터", "송파구", "37.511044", "127.099164");
		noLocation = venue("FC000003", "좌표 없는 극장", "종로구", null, null);
		performance("PF001", jongno, "오페라의 유령", TODAY.minusDays(10), TODAY.plusDays(10), "GGGA");
		performance("PF002", jongno, "햄릿", TODAY.plusDays(5), TODAY.plusDays(30), "AAAA");
		performance("PF003", gangnam, "레미제라블", TODAY, TODAY, "GGGA");
		performance("PF004", noLocation, "좌표 없는 공연", TODAY, TODAY.plusDays(1), "AAAA");
	}

	@Test
	void markersAreOnePerVenueWithCountAndSortedByVenueId() {
		List<MarkerRow> markers = mapper.findMarkers(condition().build());

		// 座標のない会場は出さない（P-11）。会場 ID の順
		assertThat(markers).extracting(MarkerRow::venueId).containsExactly("FC000001", "FC000002");
		MarkerRow first = markers.get(0);
		assertThat(first.name()).isEqualTo("샤롯데씨어터");
		assertThat(first.latitude()).isEqualByComparingTo("37.511044");
		assertThat(first.longitude()).isEqualByComparingTo("127.099164");
		assertThat(first.performanceCount()).isEqualTo(1);
		assertThat(markers.get(1).performanceCount()).isEqualTo(2);
	}

	@Test
	void markersCountOnlyPublicPerformances() {
		// 非表示・ソウル以外・終わった公演・181 日より先の公演は数えない。180 日先は数える（03 の 1.6）
		performance("PF101", jongno, "숨김", TODAY, TODAY, "AAAA", true, true);
		performance("PF102", jongno, "지방", TODAY, TODAY, "AAAA", false, false);
		performance("PF103", jongno, "끝남", TODAY.minusDays(5), TODAY.minusDays(1), "AAAA");
		performance("PF104", jongno, "먼 미래", TODAY.plusDays(181), TODAY.plusDays(200), "AAAA");
		performance("PF105", jongno, "180일 뒤", TODAY.plusDays(180), TODAY.plusDays(200), "AAAA");

		assertThat(mapper.findMarkers(condition().build())).filteredOn(m -> m.venueId().equals("FC000002"))
			.singleElement()
			.extracting(MarkerRow::performanceCount)
			.isEqualTo(3L);
	}

	@Test
	void markersUseOverriddenValues() {
		long id = performance("PF201", gangnam, "원래 제목", TODAY.minusDays(30), TODAY.minusDays(1), "AAAA");
		// 終わった公演でも、修正した終了日で公開中になる（F-26）
		override(id, "end_date", TODAY.plusDays(3).toString());
		override(id, "title", "고친 제목");
		override(id, "genre_code", "CCCA");

		assertThat(mapper.findMarkers(condition().genres(List.of("CCCA")).build())).extracting(MarkerRow::venueId)
			.containsExactly("FC000001");
		assertThat(mapper.findMarkers(condition().keywordLike(Likes.contains("고친")).build()))
			.extracting(MarkerRow::venueId)
			.containsExactly("FC000001");
		assertThat(mapper.findMarkers(condition().keywordLike(Likes.contains("원래")).build())).isEmpty();
	}

	@Test
	void periodOverlapsAtLeastOneDay() {
		// 開始日 <= to かつ 終了日 >= from（03 の 4.1）
		assertThat(mapper.findMarkers(condition().from(TODAY.plusDays(30)).build())).extracting(MarkerRow::venueId)
			.containsExactly("FC000002");
		assertThat(mapper.findMarkers(condition().from(TODAY.plusDays(31)).build())).isEmpty();
		assertThat(mapper.findMarkers(condition().to(TODAY.plusDays(4)).build()))
			.extracting(m -> m.venueId() + ":" + m.performanceCount())
			.containsExactly("FC000001:1", "FC000002:1");
	}

	@Test
	void districtBoundsAndVenueConditions() {
		assertThat(mapper.findMarkers(condition().districts(List.of("송파구", "강남구")).build()))
			.extracting(MarkerRow::venueId)
			.containsExactly("FC000001");
		// 範囲の端も含む
		assertThat(mapper.findMarkers(condition().bounds("37.511044", "127.0", "37.6", "127.099164").build()))
			.extracting(MarkerRow::venueId)
			.containsExactly("FC000001", "FC000002");
		assertThat(mapper.findMarkers(condition().bounds("37.55", "126.9", "37.6", "127.05").build()))
			.extracting(MarkerRow::venueId)
			.containsExactly("FC000002");
		assertThat(mapper.findMarkers(condition().venueId("FC000002").build())).extracting(MarkerRow::venueId)
			.containsExactly("FC000002");
		// 存在しない会場は 0 件
		assertThat(mapper.findMarkers(condition().venueId("NOPE").build())).isEmpty();
	}

	@Test
	void genreAndStatusConditionsAreOrWithinAndAndAcross() {
		assertThat(mapper.findMarkers(condition().genres(List.of("AAAA")).build()))
			.extracting(m -> m.venueId() + ":" + m.performanceCount())
			.containsExactly("FC000002:1");
		// 公演中: 開始日 <= 今日 <= 終了日（今日だけの公演を含む）
		assertThat(mapper.findMarkers(condition().statuses(List.of(PerformanceStatus.ONGOING)).build()))
			.extracting(m -> m.venueId() + ":" + m.performanceCount())
			.containsExactly("FC000001:1", "FC000002:1");
		assertThat(mapper.findMarkers(condition().statuses(List.of(PerformanceStatus.UPCOMING)).build()))
			.extracting(m -> m.venueId() + ":" + m.performanceCount())
			.containsExactly("FC000002:1");
		assertThat(mapper
			.findMarkers(condition().statuses(List.of(PerformanceStatus.ONGOING, PerformanceStatus.UPCOMING)).build()))
			.extracting(m -> m.venueId() + ":" + m.performanceCount())
			.containsExactly("FC000001:1", "FC000002:2");
		assertThat(mapper.findMarkers(
				condition().genres(List.of("GGGA")).statuses(List.of(PerformanceStatus.UPCOMING)).build()))
			.isEmpty();
	}

	@Test
	void keywordEscapesLikeCharactersAndSearchesTranslationOnlyForJa() {
		performance("PF301", gangnam, "100% 사랑_이야기", TODAY, TODAY.plusDays(1), "AAAA");
		translation("오페라의 유령", "オペラ座の怪人");

		assertThat(mapper.findMarkers(condition().keywordLike(Likes.contains("100%")).build()))
			.extracting(m -> m.venueId() + ":" + m.performanceCount())
			.containsExactly("FC000001:1");
		// % と _ は文字として比べる
		assertThat(mapper.findMarkers(condition().keywordLike(Likes.contains("%")).build()))
			.extracting(m -> m.venueId() + ":" + m.performanceCount())
			.containsExactly("FC000001:1");
		assertThat(mapper.findMarkers(condition().keywordLike(Likes.contains("_")).build()))
			.extracting(m -> m.venueId() + ":" + m.performanceCount())
			.containsExactly("FC000001:1");

		assertThat(mapper.findMarkers(condition().keywordLike(Likes.contains("怪人")).lang(Lang.JA).build()))
			.extracting(m -> m.venueId() + ":" + m.performanceCount())
			.containsExactly("FC000002:1");
		assertThat(mapper.findMarkers(condition().keywordLike(Likes.contains("怪人")).lang(Lang.KO).build())).isEmpty();
		// ja でも原文で探せる
		assertThat(mapper.findMarkers(condition().keywordLike(Likes.contains("유령")).lang(Lang.JA).build()))
			.extracting(MarkerRow::venueId)
			.containsExactly("FC000002");
	}

	@Test
	void venueCandidatesHavePublicPerformancesAndAreSortedByName() {
		long empty = venue("FC000010", "극장 빈곳", "중구", "37.5", "127.0");
		performance("PF401", empty, "끝남", TODAY.minusDays(5), TODAY.minusDays(1), "AAAA");
		long same1 = venue("FC000012", "극장 같은이름", null, null, null);
		long same2 = venue("FC000011", "극장 같은이름", "중구", null, null);
		performance("PF402", same1, "가", TODAY, TODAY, "AAAA");
		performance("PF403", same2, "나", TODAY, TODAY, "AAAA");

		List<VenueCandidateRow> rows = mapper.findVenueCandidates(Likes.contains("극장"), Lang.KO, TODAY);

		// 公開中の公演がない会場は出さない。会場名 → 会場 ID の順。座標のない会場も候補に出る
		assertThat(rows).extracting(VenueCandidateRow::venueId)
			.containsExactly("FC000011", "FC000012", "FC000002", "FC000003");
		assertThat(rows.get(0).name()).isEqualTo("극장 같은이름");
		assertThat(rows.get(0).district()).isEqualTo("중구");
		assertThat(rows.get(1).district()).isNull();
	}

	@Test
	void venueCandidatesSearchTranslationOnlyForJaAndAreLimitedTo20() {
		translation("샤롯데씨어터", "シャルロッテシアター");
		assertThat(mapper.findVenueCandidates(Likes.contains("シアター"), Lang.JA, TODAY))
			.extracting(VenueCandidateRow::venueId)
			.containsExactly("FC000001");
		assertThat(mapper.findVenueCandidates(Likes.contains("シアター"), Lang.KO, TODAY)).isEmpty();
		assertThat(mapper.findVenueCandidates(Likes.contains("_"), Lang.KO, TODAY)).isEmpty();

		for (int i = 0; i < 25; i++) {
			long v = venue(String.format("FX%03d", i), String.format("홀 %02d", i), null, null, null);
			performance(String.format("PX%03d", i), v, "공연", TODAY, TODAY, "AAAA");
		}
		List<VenueCandidateRow> rows = mapper.findVenueCandidates(Likes.contains("홀"), Lang.KO, TODAY);
		assertThat(rows).hasSize(20);
		assertThat(rows.get(0).name()).isEqualTo("홀 00");
		assertThat(rows.get(19).name()).isEqualTo("홀 19");
	}

}
