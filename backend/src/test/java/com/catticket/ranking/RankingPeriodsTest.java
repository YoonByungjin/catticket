package com.catticket.ranking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.catticket.common.code.PeriodType;
import com.catticket.common.display.Period;

/**
 * RankingPeriods.collectTargets（06 の 4.9 の「RankingCollectStep の期間」）と previous（06 の 4.4）。
 * 月・年の変わり目と月曜日を確かめる。
 */
class RankingPeriodsTest {

	private static Period p(String start, String end) {
		return new Period(LocalDate.parse(start), LocalDate.parse(end));
	}

	@Test
	void sixTargetsInOrder() {
		// 2026-11-24 は火曜日
		List<RankingTarget> targets = RankingPeriods.collectTargets(LocalDate.of(2026, 11, 24));

		assertThat(targets).containsExactly(
				new RankingTarget(PeriodType.DAILY, p("2026-11-23", "2026-11-23")),
				new RankingTarget(PeriodType.DAILY, p("2026-11-22", "2026-11-22")),
				new RankingTarget(PeriodType.WEEKLY, p("2026-11-16", "2026-11-22")),
				new RankingTarget(PeriodType.WEEKLY, p("2026-11-09", "2026-11-15")),
				new RankingTarget(PeriodType.MONTHLY, p("2026-10-01", "2026-10-31")),
				new RankingTarget(PeriodType.MONTHLY, p("2026-09-01", "2026-09-30")));
	}

	@Test
	void onMondayLastWeekEndsYesterday() {
		// 2026-11-23 は月曜日。今週はまだ終わっていないので、先週は 11-16〜11-22
		List<RankingTarget> targets = RankingPeriods.collectTargets(LocalDate.of(2026, 11, 23));

		assertThat(targets.get(2).period()).isEqualTo(p("2026-11-16", "2026-11-22"));
		assertThat(targets.get(3).period()).isEqualTo(p("2026-11-09", "2026-11-15"));
	}

	@Test
	void onSundayLastWeekIsTheWeekBefore() {
		// 2026-11-22 は日曜日。今週（11-16〜）は今日まで続くので、先週は 11-09〜11-15
		List<RankingTarget> targets = RankingPeriods.collectTargets(LocalDate.of(2026, 11, 22));

		assertThat(targets.get(2).period()).isEqualTo(p("2026-11-09", "2026-11-15"));
	}

	@Test
	void firstDayOfMonth() {
		// 2026-03-01: 前日は 2 月の末日（平年）、先月は 2 月、先々月は 1 月
		List<RankingTarget> targets = RankingPeriods.collectTargets(LocalDate.of(2026, 3, 1));

		assertThat(targets.get(0).period()).isEqualTo(p("2026-02-28", "2026-02-28"));
		assertThat(targets.get(1).period()).isEqualTo(p("2026-02-27", "2026-02-27"));
		assertThat(targets.get(4).period()).isEqualTo(p("2026-02-01", "2026-02-28"));
		assertThat(targets.get(5).period()).isEqualTo(p("2026-01-01", "2026-01-31"));
	}

	@Test
	void yearBoundary() {
		// 2027-01-01 は金曜日。週は年をまたぐ
		List<RankingTarget> targets = RankingPeriods.collectTargets(LocalDate.of(2027, 1, 1));

		assertThat(targets.get(0).period()).isEqualTo(p("2026-12-31", "2026-12-31"));
		assertThat(targets.get(2).period()).isEqualTo(p("2026-12-21", "2026-12-27"));
		assertThat(targets.get(3).period()).isEqualTo(p("2026-12-14", "2026-12-20"));
		assertThat(targets.get(4).period()).isEqualTo(p("2026-12-01", "2026-12-31"));
		assertThat(targets.get(5).period()).isEqualTo(p("2026-11-01", "2026-11-30"));
	}

	@Test
	void leapYearFebruary() {
		assertThat(RankingPeriods.collectTargets(LocalDate.of(2028, 3, 15)).get(4).period())
			.isEqualTo(p("2028-02-01", "2028-02-29"));
	}

	@Test
	void previousDaily() {
		assertThat(previous(PeriodType.DAILY, "2026-11-05")).isEqualTo(p("2026-11-04", "2026-11-04"));
		assertThat(previous(PeriodType.DAILY, "2026-03-01")).isEqualTo(p("2026-02-28", "2026-02-28"));
		assertThat(previous(PeriodType.DAILY, "2028-03-01")).isEqualTo(p("2028-02-29", "2028-02-29"));
		assertThat(previous(PeriodType.DAILY, "2027-01-01")).isEqualTo(p("2026-12-31", "2026-12-31"));
	}

	@Test
	void previousWeekly() {
		// ADR 0008 3. の例
		assertThat(previous(PeriodType.WEEKLY, "2026-10-26")).isEqualTo(p("2026-10-19", "2026-10-25"));
		assertThat(previous(PeriodType.WEEKLY, "2026-03-02")).isEqualTo(p("2026-02-23", "2026-03-01"));
		assertThat(previous(PeriodType.WEEKLY, "2026-01-05")).isEqualTo(p("2025-12-29", "2026-01-04"));
	}

	@Test
	void previousMonthly() {
		assertThat(previous(PeriodType.MONTHLY, "2026-10-01")).isEqualTo(p("2026-09-01", "2026-09-30"));
		assertThat(previous(PeriodType.MONTHLY, "2026-03-01")).isEqualTo(p("2026-02-01", "2026-02-28"));
		assertThat(previous(PeriodType.MONTHLY, "2028-03-01")).isEqualTo(p("2028-02-01", "2028-02-29"));
		assertThat(previous(PeriodType.MONTHLY, "2027-01-01")).isEqualTo(p("2026-12-01", "2026-12-31"));
		// 31 日の月の前が 30 日の月
		assertThat(previous(PeriodType.MONTHLY, "2026-05-01")).isEqualTo(p("2026-04-01", "2026-04-30"));
	}

	@Test
	void previousRejectsStartNotMatchingPeriodShape() {
		// 2026-10-27 は火曜日
		assertThatThrownBy(() -> previous(PeriodType.WEEKLY, "2026-10-27"))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("WEEKLY")
			.hasMessageContaining("2026-10-27");
		assertThatThrownBy(() -> previous(PeriodType.MONTHLY, "2026-10-15"))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("MONTHLY")
			.hasMessageContaining("2026-10-15");
		assertThatThrownBy(() -> RankingPeriods.previous(null, LocalDate.of(2026, 10, 1)))
			.isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> RankingPeriods.previous(PeriodType.DAILY, null))
			.isInstanceOf(NullPointerException.class);
	}

	@Test
	void previousMatchesCollectTargetsEveryDay() {
		// S2 が集める直前の期間と、API-21 が比べる直前の期間が同じになること（06 の 4.4）
		for (LocalDate today = LocalDate.of(2025, 12, 1); !today.isAfter(LocalDate.of(2028, 3, 31)); today = today
			.plusDays(1)) {
			List<RankingTarget> targets = RankingPeriods.collectTargets(today);
			for (int i = 0; i < targets.size(); i += 2) {
				RankingTarget current = targets.get(i);
				RankingTarget before = targets.get(i + 1);
				assertThat(before.type()).isEqualTo(current.type());
				assertThat(RankingPeriods.previous(current.type(), current.period().start()))
					.as("%s %s", today, current.type())
					.isEqualTo(before.period());
			}
		}
	}

	private static Period previous(PeriodType type, String currentStart) {
		return RankingPeriods.previous(type, LocalDate.parse(currentStart));
	}

}
