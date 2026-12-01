package com.catticket.ranking;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import com.catticket.common.code.PeriodType;
import com.catticket.common.display.Period;

/**
 * 人気順位の期間の暦の計算（03 の 4.9、ADR 0008 3.）。Spring に依存しない。
 * 日次は暦の日、週次は月〜日、月次は暦の月（Asia/Seoul の日付で渡す）。
 */
public final class RankingPeriods {

	private RankingPeriods() {
	}

	/**
	 * S2 が照会する 6 つの期間（05 の 3.4、06 の 4.9）。今日から見た現在の期間（直近の終わった期間）を先に
	 * （前日 → 先週 → 先月）、直前の期間を後に（前々日 → その前の週 → 先々月）返す。
	 * 上限で途中で止まったとき、人気順位（F-29）に出る現在の期間を先にそろえるため。
	 */
	public static List<RankingTarget> collectTargets(LocalDate today) {
		LocalDate yesterday = today.minusDays(1);
		LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		LocalDate lastWeek = thisMonday.minusWeeks(1);
		LocalDate thisMonth = today.withDayOfMonth(1);
		LocalDate lastMonth = thisMonth.minusMonths(1);
		return List.of(new RankingTarget(PeriodType.DAILY, day(yesterday)),
				new RankingTarget(PeriodType.WEEKLY, week(lastWeek)),
				new RankingTarget(PeriodType.MONTHLY, month(lastMonth)),
				new RankingTarget(PeriodType.DAILY, day(yesterday.minusDays(1))),
				new RankingTarget(PeriodType.WEEKLY, week(lastWeek.minusWeeks(1))),
				new RankingTarget(PeriodType.MONTHLY, month(lastMonth.minusMonths(1))));
	}

	private static Period day(LocalDate date) {
		return new Period(date, date);
	}

	private static Period week(LocalDate monday) {
		return new Period(monday, monday.plusDays(6));
	}

	private static Period month(LocalDate first) {
		return new Period(first, first.with(TemporalAdjusters.lastDayOfMonth()));
	}

}
