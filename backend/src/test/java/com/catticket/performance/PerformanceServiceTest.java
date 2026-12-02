package com.catticket.performance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.catticket.common.code.Lang;
import com.catticket.common.display.LocalizedText;
import com.catticket.common.display.PageResponse;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.display.PerformanceSummary;
import com.catticket.common.display.PerformanceSummaryRow;
import com.catticket.common.display.Period;
import com.catticket.common.display.Rating;
import com.catticket.common.display.ReviewItem;
import com.catticket.common.display.VenueRef;
import com.catticket.common.error.ApiException;
import com.catticket.common.error.ErrorCode;
import com.catticket.common.security.Role;
import com.catticket.common.security.SessionUser;
import com.catticket.common.time.DateTimes;
import com.catticket.common.validation.PageQuery;
import com.catticket.favorite.FavoriteService;
import com.catticket.performance.dto.MarkerItem;
import com.catticket.performance.dto.MarkersResponse;
import com.catticket.performance.dto.PerformanceDetailResponse;
import com.catticket.performance.dto.PerformanceDetailResponse.BookingSiteItem;
import com.catticket.performance.dto.PerformanceFilterQuery;
import com.catticket.performance.dto.VenueCandidate;
import com.catticket.performance.dto.VenueCandidatesResponse;
import com.catticket.performance.row.BookingSiteRow;
import com.catticket.performance.row.MarkerRow;
import com.catticket.performance.row.PerformanceCondition;
import com.catticket.performance.row.PerformanceDetailRow;
import com.catticket.performance.row.VenueCandidateRow;
import com.catticket.ranking.RankingService;
import com.catticket.ranking.dto.RankingBadge;
import com.catticket.review.RatingStat;
import com.catticket.review.ReviewService;
import com.catticket.summary.PerformanceSummaryAssembler;
import com.catticket.translation.TranslationLookupService;

/**
 * PerformanceService（Mapper・翻訳・ほかの機能の Service・カードの組み立てをモックにする）。API-01〜03・05・06。
 */
class PerformanceServiceTest {

	// 2026-11-30 00:30 のソウル（UTC では前日）。「今日」は Asia/Seoul で決まること
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T15:30:00Z"), DateTimes.SEOUL);

	private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);

	private PerformanceMapper mapper;

	private TranslationLookupService translations;

	private PerformanceSummaryAssembler assembler;

	private ReviewService reviews;

	private RankingService rankings;

	private FavoriteService favorites;

	private PerformanceService service;

	@BeforeEach
	void setUp() {
		mapper = mock(PerformanceMapper.class);
		translations = mock(TranslationLookupService.class);
		assembler = mock(PerformanceSummaryAssembler.class);
		reviews = mock(ReviewService.class);
		rankings = mock(RankingService.class);
		favorites = mock(FavoriteService.class);
		service = new PerformanceService(mapper, translations, assembler, reviews, rankings, favorites, CLOCK);
	}

	private static PerformanceFilterQuery filter(String lang, List<String> status, String keyword) {
		return new PerformanceFilterQuery(lang, null, null, null, null, null, null, null, null, null, status, keyword);
	}

	private static final MarkerRow CHARLOTTE = new MarkerRow("FC001247", "샤롯데씨어터", new BigDecimal("37.511044"),
			new BigDecimal("127.099164"), 2);

	private static final MarkerRow DAEHAKRO = new MarkerRow("FC001300", "대학로 극장", new BigDecimal("37.582000"),
			new BigDecimal("127.002000"), 1);

	@Test
	void markersInKoreanDoNotLookUpTranslations() {
		given(mapper.findMarkers(any())).willReturn(List.of(CHARLOTTE, DAEHAKRO));

		MarkersResponse res = service.markers(filter(null, List.of("ongoing"), " 유령 "));

		assertThat(res.markers()).containsExactly(
				new MarkerItem("FC001247", new LocalizedText("샤롯데씨어터", "샤롯데씨어터", false), new BigDecimal("37.511044"),
						new BigDecimal("127.099164"), 2),
				new MarkerItem("FC001300", new LocalizedText("대학로 극장", "대학로 극장", false), new BigDecimal("37.582000"),
						new BigDecimal("127.002000"), 1));
		verify(translations, never()).lookup(anyCollection());

		ArgumentCaptor<PerformanceCondition> c = ArgumentCaptor.forClass(PerformanceCondition.class);
		verify(mapper).findMarkers(c.capture());
		assertThat(c.getValue().today()).isEqualTo(TODAY);
		assertThat(c.getValue().statuses()).containsExactly(PerformanceStatus.ONGOING);
		assertThat(c.getValue().keywordLike()).isEqualTo("%유령%");
		assertThat(c.getValue().lang()).isEqualTo(Lang.KO);
	}

	@Test
	void markersInJapaneseLookUpVenueNamesOnce() {
		given(mapper.findMarkers(any())).willReturn(List.of(CHARLOTTE, DAEHAKRO));
		given(translations.lookup(anyCollection())).willReturn(Map.of("샤롯데씨어터", "シャルロッテシアター"));

		MarkersResponse res = service.markers(filter("ja", null, null));

		assertThat(res.markers()).extracting(MarkerItem::name)
			.containsExactly(new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true),
					// 翻訳がない会場は原文（translated = false）
					new LocalizedText("대학로 극장", "대학로 극장", false));
		@SuppressWarnings("unchecked")
		ArgumentCaptor<java.util.Collection<String>> originals = ArgumentCaptor.forClass(java.util.Collection.class);
		verify(translations).lookup(originals.capture());
		assertThat(originals.getValue()).containsExactly("샤롯데씨어터", "대학로 극장");
	}

	@Test
	void noMarkersDoNotLookUp() {
		given(mapper.findMarkers(any())).willReturn(List.of());

		assertThat(service.markers(filter("ja", null, null)).markers()).isEmpty();
		verify(translations, never()).lookup(anyCollection());
	}

	@Test
	void venueCandidatesEscapeKeywordAndUseToday() {
		given(mapper.findVenueCandidates("%100\\%%", Lang.KO, TODAY))
			.willReturn(List.of(new VenueCandidateRow("FC1", "100% 홀", "종로구"), new VenueCandidateRow("FC2", "100% 극장", null)));

		VenueCandidatesResponse res = service.findVenueCandidates("100%", Lang.KO);

		assertThat(res.items()).containsExactly(
				new VenueCandidate("FC1", new LocalizedText("100% 홀", "100% 홀", false), "종로구"),
				new VenueCandidate("FC2", new LocalizedText("100% 극장", "100% 극장", false), null));
		verify(translations, never()).lookup(anyCollection());
	}

	@Test
	void venueCandidatesInJapaneseLookUpNamesOnce() {
		given(mapper.findVenueCandidates("%シアター%", Lang.JA, TODAY))
			.willReturn(List.of(new VenueCandidateRow("FC001247", "샤롯데씨어터", "송파구")));
		given(translations.lookup(List.of("샤롯데씨어터"))).willReturn(Map.of("샤롯데씨어터", "シャルロッテシアター"));

		VenueCandidatesResponse res = service.findVenueCandidates("シアター", Lang.JA);

		assertThat(res.items()).containsExactly(
				new VenueCandidate("FC001247", new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true), "송파구"));
		verify(translations).lookup(List.of("샤롯데씨어터"));
	}

	@Test
	void noVenueCandidatesDoNotLookUp() {
		given(mapper.findVenueCandidates("%없음%", Lang.JA, TODAY)).willReturn(List.of());

		assertThat(service.findVenueCandidates("없음", Lang.JA).items()).isEmpty();
		verify(translations, never()).lookup(anyCollection());
	}

	// ---- API-01（公演の検索） ----

	private static PerformanceSummaryRow summaryRow(long id, String performanceId) {
		return new PerformanceSummaryRow(id, performanceId, "공연", TODAY, TODAY, "GGGA", "FC1", "극장", null, false);
	}

	private static PerformanceSummary summary(String performanceId) {
		return new PerformanceSummary(performanceId, new LocalizedText("공연", "공연", false),
				new VenueRef("FC1", new LocalizedText("극장", "극장", false)), TODAY, TODAY, "GGGA",
				PerformanceStatus.ONGOING, null, false, new Rating(new BigDecimal("4.3"), 12));
	}

	@Test
	void searchCountsAndPagesWithTheSameConditionAndRating() {
		List<PerformanceSummaryRow> rows = List.of(summaryRow(1, "PF1"), summaryRow(2, "PF2"));
		given(mapper.count(any())).willReturn(45L);
		given(mapper.search(any())).willReturn(rows);
		given(assembler.assemble(rows, Lang.JA, TODAY, true)).willReturn(List.of(summary("PF1"), summary("PF2")));

		PageResponse<PerformanceSummary> res = service.search(filter("ja", List.of("upcoming"), "유령"),
				new PageQuery(2, 20));

		assertThat(res.items()).extracting(PerformanceSummary::performanceId).containsExactly("PF1", "PF2");
		assertThat(res.page()).isEqualTo(2);
		assertThat(res.size()).isEqualTo(20);
		assertThat(res.totalElements()).isEqualTo(45);
		assertThat(res.totalPages()).isEqualTo(3);

		ArgumentCaptor<PerformanceCondition> counted = ArgumentCaptor.forClass(PerformanceCondition.class);
		verify(mapper).count(counted.capture());
		ArgumentCaptor<PerformanceCondition> searched = ArgumentCaptor.forClass(PerformanceCondition.class);
		verify(mapper).search(searched.capture());
		// 件数は limit・offset なし、一覧は 20 件ずつ（page 2 は 40 件目から）。ほかの条件は同じ
		assertThat(counted.getValue().limit()).isNull();
		assertThat(counted.getValue().offset()).isNull();
		assertThat(searched.getValue().limit()).isEqualTo(20);
		assertThat(searched.getValue().offset()).isEqualTo(40);
		assertThat(searched.getValue()).isEqualTo(counted.getValue().withPage(20, 40));
		assertThat(searched.getValue().today()).isEqualTo(TODAY);
		assertThat(searched.getValue().statuses()).containsExactly(PerformanceStatus.UPCOMING);
		assertThat(searched.getValue().keywordLike()).isEqualTo("%유령%");
		assertThat(searched.getValue().lang()).isEqualTo(Lang.JA);
		// 翻訳はカードの組み立てが引く（ここでは引かない）
		verify(translations, never()).lookup(anyCollection());
	}

	@Test
	void searchUsesDefaultPageAndReturnsEmptyPage() {
		given(mapper.count(any())).willReturn(0L);
		given(mapper.search(any())).willReturn(List.of());
		given(assembler.assemble(List.of(), Lang.KO, TODAY, true)).willReturn(List.of());

		PageResponse<PerformanceSummary> res = service.search(filter(null, null, null), new PageQuery(null, null));

		assertThat(res.items()).isEmpty();
		assertThat(res.page()).isZero();
		assertThat(res.size()).isEqualTo(20);
		assertThat(res.totalElements()).isZero();
		assertThat(res.totalPages()).isZero();
		ArgumentCaptor<PerformanceCondition> searched = ArgumentCaptor.forClass(PerformanceCondition.class);
		verify(mapper).search(searched.capture());
		assertThat(searched.getValue().limit()).isEqualTo(20);
		assertThat(searched.getValue().offset()).isZero();
	}

	// ---- API-03（公演詳細） ----

	private static PerformanceDetailRow detailRow(boolean siteOverride, LocalDate start, LocalDate end) {
		return new PerformanceDetailRow(7, "PF270001", "오페라의 유령", start, end, "GGGA", "조승우, 최재림", "VIP석 190,000원", null,
				"2시간 30분", null, "http://www.kopis.or.kr/upload/pfmPoster/PF_PF270001.gif", true, true, siteOverride,
				"FC001247", "샤롯데씨어터", "서울특별시 송파구 올림픽로 240", new BigDecimal("37.511044"),
				new BigDecimal("127.099164"));
	}

	private static final List<RankingBadge> BADGES = List.of(new RankingBadge(com.catticket.common.code.PeriodType.WEEKLY,
			"ALL", 3, new Period(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 22))));

	@Test
	void detailForAnonymousInKorean() {
		given(mapper.findVisibleDetail("PF270001")).willReturn(Optional.of(detailRow(false, TODAY, TODAY.plusDays(30))));
		given(mapper.findBookingSites(7, "COLLECTED"))
			.willReturn(List.of(new BookingSiteRow("인터파크", "https://tickets.interpark.com/"),
					new BookingSiteRow(null, "https://ticket.example.com/")));
		given(reviews.findRatingStats(List.of(7L))).willReturn(Map.of(7L, new RatingStat(13, 3)));
		given(rankings.findRankingsOf("PF270001", "GGGA", TODAY)).willReturn(BADGES);

		PerformanceDetailResponse res = service.getDetail("PF270001", Lang.KO, null);

		assertThat(res.performanceId()).isEqualTo("PF270001");
		assertThat(res.title()).isEqualTo(new LocalizedText("오페라의 유령", "오페라의 유령", false));
		assertThat(res.status()).isEqualTo(PerformanceStatus.ONGOING);
		assertThat(res.startDate()).isEqualTo(TODAY);
		assertThat(res.genre()).isEqualTo("GGGA");
		assertThat(res.venue().venueId()).isEqualTo("FC001247");
		assertThat(res.venue().name()).isEqualTo(new LocalizedText("샤롯데씨어터", "샤롯데씨어터", false));
		assertThat(res.venue().address())
			.isEqualTo(new LocalizedText("서울특별시 송파구 올림픽로 240", "서울특별시 송파구 올림픽로 240", false));
		assertThat(res.venue().hasLocation()).isTrue();
		assertThat(res.cast()).isEqualTo(new LocalizedText("조승우, 최재림", "조승우, 최재림", false));
		// 値のない項目は LocalizedText ではなく null（03 の 7.2）
		assertThat(res.schedule()).isNull();
		assertThat(res.ageLimit()).isNull();
		assertThat(res.isOpenRun()).isTrue();
		assertThat(res.hasAward()).isTrue();
		assertThat(res.bookingSites()).containsExactly(
				new BookingSiteItem(new LocalizedText("인터파크", "인터파크", false), "https://tickets.interpark.com/"),
				new BookingSiteItem(null, "https://ticket.example.com/"));
		// 13 / 3 = 4.33… → 4.3（03 の 4.4）
		assertThat(res.rating()).isEqualTo(new Rating(new BigDecimal("4.3"), 3));
		// 開始日が今日なら投稿できる（F-21 ⑥⑦）
		assertThat(res.reviewOpen()).isTrue();
		assertThat(res.rankings()).isEqualTo(BADGES);
		assertThat(res.viewer()).isNull();
		verify(translations, never()).lookup(anyCollection());
		verifyNoInteractions(favorites);
		verify(reviews, never()).findMine(anyLong(), anyLong());
	}

	@Test
	void detailUsesAdminBookingSitesAndZeroRatingAndEndedStatus() {
		given(mapper.findVisibleDetail("PF270001"))
			.willReturn(Optional.of(detailRow(true, TODAY.minusDays(30), TODAY.minusDays(1))));
		given(mapper.findBookingSites(7, "ADMIN")).willReturn(List.of());
		given(reviews.findRatingStats(List.of(7L))).willReturn(Map.of());
		given(rankings.findRankingsOf("PF270001", "GGGA", TODAY)).willReturn(List.of());

		PerformanceDetailResponse res = service.getDetail("PF270001", Lang.KO, null);

		// 予約サイトの修正があれば ADMIN の行（04 の DB-02）
		verify(mapper).findBookingSites(7, "ADMIN");
		verify(mapper, never()).findBookingSites(7, "COLLECTED");
		assertThat(res.bookingSites()).isEmpty();
		// レビューがなければ平均は null、件数 0
		assertThat(res.rating()).isEqualTo(new Rating(null, 0));
		// 終わった公演も表示できる公演で、状態は ENDED（F-03 ④）
		assertThat(res.status()).isEqualTo(PerformanceStatus.ENDED);
		assertThat(res.rankings()).isEmpty();
	}

	@Test
	void reviewIsNotOpenBeforeStartDate() {
		given(mapper.findVisibleDetail("PF270001"))
			.willReturn(Optional.of(detailRow(false, TODAY.plusDays(1), TODAY.plusDays(30))));
		given(reviews.findRatingStats(List.of(7L))).willReturn(Map.of());

		PerformanceDetailResponse res = service.getDetail("PF270001", Lang.KO, null);

		assertThat(res.reviewOpen()).isFalse();
		assertThat(res.status()).isEqualTo(PerformanceStatus.UPCOMING);
	}

	@Test
	void detailInJapaneseLooksUpAllOriginalsOnce() {
		given(mapper.findVisibleDetail("PF270001")).willReturn(Optional.of(detailRow(false, TODAY, TODAY)));
		given(mapper.findBookingSites(7, "COLLECTED"))
			.willReturn(List.of(new BookingSiteRow("인터파크", "https://tickets.interpark.com/"),
					new BookingSiteRow(null, "https://ticket.example.com/")));
		given(reviews.findRatingStats(List.of(7L))).willReturn(Map.of());
		given(translations.lookup(anyCollection())).willReturn(Map.of("오페라의 유령", "オペラ座の怪人", "샤롯데씨어터",
				"シャルロッテシアター", "서울특별시 송파구 올림픽로 240", "ソウル特別市松坡区オリンピック路240", "인터파크", "インターパーク"));

		PerformanceDetailResponse res = service.getDetail("PF270001", Lang.JA, null);

		assertThat(res.title()).isEqualTo(new LocalizedText("オペラ座の怪人", "오페라의 유령", true));
		assertThat(res.venue().name()).isEqualTo(new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true));
		assertThat(res.venue().address())
			.isEqualTo(new LocalizedText("ソウル特別市松坡区オリンピック路240", "서울특별시 송파구 올림픽로 240", true));
		// 翻訳がない項目は原文（translated = false）
		assertThat(res.cast()).isEqualTo(new LocalizedText("조승우, 최재림", "조승우, 최재림", false));
		assertThat(res.bookingSites()).extracting(BookingSiteItem::name)
			.containsExactly(new LocalizedText("インターパーク", "인터파크", true), null);

		@SuppressWarnings("unchecked")
		ArgumentCaptor<java.util.Collection<String>> originals = ArgumentCaptor.forClass(java.util.Collection.class);
		verify(translations).lookup(originals.capture());
		// 公演名・会場名・住所・出演者・価格・上演時間・予約サイトの名前を1回で（null は lookup が除く）
		assertThat(originals.getValue()).filteredOn(java.util.Objects::nonNull)
			.containsExactlyInAnyOrder("오페라의 유령", "샤롯데씨어터", "서울특별시 송파구 올림픽로 240", "조승우, 최재림", "VIP석 190,000원",
					"2시간 30분", "인터파크");
	}

	@Test
	void detailForUserHasViewer() {
		given(mapper.findVisibleDetail("PF270001")).willReturn(Optional.of(detailRow(false, TODAY, TODAY)));
		given(reviews.findRatingStats(List.of(7L))).willReturn(Map.of());
		given(favorites.isFavorite(42, 7)).willReturn(true);
		ReviewItem mine = new ReviewItem(5, 4, "좋아요", "고양이", OffsetDateTime.parse("2026-11-29T14:03:00+09:00"));
		given(reviews.findMine(7, 42)).willReturn(Optional.of(mine));

		PerformanceDetailResponse res = service.getDetail("PF270001", Lang.KO, new SessionUser(42, Role.USER, "고양이"));

		// お気に入り・自分のレビューは内部の ID で引く
		assertThat(res.viewer()).isEqualTo(new PerformanceDetailResponse.Viewer(true, mine));
	}

	@Test
	void detailForUserWithoutReviewHasNullMyReview() {
		given(mapper.findVisibleDetail("PF270001")).willReturn(Optional.of(detailRow(false, TODAY, TODAY)));
		given(reviews.findRatingStats(List.of(7L))).willReturn(Map.of());
		given(reviews.findMine(7, 42)).willReturn(Optional.empty());

		PerformanceDetailResponse res = service.getDetail("PF270001", Lang.KO, new SessionUser(42, Role.USER, "고양이"));

		assertThat(res.viewer()).isEqualTo(new PerformanceDetailResponse.Viewer(false, null));
	}

	@Test
	void detailForAdminHasNoViewer() {
		given(mapper.findVisibleDetail("PF270001")).willReturn(Optional.of(detailRow(false, TODAY, TODAY)));
		given(reviews.findRatingStats(List.of(7L))).willReturn(Map.of());

		PerformanceDetailResponse res = service.getDetail("PF270001", Lang.KO, new SessionUser(1, Role.ADMIN, null));

		assertThat(res.viewer()).isNull();
		verifyNoInteractions(favorites);
		verify(reviews, never()).findMine(anyLong(), anyLong());
	}

	@Test
	void missingOrHiddenPerformanceIsNotFound() {
		given(mapper.findVisibleDetail("PF404")).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.getDetail("PF404", Lang.KO, null)).isInstanceOf(ApiException.class)
			.extracting(e -> ((ApiException) e).code())
			.isEqualTo(ErrorCode.PERFORMANCE_NOT_FOUND);
		verify(mapper, never()).findBookingSites(anyLong(), any());
		verifyNoInteractions(rankings);
	}

	// ---- API-05 用 ----

	@Test
	void publicByVenueIdsSkipsSqlWhenEmpty() {
		assertThat(service.findPublicByVenueIds(List.of(), TODAY)).isEmpty();
		verify(mapper, never()).findPublicByVenueIds(anyCollection(), any());

		List<PerformanceSummaryRow> rows = List.of(summaryRow(1, "PF1"));
		given(mapper.findPublicByVenueIds(List.of("FC1", "FC2"), TODAY)).willReturn(rows);
		assertThat(service.findPublicByVenueIds(List.of("FC1", "FC2"), TODAY)).isEqualTo(rows);
	}

}
