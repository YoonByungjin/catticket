package com.catticket.ranking;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 人気急上昇の計算（03 の 9.3、ADR 0008 4.、01 の F-33）。Spring に依存しない。
 * 入力はどちらも表示できない公演を除いて振り直した上位（03 の 9.1）。
 */
final class RisingCalculator {

	/** F-33 ⑨: NEW が先（現在の順位の順）、次に UP を上昇幅の大きい順 → 現在の順位の順 */
	private static final Comparator<RisingRow> ORDER = Comparator
		.comparing((RisingRow r) -> r.movement() == RisingMovement.NEW ? 0 : 1)
		.thenComparing(r -> r.rise() == null ? 0 : -r.rise())
		.thenComparingInt(r -> r.entry().rank());

	private RisingCalculator() {
	}

	static RisingResult calculate(Optional<VisibleTop> current, Optional<VisibleTop> previous) {
		if (current.isEmpty()) {
			return new RisingResult(RisingAvailability.NO_RANKING, List.of());
		}
		if (previous.isEmpty()) {
			return new RisingResult(RisingAvailability.NO_PREVIOUS_RANKING, List.of());
		}
		List<VisibleTop.Ranked> currentEntries = current.get().entries();
		if (currentEntries.isEmpty()) {
			// 比べる公演がない。画面は「この期間の順位データがありません」（9.3）
			return new RisingResult(RisingAvailability.AVAILABLE, List.of());
		}
		// 公演 ID は1つの組で一意（04 の uk_ranking_entry_collection_performance）
		Map<String, Integer> previousRanks = new HashMap<>();
		for (VisibleTop.Ranked p : previous.get().entries()) {
			previousRanks.put(p.row().performanceId(), p.rank());
		}
		List<RisingRow> rows = new ArrayList<>();
		for (VisibleTop.Ranked c : currentEntries) {
			Integer before = previousRanks.get(c.row().performanceId());
			if (before == null) {
				rows.add(new RisingRow(c, RisingMovement.NEW, null));
			}
			else if (before - c.rank() > 0) {
				rows.add(new RisingRow(c, RisingMovement.UP, before - c.rank()));
			}
		}
		if (rows.isEmpty()) {
			// 上がった公演がないので、現在の上位をそのまま「-」で出す（F-33 ⑪）
			List<RisingRow> none = currentEntries.stream()
				.map(c -> new RisingRow(c, RisingMovement.NONE, null))
				.toList();
			return new RisingResult(RisingAvailability.NO_RISE, none);
		}
		rows.sort(ORDER);
		return new RisingResult(RisingAvailability.AVAILABLE, List.copyOf(rows));
	}

}
