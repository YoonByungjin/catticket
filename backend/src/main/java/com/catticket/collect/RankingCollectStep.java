package com.catticket.collect;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.catticket.collect.client.KopisCallLimitException;
import com.catticket.collect.client.KopisClient;
import com.catticket.collect.client.KopisFatalException;
import com.catticket.collect.client.KopisRetryableException;
import com.catticket.collect.client.KopisStoppedException;
import com.catticket.collect.client.xml.KopisBoxOfficeItem;
import com.catticket.collect.row.RankingCollectionKey;
import com.catticket.collect.row.RankingEntryInsert;
import com.catticket.common.batch.BatchContext;
import com.catticket.common.batch.BatchRunRecorder;
import com.catticket.common.batch.StepResult;
import com.catticket.common.batch.StepSummary;
import com.catticket.common.code.Genre;
import com.catticket.ranking.RankingPeriods;
import com.catticket.ranking.RankingTarget;

/**
 * B-01 の S2 人気順位の収集（05 の 3.4、06 の 4.9）。
 * 6 期間 × (全体 + 9 ジャンル) の組のうち、収集の完了の記録がない組だけを照会する。
 * 期間ごとに全体を先に照会し、0 件なら未集計（何も保存しない）、1 件以上なら全体と終わっていないジャンルを組ごとに入れ替える。
 */
@Component
public class RankingCollectStep {

	public static final String NAME = "S2";

	private static final Logger log = LoggerFactory.getLogger(RankingCollectStep.class);

	private final KopisClient client;

	private final RankingSaveService saveService;

	private final CollectMapper collectMapper;

	public RankingCollectStep(KopisClient client, RankingSaveService saveService, CollectMapper collectMapper) {
		this.client = client;
		this.saveService = saveService;
		this.collectMapper = collectMapper;
	}

	/**
	 * S2 の計画（KOPIS は呼ばない）。DailyCollectJob が S1 の前に呼び、S2 の上限をその日の計画で決める（05 の 3.5）。
	 * S1 は順位のテーブルを書かないので、S2 の時点でも同じ計画になる。
	 */
	public RankingPlan plan(LocalDate today) {
		List<RankingTarget> targets = RankingPeriods.collectTargets(today);
		return new RankingPlan(targets, Set.copyOf(collectMapper.findCompletedCollectionKeys(targets)));
	}

	/**
	 * @param plan 実行の初めに作った計画（{@link #plan(LocalDate)}）
	 * @param ids  対象の 6 期間の DB の順位の行の公演 ID を順に足す（S4 の入力。DailyCollectJob がメモリで渡す。06 の 5.3）。
	 *             照会しなかった完了済みの組の分も含め、止まったときも足す
	 */
	public StepResult run(BatchContext ctx, RankingPlan plan, Set<String> ids) {
		StepSummary summary = new StepSummary();
		summary.add("planned", plan.plannedCalls());
		UnitFailures failures = new UnitFailures(summary, log);
		RuntimeException stoppedBy = null;
		// 読み出しの失敗で元の原因（保存の失敗など）が消えないよう、finally で付けるために持つ
		Throwable pending = null;
		try {
			if (plan.plannedCalls() > 0) {
				collect(ctx, plan, summary, failures);
			}
		}
		catch (KopisStoppedException | KopisCallLimitException e) {
			// 止まっても保存した組と件数を残す（06 の 4.9 の「ステップ側の扱い」）
			stoppedBy = e;
			if (e instanceof KopisCallLimitException) {
				summary.increment("callLimitReached");
			}
		}
		catch (RuntimeException | Error e) {
			pending = e;
			throw e;
		}
		finally {
			// 完了した組を取り直さなくなったので、S4 が止まった日の残りを翌日以降に取れるよう、照会の有無によらず DB から渡す
			try {
				List<String> rankingIds = collectMapper.findRankingKopisIds(plan.targets());
				ids.addAll(rankingIds);
				summary.add("rankingIds", rankingIds.size());
			}
			catch (RuntimeException e) {
				if (pending == null) {
					throw e;
				}
				// 前の例外を投げ続け、読み出しの失敗は suppressed として残す
				pending.addSuppressed(e);
			}
		}
		long collected = summary.get("collected");
		if (stoppedBy != null) {
			log.warn("S2 stopped: {} {}", BatchRunRecorder.describe(stoppedBy), summary);
			return StepResult.failure(collected, summary, BatchRunRecorder.describe(stoppedBy));
		}
		log.info("S2 finished: {}", summary);
		if (failures.any()) {
			return StepResult.failure(collected, summary, failures.message());
		}
		return StepResult.success(collected, summary);
	}

	private void collect(BatchContext ctx, RankingPlan plan, StepSummary summary, UnitFailures failures) {
		for (RankingTarget target : plan.targets()) {
			RankingCollectionKey all = new RankingCollectionKey(target.type(), RankingCollectionKey.ALL,
					target.period());
			if (plan.isCompleted(all)) {
				summary.increment("alreadyCompleted");
			}
			else {
				Optional<List<KopisBoxOfficeItem>> overall = query(all, Optional.empty(), failures);
				if (overall.isEmpty()) {
					// 全体が失敗した期間は、全体が 0 件か分からないのでジャンルも照会しない（05 の 3.4）
					continue;
				}
				if (overall.get().isEmpty()) {
					// 集計の前と 0 件は同じ空の応答なので未集計とみなす（記録しないので次の実行で取り直す。R-62）
					summary.increment("notYetAvailable");
					summary.addDetail("notYetAvailable", target.type() + "|" + target.period().start());
					continue;
				}
				save(all, overall.get(), ctx, summary);
			}
			for (Genre genre : Genre.values()) {
				RankingCollectionKey key = new RankingCollectionKey(target.type(), genre.code(), target.period());
				if (plan.isCompleted(key)) {
					summary.increment("alreadyCompleted");
					continue;
				}
				// その期間に集計があることは全体で分かっているので、ジャンルの 0 件は 0 件として完了を記録する
				query(key, Optional.of(genre), failures).ifPresent(items -> save(key, items, ctx, summary));
			}
		}
	}

	private Optional<List<KopisBoxOfficeItem>> query(RankingCollectionKey key, Optional<Genre> genre,
			UnitFailures failures) {
		try {
			return Optional.of(client.boxOffice(key.period(), genre));
		}
		catch (KopisRetryableException | KopisFatalException e) {
			// 失敗した組は行も記録も変えない（前の実行で保存した内容が残る）
			failures.record("ranking " + key, e);
			return Optional.empty();
		}
	}

	private void save(RankingCollectionKey key, List<KopisBoxOfficeItem> items, BatchContext ctx,
			StepSummary summary) {
		List<RankingEntryInsert> entries = toEntries(key, items, summary);
		saveService.replace(key, entries, ctx.now());
		summary.increment("collected");
		summary.add("rows", entries.size());
	}

	// 順位・公演 ID が使えない行と、同じ組の同じ公演の2行目は保存しない（一意制約に当たる前に記録して除く）
	static List<RankingEntryInsert> toEntries(RankingCollectionKey key, List<KopisBoxOfficeItem> items,
			StepSummary summary) {
		List<RankingEntryInsert> entries = new ArrayList<>();
		Set<String> ids = new HashSet<>();
		for (KopisBoxOfficeItem item : items) {
			Integer rank = rank(item.rnum());
			if (rank == null || !ProviderValues.isValidId(item.mt20id()) || !ids.add(item.mt20id())) {
				KopisPerformanceImporter.note(summary, CollectNote.of("skippedRow",
						key + "|" + ProviderValues.detailValue(item.rnum()) + "|"
								+ ProviderValues.detailValue(item.mt20id())));
				continue;
			}
			entries.add(new RankingEntryInsert(rank, item.mt20id()));
		}
		return entries;
	}

	private static Integer rank(String rnum) {
		if (rnum == null) {
			return null;
		}
		try {
			int value = Integer.parseInt(rnum);
			return value >= 1 ? value : null;
		}
		catch (NumberFormatException e) {
			return null;
		}
	}

}
