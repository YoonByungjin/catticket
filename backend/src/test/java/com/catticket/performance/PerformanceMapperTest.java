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
import com.catticket.common.display.PerformanceSummaryRow;
import com.catticket.performance.row.BookingSiteRow;
import com.catticket.performance.row.MarkerRow;
import com.catticket.performance.row.PerformanceCondition;
import com.catticket.performance.row.PerformanceDetailRow;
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

	// ---- API-01（search・count） ----

	@Test
	void searchReturnsSummaryRowsSortedByStartDateThenIdWithPaging() {
		// setUp の公開中: PF001（-10 日）、PF003（今日）、PF004（今日）、PF002（+5 日）。PF004 と PF003 は開始日が同じ
		List<PerformanceSummaryRow> all = mapper.search(condition().build().withPage(20, 0));

		assertThat(all).extracting(PerformanceSummaryRow::performanceId).containsExactly("PF001", "PF003", "PF004", "PF002");
		PerformanceSummaryRow first = all.get(0);
		assertThat(first.id()).isPositive();
		assertThat(first.title()).isEqualTo("오페라의 유령");
		assertThat(first.startDate()).isEqualTo(TODAY.minusDays(10));
		assertThat(first.endDate()).isEqualTo(TODAY.plusDays(10));
		assertThat(first.genreCode()).isEqualTo("GGGA");
		assertThat(first.venueId()).isEqualTo("FC000002");
		assertThat(first.venueName()).isEqualTo("대학로 극장");
		assertThat(first.posterUrl()).isNull();
		assertThat(first.hasAward()).isFalse();
		// 座標のない会場の公演も、地図の範囲を指定しなければ出る（P-11）
		assertThat(mapper.count(condition().build())).isEqualTo(4);

		assertThat(mapper.search(condition().build().withPage(2, 2))).extracting(PerformanceSummaryRow::performanceId)
			.containsExactly("PF004", "PF002");
		// 最後のページより後は空
		assertThat(mapper.search(condition().build().withPage(20, 20))).isEmpty();
	}

	@Test
	void searchAndCountUseTheSameConditions() {
		long id = performance("PF501", gangnam, "100% 사랑_이야기", TODAY, TODAY.plusDays(1), "AAAA");
		jdbc.update("UPDATE performance SET poster_url = 'http://example.com/p.gif', has_award = TRUE WHERE id = ?", id);
		performance("PF502", gangnam, "숨김", TODAY, TODAY, "AAAA", true, true);
		translation("오페라의 유령", "オペラ座の怪人");

		PerformanceCondition keyword = condition().keywordLike(Likes.contains("%")).build();
		assertThat(mapper.search(keyword.withPage(20, 0))).singleElement().satisfies(r -> {
			assertThat(r.performanceId()).isEqualTo("PF501");
			assertThat(r.posterUrl()).isEqualTo("http://example.com/p.gif");
			assertThat(r.hasAward()).isTrue();
		});
		assertThat(mapper.count(keyword)).isEqualTo(1);

		PerformanceCondition ja = condition().keywordLike(Likes.contains("怪人")).lang(Lang.JA).build();
		assertThat(mapper.search(ja.withPage(20, 0))).extracting(PerformanceSummaryRow::performanceId)
			.containsExactly("PF001");
		assertThat(mapper.count(ja)).isEqualTo(1);

		// 地図の範囲では座標のない会場の公演は出ない（P-11）
		PerformanceCondition bounds = condition().bounds("37.0", "126.0", "38.0", "128.0").build();
		assertThat(mapper.search(bounds.withPage(20, 0))).extracting(PerformanceSummaryRow::performanceId)
			.containsExactly("PF001", "PF003", "PF501", "PF002");
		assertThat(mapper.count(bounds)).isEqualTo(4);

		PerformanceCondition mixed = condition().genres(List.of("GGGA"))
			.statuses(List.of(PerformanceStatus.ONGOING))
			.districts(List.of("종로구"))
			.build();
		assertThat(mapper.search(mixed.withPage(20, 0))).extracting(PerformanceSummaryRow::performanceId)
			.containsExactly("PF001");
		assertThat(mapper.count(mixed)).isEqualTo(1);
	}

	@Test
	void searchUsesOverriddenValuesForOrderAndColumns() {
		long id = performance("PF601", gangnam, "원래 제목", TODAY.plusDays(1), TODAY.plusDays(2), "AAAA");
		override(id, "title", "고친 제목");
		override(id, "start_date", TODAY.minusDays(20).toString());
		override(id, "genre_code", "CCCA");

		List<PerformanceSummaryRow> rows = mapper.search(condition().build().withPage(20, 0));

		// 修正した開始日で並ぶ（03 の API-01）
		assertThat(rows.get(0).performanceId()).isEqualTo("PF601");
		assertThat(rows.get(0).title()).isEqualTo("고친 제목");
		assertThat(rows.get(0).startDate()).isEqualTo(TODAY.minusDays(20));
		assertThat(rows.get(0).genreCode()).isEqualTo("CCCA");
	}

	// ---- API-03（findVisibleDetail・findBookingSites） ----

	@Test
	void visibleDetailIncludesEndedButNotHiddenPerformances() {
		long ended = performance("PF701", noLocation, "끝난 공연", TODAY.minusDays(30), TODAY.minusDays(1), "AAAA");
		jdbc.update("UPDATE performance SET cast_text = '배우', ticket_price = '전석 30,000원', schedule_text = '화~금 20시',"
				+ " runtime = '90분', age_limit = '만 7세 이상', is_open_run = TRUE, has_award = TRUE WHERE id = ?", ended);
		jdbc.update("UPDATE venue SET address = '서울특별시 종로구' WHERE id = ?", noLocation);
		performance("PF702", jongno, "숨김", TODAY, TODAY, "AAAA", true, true);
		performance("PF703", jongno, "지방", TODAY, TODAY, "AAAA", false, false);

		PerformanceDetailRow row = mapper.findVisibleDetail("PF701").orElseThrow();
		assertThat(row.id()).isEqualTo(ended);
		assertThat(row.performanceId()).isEqualTo("PF701");
		assertThat(row.title()).isEqualTo("끝난 공연");
		assertThat(row.startDate()).isEqualTo(TODAY.minusDays(30));
		assertThat(row.endDate()).isEqualTo(TODAY.minusDays(1));
		assertThat(row.genreCode()).isEqualTo("AAAA");
		assertThat(row.castText()).isEqualTo("배우");
		assertThat(row.ticketPrice()).isEqualTo("전석 30,000원");
		assertThat(row.scheduleText()).isEqualTo("화~금 20시");
		assertThat(row.runtime()).isEqualTo("90분");
		assertThat(row.ageLimit()).isEqualTo("만 7세 이상");
		assertThat(row.posterUrl()).isNull();
		assertThat(row.openRun()).isTrue();
		assertThat(row.hasAward()).isTrue();
		assertThat(row.hasBookingSiteOverride()).isFalse();
		assertThat(row.venueId()).isEqualTo("FC000003");
		assertThat(row.venueName()).isEqualTo("좌표 없는 극장");
		assertThat(row.venueAddress()).isEqualTo("서울특별시 종로구");
		assertThat(row.hasLocation()).isFalse();

		// 非表示はない扱い。ソウル以外は「表示できる公演」の条件にないので出る（03 の 1.6）
		assertThat(mapper.findVisibleDetail("PF702")).isEmpty();
		assertThat(mapper.findVisibleDetail("PF703")).isPresent();
		assertThat(mapper.findVisibleDetail("NOPE")).isEmpty();
		// 公演 ID は大文字・小文字を区別する（utf8mb4_bin）
		assertThat(mapper.findVisibleDetail("pf701")).isEmpty();
	}

	@Test
	void visibleDetailUsesOverriddenValues() {
		long id = performance("PF801", gangnam, "원래", TODAY, TODAY, "AAAA");
		override(id, "title", "고친 제목");
		override(id, "cast_text", "고친 배우");
		override(id, "is_open_run", "true");
		jdbc.update("INSERT INTO performance_override (performance_id, field_name, override_value) VALUES (?, 'booking_sites', NULL)",
				id);

		PerformanceDetailRow row = mapper.findVisibleDetail("PF801").orElseThrow();

		assertThat(row.title()).isEqualTo("고친 제목");
		assertThat(row.castText()).isEqualTo("고친 배우");
		assertThat(row.openRun()).isTrue();
		assertThat(row.hasBookingSiteOverride()).isTrue();
		assertThat(row.venueLatitude()).isEqualByComparingTo("37.511044");
		assertThat(row.venueLongitude()).isEqualByComparingTo("127.099164");
		assertThat(row.hasLocation()).isTrue();
	}

	@Test
	void bookingSitesBySourceInSortOrder() {
		long id = performance("PF901", gangnam, "공연", TODAY, TODAY, "AAAA");
		jdbc.update("INSERT INTO booking_site (performance_id, source, name, url, sort_order) VALUES"
				+ " (?, 'COLLECTED', NULL, 'https://b.example.com/', 2),"
				+ " (?, 'COLLECTED', '인터파크', 'https://a.example.com/', 1),"
				+ " (?, 'ADMIN', '관리자', 'https://admin.example.com/', 1)", id, id, id);

		assertThat(mapper.findBookingSites(id, "COLLECTED")).containsExactly(
				new BookingSiteRow("인터파크", "https://a.example.com/"), new BookingSiteRow(null, "https://b.example.com/"));
		assertThat(mapper.findBookingSites(id, "ADMIN"))
			.containsExactly(new BookingSiteRow("관리자", "https://admin.example.com/"));
	}

	// ---- API-05（findPublicByVenueIds） ----

	@Test
	void publicByVenueIdsReturnsOnlyPublicPerformancesSortedLikeSearch() {
		performance("PF951", jongno, "숨김", TODAY, TODAY, "AAAA", true, true);
		performance("PF952", jongno, "끝남", TODAY.minusDays(5), TODAY.minusDays(1), "AAAA");
		performance("PF953", jongno, "먼 미래", TODAY.plusDays(181), TODAY.plusDays(200), "AAAA");
		performance("PF954", jongno, "같은 날", TODAY.minusDays(10), TODAY, "AAAA");

		assertThat(mapper.findPublicByVenueIds(List.of("FC000002", "FC000001"), TODAY))
			.extracting(r -> r.performanceId() + ":" + r.venueId())
			.containsExactly("PF001:FC000002", "PF954:FC000002", "PF003:FC000001", "PF002:FC000002");
		assertThat(mapper.findPublicByVenueIds(List.of("NOPE"), TODAY)).isEmpty();
	}

}
