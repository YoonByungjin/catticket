package com.catticket.collect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import com.catticket.collect.client.KopisCallLimitException;
import com.catticket.collect.client.KopisClient;
import com.catticket.collect.client.KopisFatalException;
import com.catticket.collect.client.KopisRetryableException;
import com.catticket.collect.client.KopisStopReason;
import com.catticket.collect.client.KopisStoppedException;
import com.catticket.collect.client.xml.KopisBoxOfficeItem;
import com.catticket.collect.row.RankingCollectionKey;
import com.catticket.collect.row.RankingEntryInsert;
import com.catticket.common.batch.BatchContext;
import com.catticket.common.batch.StepResult;
import com.catticket.common.batch.StepSummary;
import com.catticket.common.code.Genre;
import com.catticket.common.code.PeriodType;
import com.catticket.common.display.Period;
import com.catticket.ranking.RankingPeriods;
import com.catticket.ranking.RankingTarget;

/**
 * RankingCollectStep（S2。05 の 3.4、06 の 4.9）。クライアント・保存・CollectMapper はモック。
 */
class RankingCollectStepTest {

	/** 火曜日 */
	private static final LocalDate TODAY = LocalDate.of(2026, 11, 24);

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 24, 6, 0, 0);

	private static final BatchContext CTX = new BatchContext(1L, NOW, TODAY);

	/** 日次の現在の期間（前日） */
	private static final Period YESTERDAY = new Period(LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 23));

	private static final Period LAST_WEEK = new Period(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 22));

	private static final Period LAST_MONTH = new Period(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

	/** 日次の直前の期間（前々日） */
	private static final Period DAY_BEFORE = new Period(LocalDate.of(2026, 11, 22), LocalDate.of(2026, 11, 22));

	private static final List<RankingTarget> TARGETS = RankingPeriods.collectTargets(TODAY);

	private final KopisClient client = mock(KopisClient.class);

	private final RankingSaveService saveService = mock(RankingSaveService.class);

	private final CollectMapper collectMapper = mock(CollectMapper.class);

	private final RankingCollectStep step = new RankingCollectStep(client, saveService, collectMapper);

	private final Set<String> ids = new LinkedHashSet<>();

	@BeforeEach
	void setUp() {
		when(client.boxOffice(any(), any())).thenReturn(List.of(new KopisBoxOfficeItem("1", "PF1")));
		when(collectMapper.findCompletedCollectionKeys(any())).thenReturn(List.of());
		when(collectMapper.findRankingKopisIds(any())).thenReturn(List.of());
	}

	private static List<RankingCollectionKey> keysOf(RankingTarget target) {
		List<RankingCollectionKey> keys = new ArrayList<>();
		keys.add(new RankingCollectionKey(target.type(), RankingCollectionKey.ALL, target.period()));
		for (Genre g : Genre.values()) {
			keys.add(new RankingCollectionKey(target.type(), g.code(), target.period()));
		}
		return keys;
	}

	private static List<RankingCollectionKey> allKeys() {
		List<RankingCollectionKey> keys = new ArrayList<>();
		TARGETS.forEach(t -> keys.addAll(keysOf(t)));
		return keys;
	}

	/** 前日の 10 組だけが終わっていない（ふだんの日） */
	private RankingPlan usualDay() {
		List<RankingCollectionKey> completed = allKeys();
		completed.removeIf(k -> k.period().equals(YESTERDAY));
		when(collectMapper.findCompletedCollectionKeys(TARGETS)).thenReturn(completed);
		return step.plan(TODAY);
	}

	@Test
	void planReadsTheCompletedGroupsOfTheSixTargetsNewestFirst() {
		RankingPlan plan = usualDay();

		verify(collectMapper).findCompletedCollectionKeys(TARGETS);
		// 前日 → 先週 → 先月 → 前々日 → その前の週 → 先々月
		assertThat(TARGETS).extracting(RankingTarget::period)
			.containsExactly(YESTERDAY, LAST_WEEK, LAST_MONTH, DAY_BEFORE,
					new Period(LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 15)),
					new Period(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)));
		assertThat(plan.targets()).isEqualTo(TARGETS);
		// 60 − 完了の組の数
		assertThat(plan.plannedCalls()).isEqualTo(10);
		// 何も終わっていない（本番の最初）→ 60
		when(collectMapper.findCompletedCollectionKeys(TARGETS)).thenReturn(List.of());
		assertThat(step.plan(TODAY).plannedCalls()).isEqualTo(60);
		verify(client, never()).boxOffice(any(), any());
	}

	@Test
	void usualDayQueriesOnlyYesterdaysTenGroups() {
		StepResult result = step.run(CTX, usualDay(), ids);

		verify(client, times(10)).boxOffice(eq(YESTERDAY), any());
		verify(client, times(10)).boxOffice(any(), any());
		verify(saveService, times(10)).replace(any(), any(), eq(NOW));
		assertThat(result.success()).isTrue();
		assertThat(result.processedCount()).isEqualTo(10);
		assertThat(result.summary().get("planned")).isEqualTo(10);
		assertThat(result.summary().get("alreadyCompleted")).isEqualTo(50);
		assertThat(result.summary().get("collected")).isEqualTo(10);
	}

	@Test
	void firstRunQueriesCurrentPeriodsFirstAndAllBeforeGenres() {
		StepResult result = step.run(CTX, step.plan(TODAY), ids);

		// 6 期間 × (全体 + 9 ジャンル) = 60 回
		verify(client, times(60)).boxOffice(any(), any());
		assertThat(result.summary().get("collected")).isEqualTo(60);
		assertThat(result.summary().get("alreadyCompleted")).isZero();
		InOrder order = inOrder(client, saveService);
		order.verify(client).boxOffice(YESTERDAY, Optional.empty());
		order.verify(saveService)
			.replace(new RankingCollectionKey(PeriodType.DAILY, "ALL", YESTERDAY),
					List.of(new RankingEntryInsert(1, "PF1")), NOW);
		for (Genre g : Genre.values()) {
			order.verify(client).boxOffice(YESTERDAY, Optional.of(g));
		}
		order.verify(client).boxOffice(LAST_WEEK, Optional.empty());
		order.verify(client).boxOffice(LAST_MONTH, Optional.empty());
		order.verify(client).boxOffice(DAY_BEFORE, Optional.empty());
	}

	@Test
	void completedAllIsNotQueriedAndOnlyMissingGenresAre() {
		// 前日の全体と 6 ジャンルは終わっている。AAAA・GGGA・CCCA だけが終わっていない
		List<RankingCollectionKey> completed = allKeys();
		completed.removeIf(
				k -> k.period().equals(YESTERDAY) && Set.of("AAAA", "GGGA", "CCCA").contains(k.genreCode()));
		when(collectMapper.findCompletedCollectionKeys(TARGETS)).thenReturn(completed);
		when(client.boxOffice(YESTERDAY, Optional.of(Genre.GGGA))).thenReturn(List.of());

		StepResult result = step.run(CTX, step.plan(TODAY), ids);

		verify(client, never()).boxOffice(YESTERDAY, Optional.empty());
		verify(client).boxOffice(YESTERDAY, Optional.of(Genre.AAAA));
		verify(client).boxOffice(YESTERDAY, Optional.of(Genre.GGGA));
		verify(client).boxOffice(YESTERDAY, Optional.of(Genre.CCCA));
		verify(client, times(3)).boxOffice(any(), any());
		// 0 件のジャンルも 0 件で完了を記録する
		verify(saveService).replace(new RankingCollectionKey(PeriodType.DAILY, "GGGA", YESTERDAY), List.of(), NOW);
		assertThat(result.summary().get("planned")).isEqualTo(3);
		assertThat(result.summary().get("alreadyCompleted")).isEqualTo(57);
		assertThat(result.summary().get("collected")).isEqualTo(3);
	}

	@Test
	void emptyAllMeansNotYetAvailableAndSkipsGenres() {
		// 前日の分がまだ集計されていない
		when(client.boxOffice(YESTERDAY, Optional.empty())).thenReturn(List.of());

		StepResult result = step.run(CTX, usualDay(), ids);

		verify(client, times(1)).boxOffice(any(), any());
		verify(saveService, never()).replace(any(), any(), any());
		assertThat(result.success()).isTrue();
		assertThat(result.summary().get("notYetAvailable")).isEqualTo(1);
		assertThat(result.summary().details("notYetAvailable")).containsExactly("DAILY|2026-11-23");
		assertThat(result.summary().get("collected")).isZero();
	}

	@Test
	void failedAllSkipsItsGenresAndOtherPeriodsContinue() {
		when(client.boxOffice(LAST_WEEK, Optional.empty()))
			.thenThrow(new KopisRetryableException("KOPIS boxoffice HTTP 503"));

		StepResult result = step.run(CTX, step.plan(TODAY), ids);

		verify(client, never()).boxOffice(eq(LAST_WEEK), eq(Optional.of(Genre.AAAA)));
		verify(client).boxOffice(LAST_MONTH, Optional.of(Genre.AAAA));
		assertThat(result.success()).isFalse();
		assertThat(result.processedCount()).isEqualTo(50);
		assertThat(result.summary().get("failed")).isEqualTo(1);
		assertThat(result.errorMessage()).isEqualTo(
				"1 failed; first: ranking WEEKLY|2026-11-16|ALL: KopisRetryableException: KOPIS boxoffice HTTP 503");
	}

	@Test
	void failedGenreDoesNotStopOtherGenres() {
		when(client.boxOffice(YESTERDAY, Optional.of(Genre.GGGA)))
			.thenThrow(new KopisFatalException("KOPIS boxoffice returncode=99 errmsg=x"));

		StepResult result = step.run(CTX, usualDay(), ids);

		verify(saveService, never()).replace(eq(new RankingCollectionKey(PeriodType.DAILY, "GGGA", YESTERDAY)), any(),
				any());
		verify(saveService).replace(eq(new RankingCollectionKey(PeriodType.DAILY, "CCCA", YESTERDAY)), any(), any());
		assertThat(result.success()).isFalse();
		assertThat(result.summary().get("collected")).isEqualTo(9);
	}

	@Test
	void noPlanDoesNotCallKopisAndPassesTheRankingIdsInOrder() {
		when(collectMapper.findCompletedCollectionKeys(TARGETS)).thenReturn(allKeys());
		when(collectMapper.findRankingKopisIds(TARGETS)).thenReturn(List.of("B", "A", "C"));

		StepResult result = step.run(CTX, step.plan(TODAY), ids);

		verify(client, never()).boxOffice(any(), any());
		assertThat(result.success()).isTrue();
		assertThat(result.processedCount()).isZero();
		assertThat(result.summary().get("planned")).isZero();
		assertThat(result.summary().get("rankingIds")).isEqualTo(3);
		// 返った順のまま
		assertThat(ids).containsExactly("B", "A", "C");
	}

	@Test
	void rankingIdsAreReadFromTheDbAfterSaving() {
		when(collectMapper.findRankingKopisIds(TARGETS)).thenReturn(List.of("PF9", "PF1"));

		step.run(CTX, usualDay(), ids);

		// この実行で保存した組の行も含めるため、保存の後に読む
		InOrder order = inOrder(saveService, collectMapper);
		order.verify(saveService, times(10)).replace(any(), any(), any());
		order.verify(collectMapper).findRankingKopisIds(TARGETS);
		assertThat(ids).containsExactly("PF9", "PF1");
	}

	@Test
	void callLimitFailsTheStepKeepingSavedGroupsAndRankingIds() {
		when(collectMapper.findRankingKopisIds(TARGETS)).thenReturn(List.of("PFX", "PF1"));
		// 先週の全体は 2 つ目の期間（前日の 10 組を保存した後）
		when(client.boxOffice(LAST_WEEK, Optional.empty()))
			.thenThrow(new KopisCallLimitException("KOPIS call limit reached in S2: 22/22 (run 49/60)"));

		StepResult result = step.run(CTX, step.plan(TODAY), ids);

		assertThat(result.success()).isFalse();
		assertThat(result.processedCount()).isEqualTo(10);
		assertThat(result.summary().get("collected")).isEqualTo(10);
		assertThat(result.summary().get("callLimitReached")).isEqualTo(1);
		assertThat(result.errorMessage())
			.isEqualTo("KopisCallLimitException: KOPIS call limit reached in S2: 22/22 (run 49/60)");
		assertThat(ids).containsExactly("PFX", "PF1");
		verify(client, times(11)).boxOffice(any(), any());
	}

	@Test
	void stoppedKopisFailsTheStepKeepingSavedGroupsAndRankingIds() {
		when(collectMapper.findRankingKopisIds(TARGETS)).thenReturn(List.of("PF1"));
		when(client.boxOffice(LAST_WEEK, Optional.empty()))
			.thenThrow(new KopisStoppedException(KopisStopReason.BLOCKED, "KOPIS blocked: x", null));

		StepResult result = step.run(CTX, step.plan(TODAY), ids);

		assertThat(result.success()).isFalse();
		assertThat(result.processedCount()).isEqualTo(10);
		assertThat(result.summary().counts()).doesNotContainKey("callLimitReached");
		assertThat(result.errorMessage()).isEqualTo("KopisStoppedException: KOPIS blocked: x");
		assertThat(ids).containsExactly("PF1");
	}

	@Test
	void readFailureAfterAnotherFailureKeepsTheFirstAndSuppressesTheRead() {
		RuntimeException saveFailure = new IllegalStateException("save failed");
		RuntimeException readFailure = new IllegalStateException("read failed");
		doThrow(saveFailure).when(saveService).replace(any(), any(), any());
		when(collectMapper.findRankingKopisIds(TARGETS)).thenThrow(readFailure);
		RankingPlan plan = usualDay();

		assertThatThrownBy(() -> step.run(CTX, plan, ids)).isSameAs(saveFailure)
			.satisfies(e -> assertThat(e.getSuppressed()).containsExactly(readFailure));
		assertThat(ids).isEmpty();
	}

	@Test
	void readFailureAloneIsThrownAsIs() {
		RuntimeException readFailure = new IllegalStateException("read failed");
		when(collectMapper.findRankingKopisIds(TARGETS)).thenThrow(readFailure);
		RankingPlan plan = usualDay();

		assertThatThrownBy(() -> step.run(CTX, plan, ids)).isSameAs(readFailure);
		assertThat(readFailure.getSuppressed()).isEmpty();
	}

	@Test
	void allRowsAreSaved() {
		when(client.boxOffice(YESTERDAY, Optional.empty())).thenReturn(
				List.of(new KopisBoxOfficeItem("1", "PFX"), new KopisBoxOfficeItem("2", "PFY"),
						new KopisBoxOfficeItem("50", "PFZ")));

		StepResult result = step.run(CTX, usualDay(), ids);

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<RankingEntryInsert>> entries = ArgumentCaptor.forClass(List.class);
		verify(saveService).replace(eq(new RankingCollectionKey(PeriodType.DAILY, "ALL", YESTERDAY)),
				entries.capture(), eq(NOW));
		assertThat(entries.getValue()).containsExactly(new RankingEntryInsert(1, "PFX"),
				new RankingEntryInsert(2, "PFY"), new RankingEntryInsert(50, "PFZ"));
		// 全体 3 行 + ジャンル 9 組 × 1 行
		assertThat(result.summary().get("rows")).isEqualTo(12);
	}

	@Test
	void isCompletedIgnoresThePeriodEnd() {
		RankingPlan plan = new RankingPlan(TARGETS, Set.of(new RankingCollectionKey(PeriodType.DAILY, "ALL",
				new Period(YESTERDAY.start(), YESTERDAY.start().plusDays(3)))));

		assertThat(plan.isCompleted(new RankingCollectionKey(PeriodType.DAILY, "ALL", YESTERDAY))).isTrue();
		assertThat(plan.isCompleted(new RankingCollectionKey(PeriodType.DAILY, "AAAA", YESTERDAY))).isFalse();
		assertThat(plan.isCompleted(new RankingCollectionKey(PeriodType.WEEKLY, "ALL", YESTERDAY))).isFalse();
		assertThat(plan.plannedCalls()).isEqualTo(59);
	}

	@Test
	void invalidAndDuplicateRowsAreSkipped() {
		RankingCollectionKey key = new RankingCollectionKey(PeriodType.DAILY, "ALL", YESTERDAY);
		StepSummary summary = new StepSummary();

		List<RankingEntryInsert> entries = RankingCollectStep.toEntries(key,
				List.of(new KopisBoxOfficeItem("1", "PFA"), new KopisBoxOfficeItem("x", "PFB"),
						new KopisBoxOfficeItem("0", "PFC"), new KopisBoxOfficeItem("3", null),
						new KopisBoxOfficeItem("4", "PFA"), new KopisBoxOfficeItem(null, "PFD"),
						new KopisBoxOfficeItem("5", "PFE")),
				summary);

		assertThat(entries).containsExactly(new RankingEntryInsert(1, "PFA"), new RankingEntryInsert(5, "PFE"));
		assertThat(summary.get("skippedRow")).isEqualTo(5);
		assertThat(summary.details("skippedRow")).contains("DAILY|2026-11-23|ALL|4|PFA");
	}

}
