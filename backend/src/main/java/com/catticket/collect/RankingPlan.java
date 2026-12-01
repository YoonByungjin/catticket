package com.catticket.collect;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.catticket.collect.row.RankingCollectionKey;
import com.catticket.common.code.Genre;
import com.catticket.common.code.PeriodType;
import com.catticket.ranking.RankingTarget;

/**
 * S2 の計画（05 の 3.4 の「照会する組と「終わっていない」の判定」、06 の 4.9）。
 * 収集の完了の記録（ranking_collection の行）がある組は終わっている。行のない組（未照会・未集計・失敗・上限や遮断で照会できなかった組）を照会する。
 *
 * @param targets   対象の 6 期間（照会の順。RankingPeriods.collectTargets）
 * @param completed 対象の期間のうち完了の記録がある組
 */
public record RankingPlan(List<RankingTarget> targets, Set<RankingCollectionKey> completed) {

	// 一意の組（期間の種類・ジャンル・期間の初日）。period.end は比べない（ranking_collection の一意制約と同じ）
	private record Id(PeriodType type, String genreCode, LocalDate start) {
	}

	public RankingPlan {
		targets = List.copyOf(targets);
		completed = Set.copyOf(completed);
	}

	private Set<Id> completedIds() {
		Set<Id> ids = new HashSet<>();
		for (RankingCollectionKey key : completed) {
			ids.add(new Id(key.periodType(), key.genreCode(), key.period().start()));
		}
		return ids;
	}

	public boolean isCompleted(RankingCollectionKey key) {
		return completedIds().contains(new Id(key.periodType(), key.genreCode(), key.period().start()));
	}

	/**
	 * 計画の回数 = 対象の期間 × (全体 + 9 ジャンル) のうち、終わっていない組の数（0〜60）。
	 * 全体が未集計なら実際の照会は 1 回で済むが、多めに見て組の数を数える。
	 */
	public int plannedCalls() {
		Set<Id> done = completedIds();
		int count = 0;
		for (RankingTarget target : targets) {
			if (!done.contains(new Id(target.type(), RankingCollectionKey.ALL, target.period().start()))) {
				count++;
			}
			for (Genre genre : Genre.values()) {
				if (!done.contains(new Id(target.type(), genre.code(), target.period().start()))) {
					count++;
				}
			}
		}
		return count;
	}

}
