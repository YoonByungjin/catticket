package com.catticket.ranking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.catticket.common.code.Lang;
import com.catticket.common.code.PeriodType;
import com.catticket.common.display.LocalizedText;
import com.catticket.common.display.Period;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.display.PerformanceSummary;
import com.catticket.common.display.PerformanceSummaryRow;
import com.catticket.common.display.VenueRef;
import com.catticket.common.time.DateTimes;
import com.catticket.ranking.dto.GenreTrendItem;
import com.catticket.ranking.dto.GenreTrendResponse;
import com.catticket.ranking.dto.RankingBadge;
import com.catticket.ranking.dto.RankingItem;
import com.catticket.ranking.dto.RankingResponse;
import com.catticket.ranking.dto.RisingItem;
import com.catticket.ranking.dto.RisingResponse;
import com.catticket.ranking.row.CollectionRow;
import com.catticket.ranking.row.GenreTrendRow;
import com.catticket.ranking.row.RankingEntryRow;
import com.catticket.summary.PerformanceSummaryAssembler;

/**
 * RankingService.getRanking・findRankingsOf・getRising・getGenreTrend（06 の 4.4、03 の API-20〜22・4.3・4.9・9.1・9.3）。
 * 表示する期間の選び方は SQL（findLatestCompleted）なので RankingMapperTest で確かめる。
 */
class RankingServiceTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 11, 27);

	private static final Period DAY = new Period(LocalDate.of(2026, 11, 26), LocalDate.of(2026, 11, 26));

	private static final Period WEEK = new Period(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 22));

	private static final Period MONTH = new Period(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

	private final RankingMapper rankingMapper = mock(RankingMapper.class);

	private final PerformanceSummaryAssembler assembler = mock(PerformanceSummaryAssembler.class);

	/** 2026-11-27 12:00（Asia/Seoul） */
	private final Clock clock = Clock.fixed(TODAY.atTime(12, 0).atZone(DateTimes.SEOUL).toInstant(),
			DateTimes.SEOUL);

	private final RankingService service = new RankingService(rankingMapper, assembler, clock);

	@Test
	void getRankingRenumbersVisibleRowsAndAssemblesCardsWithoutRating() {
		// SQL が除いた後の行（提供元の 2, 3, 3, 6 位。1・4・5 位は非表示か公演の行がない）
		when(rankingMapper.findLatestCompleted(PeriodType.WEEKLY, "GGGA", TODAY))
			.thenReturn(Optional.of(new CollectionRow(21, WEEK.start(), WEEK.end())));
		List<RankingEntryRow> rows = List.of(entry(2, "PF2"), entry(3, "PF3"), entry(3, "PF4"), entry(6, "PF6"));
		when(rankingMapper.findTopVisible(21, 10)).thenReturn(rows);
		List<PerformanceSummaryRow> summaryRows = rows.stream().map(RankingEntryRow::toSummaryRow).toList();
		List<PerformanceSummary> cards = summaryRows.stream().map(RankingServiceTest::card).toList();
		when(assembler.assemble(summaryRows, Lang.JA, TODAY, false)).thenReturn(cards);

		RankingResponse response = service.getRanking(PeriodType.WEEKLY, "GGGA", Lang.JA);

		assertThat(response.periodType()).isEqualTo(PeriodType.WEEKLY);
		assertThat(response.genre()).isEqualTo("GGGA");
		assertThat(response.period()).isEqualTo(WEEK);
		assertThat(response.items()).extracting(RankingItem::rank).containsExactly(1, 2, 3, 4);
		assertThat(response.items()).extracting(i -> i.performance().performanceId())
			.containsExactly("PF2", "PF3", "PF4", "PF6");
		// 「今日」は Clock から（06 の 3.1）、評価は計算しない（03 の 7.2）
		verify(rankingMapper).findLatestCompleted(PeriodType.WEEKLY, "GGGA", TODAY);
		verify(assembler).assemble(summaryRows, Lang.JA, TODAY, false);
	}

	@Test
	void getRankingWithoutDisplayablePeriodReturnsNullPeriodAndEmptyItems() {
		when(rankingMapper.findLatestCompleted(PeriodType.MONTHLY, "ALL", TODAY)).thenReturn(Optional.empty());

		RankingResponse response = service.getRanking(PeriodType.MONTHLY, "ALL", Lang.KO);

		assertThat(response).isEqualTo(new RankingResponse(PeriodType.MONTHLY, "ALL", null, List.of()));
		verify(rankingMapper, never()).findTopVisible(anyLong(), anyInt());
		verify(assembler, never()).assemble(any(), any(), any(), eq(false));
	}

	@Test
	void getRankingWithZeroRowsPeriodKeepsPeriod() {
		// 0 件でも収集が終わった期間（03 の 4.9）。period は出し、items は []
		when(rankingMapper.findLatestCompleted(PeriodType.DAILY, "ALL", TODAY))
			.thenReturn(Optional.of(new CollectionRow(11, DAY.start(), DAY.end())));
		when(rankingMapper.findTopVisible(11, 10)).thenReturn(List.of());
		when(assembler.assemble(List.of(), Lang.KO, TODAY, false)).thenReturn(List.of());

		RankingResponse response = service.getRanking(PeriodType.DAILY, "ALL", Lang.KO);

		assertThat(response).isEqualTo(new RankingResponse(PeriodType.DAILY, "ALL", DAY, List.of()));
	}

	@Test
	void returnsOnlyCombinationsContainingThePerformanceInOrder() {
		collection(PeriodType.DAILY, "ALL", 11, DAY, "PF1", "PF2", "PF3");
		collection(PeriodType.DAILY, "GGGA", 12, DAY, "PF9");
		collection(PeriodType.WEEKLY, "ALL", 21, WEEK, "PF3");
		// WEEKLY・GGGA は表示できる期間がない
		when(rankingMapper.findLatestCompleted(PeriodType.WEEKLY, "GGGA", TODAY)).thenReturn(Optional.empty());
		collection(PeriodType.MONTHLY, "ALL", 31, MONTH);
		collection(PeriodType.MONTHLY, "GGGA", 32, MONTH, "PF1", "PF3");

		List<RankingBadge> badges = service.findRankingsOf("PF3", "GGGA", TODAY);

		assertThat(badges).containsExactly(new RankingBadge(PeriodType.DAILY, "ALL", 3, DAY),
				new RankingBadge(PeriodType.WEEKLY, "ALL", 1, WEEK),
				new RankingBadge(PeriodType.MONTHLY, "GGGA", 2, MONTH));
	}

	@Test
	void ranksAreRenumberedFromOneAfterExcludedRows() {
		// SQL が除いた後の行（提供元の 1, 2, 4, 4, 7 位）。並んだ順に 1〜5 に振り直す（03 の 9.1）
		when(rankingMapper.findLatestCompleted(any(), anyString(), any())).thenReturn(Optional.empty());
		when(rankingMapper.findLatestCompleted(PeriodType.DAILY, "ALL", TODAY))
			.thenReturn(Optional.of(new CollectionRow(11, DAY.start(), DAY.end())));
		when(rankingMapper.findTopVisible(11, 10)).thenReturn(List.of(entry(1, "PF1"), entry(2, "PF2"),
				entry(4, "PF4"), entry(4, "PF5"), entry(7, "PF7")));

		assertThat(service.findRankingsOf("PF5", "AAAA", TODAY))
			.containsExactly(new RankingBadge(PeriodType.DAILY, "ALL", 4, DAY));
		assertThat(service.findRankingsOf("PF7", "AAAA", TODAY))
			.containsExactly(new RankingBadge(PeriodType.DAILY, "ALL", 5, DAY));
	}

	@Test
	void hiddenThirdRankClosesGapSoDisplayedRanksAreOneToFour() {
		// 決定 R-3: 提供元の 3 位が非表示で SQL に除かれ、1, 2, 4, 5 位だけが残る。表示は 1, 2, 3, 4（03 の 9.1）
		when(rankingMapper.findLatestCompleted(any(), anyString(), any())).thenReturn(Optional.empty());
		when(rankingMapper.findLatestCompleted(PeriodType.DAILY, "ALL", TODAY))
			.thenReturn(Optional.of(new CollectionRow(11, DAY.start(), DAY.end())));
		List<RankingEntryRow> rows = List.of(entry(1, "PF1"), entry(2, "PF2"), entry(4, "PF4"), entry(5, "PF5"));
		when(rankingMapper.findTopVisible(11, 10)).thenReturn(rows);
		List<PerformanceSummaryRow> summaryRows = rows.stream().map(RankingEntryRow::toSummaryRow).toList();
		when(assembler.assemble(summaryRows, Lang.JA, TODAY, false))
			.thenReturn(summaryRows.stream().map(RankingServiceTest::card).toList());

		RankingResponse response = service.getRanking(PeriodType.DAILY, "ALL", Lang.JA);

		assertThat(response.items()).extracting(RankingItem::rank).containsExactly(1, 2, 3, 4);
		assertThat(response.items()).extracting(i -> i.performance().performanceId())
			.containsExactly("PF1", "PF2", "PF4", "PF5");
		// 詳細のバッジも同じ振り直しの順位（提供元 4 位 → 3 位）
		assertThat(service.findRankingsOf("PF4", "AAAA", TODAY))
			.containsExactly(new RankingBadge(PeriodType.DAILY, "ALL", 3, DAY));
	}

	@Test
	void visibleTopAsksForTopTenOfLatestCompletedPeriod() {
		when(rankingMapper.findLatestCompleted(PeriodType.WEEKLY, "ALL", TODAY))
			.thenReturn(Optional.of(new CollectionRow(21, WEEK.start(), WEEK.end())));
		when(rankingMapper.findTopVisible(21, 10)).thenReturn(List.of(entry(3, "PF3"), entry(5, "PF5")));

		Optional<VisibleTop> top = service.findVisibleTop(PeriodType.WEEKLY, "ALL", TODAY);

		assertThat(top).isPresent();
		assertThat(top.get().period()).isEqualTo(WEEK);
		assertThat(top.get().entries()).extracting(VisibleTop.Ranked::rank).containsExactly(1, 2);
		assertThat(top.get().entries()).extracting(e -> e.row().performanceId()).containsExactly("PF3", "PF5");
		verify(rankingMapper).findTopVisible(21, 10);
	}

	@Test
	void noDisplayablePeriodGivesNoBadges() {
		when(rankingMapper.findLatestCompleted(any(), anyString(), any())).thenReturn(Optional.empty());

		assertThat(service.findRankingsOf("PF1", "GGGA", TODAY)).isEmpty();
		assertThat(service.findVisibleTop(PeriodType.MONTHLY, "ALL", TODAY)).isEmpty();
		verify(rankingMapper, never()).findTopVisible(anyLong(), anyInt());
	}

	/** WEEK（11-16〜22）の直前の週 */
	private static final Period PREV_WEEK = new Period(LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 15));

	/** DAY（11-26）の前日 */
	private static final Period PREV_DAY = new Period(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 11, 25));

	@Test
	void getRisingWithoutDisplayablePeriodIsNoRanking() {
		when(rankingMapper.findLatestCompleted(PeriodType.WEEKLY, "ALL", TODAY)).thenReturn(Optional.empty());

		RisingResponse response = service.getRising(PeriodType.WEEKLY, "ALL", Lang.KO);

		assertThat(response)
			.isEqualTo(new RisingResponse(PeriodType.WEEKLY, "ALL", "NO_RANKING", null, null, List.of()));
		verify(rankingMapper, never()).findCollection(any(), any(), any());
		verify(rankingMapper, never()).findTopVisible(anyLong(), anyInt());
		verify(assembler, never()).assemble(any(), any(), any(), eq(false));
	}

	@Test
	void getRisingWithoutPreviousCollectionIsNoPreviousRankingWithBothPeriods() {
		when(rankingMapper.findLatestCompleted(PeriodType.WEEKLY, "GGGA", TODAY))
			.thenReturn(Optional.of(new CollectionRow(21, WEEK.start(), WEEK.end())));
		when(rankingMapper.findCollection(PeriodType.WEEKLY, "GGGA", PREV_WEEK.start())).thenReturn(Optional.empty());

		RisingResponse response = service.getRising(PeriodType.WEEKLY, "GGGA", Lang.KO);

		// 直前の期間は暦から計算した週（11-09〜15）。記録がなくても値を入れる（P-17）
		assertThat(response).isEqualTo(
				new RisingResponse(PeriodType.WEEKLY, "GGGA", "NO_PREVIOUS_RANKING", WEEK, PREV_WEEK, List.of()));
		verify(rankingMapper).findCollection(PeriodType.WEEKLY, "GGGA", LocalDate.of(2026, 11, 9));
		verify(rankingMapper, never()).findTopVisible(anyLong(), anyInt());
	}

	@Test
	void getRisingComparesRenumberedTopsAndAssemblesCardsInResultOrder() {
		Period prevMonth = new Period(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30));
		when(rankingMapper.findLatestCompleted(PeriodType.MONTHLY, "ALL", TODAY))
			.thenReturn(Optional.of(new CollectionRow(31, MONTH.start(), MONTH.end())));
		when(rankingMapper.findCollection(PeriodType.MONTHLY, "ALL", prevMonth.start()))
			.thenReturn(Optional.of(new CollectionRow(30, prevMonth.start(), prevMonth.end())));
		// SQL が除いた後の行。振り直すと 現在: A=1, C=2, K=3 / 直前: B=1, A=2, C=3（提供元の順位では比べない）
		when(rankingMapper.findTopVisible(31, 10)).thenReturn(List.of(entry(1, "A"), entry(3, "C"), entry(5, "K")));
		when(rankingMapper.findTopVisible(30, 10)).thenReturn(List.of(entry(2, "B"), entry(3, "A"), entry(4, "C")));
		// 結果の順: K（NEW、3 位）→ A（2→1 ▲1）→ C（3→2 ▲1）
		List<PerformanceSummaryRow> summaryRows = List.of(entry(5, "K").toSummaryRow(), entry(1, "A").toSummaryRow(),
				entry(3, "C").toSummaryRow());
		when(assembler.assemble(summaryRows, Lang.JA, TODAY, false))
			.thenReturn(summaryRows.stream().map(RankingServiceTest::card).toList());

		RisingResponse response = service.getRising(PeriodType.MONTHLY, "ALL", Lang.JA);

		assertThat(response.periodType()).isEqualTo(PeriodType.MONTHLY);
		assertThat(response.genre()).isEqualTo("ALL");
		assertThat(response.availability()).isEqualTo("AVAILABLE");
		assertThat(response.currentPeriod()).isEqualTo(MONTH);
		assertThat(response.previousPeriod()).isEqualTo(prevMonth);
		assertThat(response.items())
			.extracting(RisingItem::rank, RisingItem::movement, RisingItem::rise, i -> i.performance().performanceId())
			.containsExactly(tuple(3, "NEW", null, "K"), tuple(1, "UP", 1, "A"), tuple(2, "UP", 1, "C"));
		// カードは1回でまとめて組み立てる。評価は計算しない（03 の 7.2）
		verify(assembler).assemble(summaryRows, Lang.JA, TODAY, false);
	}

	@Test
	void getRisingWithNoRiseReturnsCurrentTopAsNone() {
		when(rankingMapper.findLatestCompleted(PeriodType.DAILY, "ALL", TODAY))
			.thenReturn(Optional.of(new CollectionRow(11, DAY.start(), DAY.end())));
		when(rankingMapper.findCollection(PeriodType.DAILY, "ALL", PREV_DAY.start()))
			.thenReturn(Optional.of(new CollectionRow(10, PREV_DAY.start(), PREV_DAY.end())));
		List<RankingEntryRow> rows = List.of(entry(1, "A"), entry(2, "B"));
		when(rankingMapper.findTopVisible(11, 10)).thenReturn(rows);
		when(rankingMapper.findTopVisible(10, 10)).thenReturn(rows);
		List<PerformanceSummaryRow> summaryRows = rows.stream().map(RankingEntryRow::toSummaryRow).toList();
		when(assembler.assemble(summaryRows, Lang.KO, TODAY, false))
			.thenReturn(summaryRows.stream().map(RankingServiceTest::card).toList());

		RisingResponse response = service.getRising(PeriodType.DAILY, "ALL", Lang.KO);

		assertThat(response.availability()).isEqualTo("NO_RISE");
		assertThat(response.currentPeriod()).isEqualTo(DAY);
		assertThat(response.previousPeriod()).isEqualTo(PREV_DAY);
		assertThat(response.items())
			.extracting(RisingItem::rank, RisingItem::movement, RisingItem::rise, i -> i.performance().performanceId())
			.containsExactly(tuple(1, "NONE", null, "A"), tuple(2, "NONE", null, "B"));
	}

	@Test
	void getRisingWithZeroCurrentRowsIsAvailableWithNoItems() {
		when(rankingMapper.findLatestCompleted(PeriodType.DAILY, "ALL", TODAY))
			.thenReturn(Optional.of(new CollectionRow(11, DAY.start(), DAY.end())));
		when(rankingMapper.findCollection(PeriodType.DAILY, "ALL", PREV_DAY.start()))
			.thenReturn(Optional.of(new CollectionRow(10, PREV_DAY.start(), PREV_DAY.end())));
		when(rankingMapper.findTopVisible(11, 10)).thenReturn(List.of());
		when(rankingMapper.findTopVisible(10, 10)).thenReturn(List.of(entry(1, "A")));
		when(assembler.assemble(List.of(), Lang.KO, TODAY, false)).thenReturn(List.of());

		RisingResponse response = service.getRising(PeriodType.DAILY, "ALL", Lang.KO);

		assertThat(response)
			.isEqualTo(new RisingResponse(PeriodType.DAILY, "ALL", "AVAILABLE", DAY, PREV_DAY, List.of()));
	}

	@Test
	void getGenreTrendWithoutDataReturnsNulls() {
		when(rankingMapper.findLatestGenreTrendPeriod()).thenReturn(Optional.empty());

		assertThat(service.getGenreTrend()).isEqualTo(new GenreTrendResponse(null, null, List.of()));
		verify(rankingMapper, never()).findGenreTrends(any());
	}

	@Test
	void getGenreTrendWithPeriodButNoRowsReturnsNulls() {
		Period period = new Period(LocalDate.of(2026, 10, 28), LocalDate.of(2026, 11, 26));
		when(rankingMapper.findLatestGenreTrendPeriod()).thenReturn(Optional.of(period));
		when(rankingMapper.findGenreTrends(period)).thenReturn(List.of());

		assertThat(service.getGenreTrend()).isEqualTo(new GenreTrendResponse(null, null, List.of()));
	}

	@Test
	void getGenreTrendRoundsShareHalfUpAndKeepsSqlOrder() {
		Period period = new Period(LocalDate.of(2026, 10, 28), LocalDate.of(2026, 11, 26));
		when(rankingMapper.findLatestGenreTrendPeriod()).thenReturn(Optional.of(period));
		// SQL の順（保存した割合の大きい順 → コードの順）のまま返す
		when(rankingMapper.findGenreTrends(period)).thenReturn(List.of(
				new GenreTrendRow("GGGA", 52031, new BigDecimal("41.250000"), "NATIONAL"),
				new GenreTrendRow("AAAA", 30000, new BigDecimal("23.749999"), "NATIONAL"),
				new GenreTrendRow("CCCA", 100, new BigDecimal("0.050000"), "NATIONAL"),
				new GenreTrendRow("BBBC", 0, new BigDecimal("0.000000"), "NATIONAL")));

		GenreTrendResponse response = service.getGenreTrend();

		assertThat(response.period()).isEqualTo(period);
		assertThat(response.basis()).isEqualTo("NATIONAL");
		// HALF_UP: 41.25 → 41.3、23.749999 → 23.7、0.05 → 0.1
		assertThat(response.items()).containsExactly(new GenreTrendItem("GGGA", 52031, new BigDecimal("41.3")),
				new GenreTrendItem("AAAA", 30000, new BigDecimal("23.7")),
				new GenreTrendItem("CCCA", 100, new BigDecimal("0.1")),
				new GenreTrendItem("BBBC", 0, new BigDecimal("0.0")));
	}

	private void collection(PeriodType type, String genre, long id, Period period, String... performanceIds) {
		when(rankingMapper.findLatestCompleted(type, genre, TODAY))
			.thenReturn(Optional.of(new CollectionRow(id, period.start(), period.end())));
		List<RankingEntryRow> rows = new ArrayList<>();
		for (int i = 0; i < performanceIds.length; i++) {
			rows.add(entry(i + 1, performanceIds[i]));
		}
		when(rankingMapper.findTopVisible(id, 10)).thenReturn(rows);
	}

	private static RankingEntryRow entry(int providerRank, String performanceId) {
		return new RankingEntryRow(providerRank, 100 + providerRank, performanceId, "공연", LocalDate.of(2026, 11, 1),
				LocalDate.of(2026, 12, 31), "GGGA", "FC1", "극장", null, false);
	}

	private static PerformanceSummary card(PerformanceSummaryRow row) {
		LocalizedText title = new LocalizedText(row.title(), row.title(), false);
		return new PerformanceSummary(row.performanceId(), title,
				new VenueRef(row.venueId(), new LocalizedText(row.venueName(), row.venueName(), false)),
				row.startDate(), row.endDate(), row.genreCode(), PerformanceStatus.ONGOING, row.posterUrl(),
				row.hasAward(), null);
	}

}
