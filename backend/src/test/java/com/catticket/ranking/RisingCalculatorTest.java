package com.catticket.ranking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.catticket.common.display.Period;
import com.catticket.ranking.row.RankingEntryRow;

/**
 * RisingCalculator（06 の 4.4、03 の 9.3、ADR 0008 4.、01 の F-33）。
 * 入力はすでに振り直した上位（03 の 9.1）なので、ここでは順位の番号を直接作る。
 */
class RisingCalculatorTest {

	private static final Period CURRENT = new Period(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1));

	private static final Period PREVIOUS = new Period(LocalDate.of(2026, 10, 19), LocalDate.of(2026, 10, 25));

	@Test
	void noCurrentRankingIsNoRanking() {
		RisingResult result = RisingCalculator.calculate(Optional.empty(), Optional.of(top(PREVIOUS, "A")));

		assertThat(result).isEqualTo(new RisingResult(RisingAvailability.NO_RANKING, List.of()));
		// 直前もないときも NO_RANKING が先（判定の順番）
		assertThat(RisingCalculator.calculate(Optional.empty(), Optional.empty()).availability())
			.isEqualTo(RisingAvailability.NO_RANKING);
	}

	@Test
	void noPreviousRankingIsNoPreviousRanking() {
		RisingResult result = RisingCalculator.calculate(Optional.of(top(CURRENT, "A", "B")), Optional.empty());

		assertThat(result).isEqualTo(new RisingResult(RisingAvailability.NO_PREVIOUS_RANKING, List.of()));
		// 現在の期間が0件でも、直前がなければ NO_PREVIOUS_RANKING（9.3）
		assertThat(RisingCalculator.calculate(Optional.of(top(CURRENT)), Optional.empty()).availability())
			.isEqualTo(RisingAvailability.NO_PREVIOUS_RANKING);
	}

	@Test
	void emptyCurrentRankingIsAvailableWithNoRows() {
		RisingResult result = RisingCalculator.calculate(Optional.of(top(CURRENT)), Optional.of(top(PREVIOUS, "A")));

		assertThat(result).isEqualTo(new RisingResult(RisingAvailability.AVAILABLE, List.of()));
	}

	@Test
	void previousRecordWithZeroRowsMakesEveryRowNew() {
		// 直前の記録はあるが行が0件（9.3 の注記）: 直前の上位 10 位が空なので、すべて NEW
		RisingResult result = RisingCalculator.calculate(Optional.of(top(CURRENT, "A", "B", "C")),
				Optional.of(top(PREVIOUS)));

		assertThat(result.availability()).isEqualTo(RisingAvailability.AVAILABLE);
		assertThat(result.rows()).extracting(r -> r.entry().row().performanceId(), r -> r.entry().rank(),
				RisingRow::movement, RisingRow::rise)
			.containsExactly(tuple("A", 1, RisingMovement.NEW, null), tuple("B", 2, RisingMovement.NEW, null),
					tuple("C", 3, RisingMovement.NEW, null));
	}

	@Test
	void adr0008Example() {
		// ADR 0008 4. の例（X は非表示で除かれ、振り直した後）
		// 現在: A=1, B=2, C=3, D〜I=4〜9, K=10 / 直前: B=1, A=2, L〜R=3〜9, C=10
		VisibleTop current = top(CURRENT, "A", "B", "C", "D", "E", "F", "G", "H", "I", "K");
		VisibleTop previous = top(PREVIOUS, "B", "A", "L", "M", "N", "O", "P", "Q", "R", "C");

		RisingResult result = RisingCalculator.calculate(Optional.of(current), Optional.of(previous));

		assertThat(result.availability()).isEqualTo(RisingAvailability.AVAILABLE);
		// NEW を先に現在の順位の順、その後 UP を上昇幅の大きい順（F-33 ⑨）。B は下がったので出ない
		assertThat(result.rows()).extracting(r -> r.entry().row().performanceId(), r -> r.entry().rank(),
				RisingRow::movement, RisingRow::rise)
			.containsExactly(tuple("D", 4, RisingMovement.NEW, null), tuple("E", 5, RisingMovement.NEW, null),
					tuple("F", 6, RisingMovement.NEW, null), tuple("G", 7, RisingMovement.NEW, null),
					tuple("H", 8, RisingMovement.NEW, null), tuple("I", 9, RisingMovement.NEW, null),
					tuple("K", 10, RisingMovement.NEW, null), tuple("C", 3, RisingMovement.UP, 7),
					tuple("A", 1, RisingMovement.UP, 1));
	}

	@Test
	void sameRiseIsOrderedByCurrentRank() {
		// 現在: P=1, Q=2, S=3, T=4 / 直前: S=1, P=2, Q=3, U=4, V=5, T=6
		VisibleTop current = top(CURRENT, "P", "Q", "S", "T");
		VisibleTop previous = top(PREVIOUS, "S", "P", "Q", "U", "V", "T");

		RisingResult result = RisingCalculator.calculate(Optional.of(current), Optional.of(previous));

		// P: 2→1 ▲1、Q: 3→2 ▲1、S: 1→3 下がった、T: 6→4 ▲2
		assertThat(result.availability()).isEqualTo(RisingAvailability.AVAILABLE);
		assertThat(result.rows()).extracting(r -> r.entry().row().performanceId(), RisingRow::movement,
				RisingRow::rise)
			.containsExactly(tuple("T", RisingMovement.UP, 2), tuple("P", RisingMovement.UP, 1),
					tuple("Q", RisingMovement.UP, 1));
	}

	@Test
	void sameOrLowerRanksOnlyIsNoRiseWithAllCurrentRowsAsNone() {
		// 上位がまったく変わらない（D は直前だけにある）: 上がった公演も NEW もない。
		// 振り直した順位どうしでは、NO_RISE は現在の上位が直前の上位の先頭と同じときだけ起きる
		RisingResult unchanged = RisingCalculator.calculate(Optional.of(top(CURRENT, "A", "B", "C")),
				Optional.of(top(PREVIOUS, "A", "B", "C", "D")));

		assertThat(unchanged.availability()).isEqualTo(RisingAvailability.NO_RISE);
		assertThat(unchanged.rows()).extracting(r -> r.entry().row().performanceId(), r -> r.entry().rank(),
				RisingRow::movement, RisingRow::rise)
			.containsExactly(tuple("A", 1, RisingMovement.NONE, null), tuple("B", 2, RisingMovement.NONE, null),
					tuple("C", 3, RisingMovement.NONE, null));

		// A は同じ、B は 4→2 で上がった、C・D は下がった。1件でも上がれば AVAILABLE で、NONE の行は混ざらない（9.3）
		VisibleTop current = top(CURRENT, "A", "B", "C", "D");
		VisibleTop previous = top(PREVIOUS, "A", "C", "D", "B");
		RisingResult mixed = RisingCalculator.calculate(Optional.of(current), Optional.of(previous));
		assertThat(mixed.availability()).isEqualTo(RisingAvailability.AVAILABLE);
		assertThat(mixed.rows()).extracting(r -> r.entry().row().performanceId(), RisingRow::movement,
				RisingRow::rise)
			.containsExactly(tuple("B", RisingMovement.UP, 2));
		assertThat(mixed.rows()).noneMatch(r -> r.movement() == RisingMovement.NONE);
	}

	/** 並んだ順に 1 から振った上位（振り直しの後） */
	private static VisibleTop top(Period period, String... performanceIds) {
		List<VisibleTop.Ranked> entries = new ArrayList<>();
		for (int i = 0; i < performanceIds.length; i++) {
			entries.add(new VisibleTop.Ranked(i + 1, entry(i + 1, performanceIds[i])));
		}
		return new VisibleTop(period, List.copyOf(entries));
	}

	private static RankingEntryRow entry(int providerRank, String performanceId) {
		return new RankingEntryRow(providerRank, providerRank, performanceId, "공연 " + performanceId,
				LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 31), "GGGA", "FC1", "극장", null, false);
	}

}
