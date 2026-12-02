package com.catticket.ranking;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Objects;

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
	 * S2 が照会する 6 つの期間（06 の 4.9）。今日から見た現在の期間（直近の終わった期間）と直前の期間を、
	 * 日次（前日・前々日）→ 週次（先週・その前の週）→ 月次（先月・先々月）の順で返す。
	 */
	public static List<RankingTarget> collectTargets(LocalDate today) {
		LocalDate yesterday = today.minusDays(1);
		LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		LocalDate lastWeek = thisMonday.minusWeeks(1);
		LocalDate thisMonth = today.withDayOfMonth(1);
		LocalDate lastMonth = thisMonth.minusMonths(1);
		return List.of(new RankingTarget(PeriodType.DAILY, day(yesterday)),
				new RankingTarget(PeriodType.DAILY, day(yesterday.minusDays(1))),
				new RankingTarget(PeriodType.WEEKLY, week(lastWeek)),
				new RankingTarget(PeriodType.WEEKLY, week(lastWeek.minusWeeks(1))),
				new RankingTarget(PeriodType.MONTHLY, month(lastMonth)),
				new RankingTarget(PeriodType.MONTHLY, month(lastMonth.minusMonths(1))));
	}

	/**
	 * 暦の上で1つ前の期間（03 の 4.9・API-21、06 の 4.4）。日次は前日、週次は7日前の月曜〜前の日曜、月次は前の月。
	 *
	 * @param currentStart 現在の期間の初日。週次は月曜日、月次は 1 日であること
	 * @throws IllegalArgumentException 週次で月曜日でない・月次で 1 日でないとき（保存した期間では DB の CHECK で起きない）
	 */
	public static Period previous(PeriodType type, LocalDate currentStart) {
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(currentStart, "currentStart");
		return switch (type) {
			case DAILY -> day(currentStart.minusDays(1));
			case WEEKLY -> {
				if (currentStart.getDayOfWeek() != DayOfWeek.MONDAY) {
					throw new IllegalArgumentException(type + " の初日が月曜日ではない: " + currentStart);
				}
				yield week(currentStart.minusWeeks(1));
			}
			case MONTHLY -> {
				if (currentStart.getDayOfMonth() != 1) {
					throw new IllegalArgumentException(type + " の初日が 1 日ではない: " + currentStart);
				}
				yield month(currentStart.minusMonths(1));
			}
		};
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
