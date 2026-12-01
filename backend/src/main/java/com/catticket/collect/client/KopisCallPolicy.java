package com.catticket.collect.client;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.catticket.common.batch.Retry;
import com.catticket.common.batch.Sleeper;
import com.catticket.common.config.CatticketProperties;
import com.catticket.common.config.CatticketProperties.Kopis.CallLimit;

/**
 * KOPIS の呼び出しの方針（05 の 3.5、06 の 4.9）。KopisClient のすべての呼び出しがここを通る。
 * 送信ごとの間隔（無作為）、再試行、遮断の印・続けての失敗で実行の全体を止めること、1回の実行の上限を持つ。
 * <p>
 * 状態は実行（ジョブ）ごと。KOPIS を呼ぶのは B-01 だけで、JobLock で同時に1つしか動かず、ステップは順に動くので singleton に持つ。
 * 止めた印・続けての失敗の数は {@link #startJob(int)} だけで戻す（ステップをまたいで数える）。
 * メソッドはすべて synchronized なので、乱数はスレッドセーフでない実装でもよい。
 */
@Component
public class KopisCallPolicy {

	private static final Logger log = LoggerFactory.getLogger(KopisCallPolicy.class);

	/** 再試行の前の待ちの基本（最大 2 回）。実際の待ちは間隔の最大より短くしない（コンストラクタで決める） */
	static final List<Duration> BASE_RETRY_WAITS = List.of(Duration.ofSeconds(30), Duration.ofSeconds(60));

	/** S2 の再試行1回分（1回の呼び出しの再試行は最大 2 回の送信。05 の 3.5） */
	static final int S2_RETRY_MARGIN = 2;

	/** 失敗した呼び出しが実行の中でこの回数続いたら、その実行の呼び出しをすべて止める */
	static final int MAX_CONSECUTIVE_FAILURES = 5;

	/** KOPIS のステップの順（割り当ては後ろのステップの上限を先に取り置く） */
	static final List<String> STEPS = List.of("S1", "S2", "S3", "S4", "S6");

	private final Retry retry;

	private final Sleeper sleeper;

	private final RandomGenerator random;

	private final Duration intervalMin;

	private final Duration intervalMax;

	private final List<Duration> retryWaits;

	private final int perRun;

	private final CallLimit limit;

	// この実行の S2 の上限（startJob でその日の計画から決める）
	private int s2Cap;

	// アプリの中で前の送信があったか（起動して最初の送信は待たない）
	private boolean sentBefore;

	private KopisStopReason stopReason;

	private String stopMessage;

	private int runCalls;

	private int consecutiveFailures;

	private String step;

	private int stepCalls;

	private int stepAllowance;

	public KopisCallPolicy(Retry retry, Sleeper sleeper, CatticketProperties props, RandomGenerator random) {
		this.retry = retry;
		this.sleeper = sleeper;
		this.random = Objects.requireNonNull(random, "random");
		CatticketProperties.Kopis kopis = props.kopis();
		this.intervalMin = kopis.intervalMin();
		this.intervalMax = kopis.intervalMax();
		this.limit = kopis.callLimit();
		// 設定の誤りのまま大きく・速く呼ばないよう、起動を失敗させる
		if (intervalMin == null || intervalMin.isNegative()) {
			throw new IllegalStateException(
					"catticket.kopis.interval-min must be set and not negative: " + intervalMin);
		}
		if (intervalMax == null || intervalMax.isNegative()) {
			throw new IllegalStateException(
					"catticket.kopis.interval-max must be set and not negative: " + intervalMax);
		}
		if (intervalMax.compareTo(intervalMin) < 0) {
			throw new IllegalStateException("catticket.kopis.interval-max (" + intervalMax
					+ ") must not be shorter than catticket.kopis.interval-min (" + intervalMin + ")");
		}
		if (limit == null) {
			throw new IllegalStateException("catticket.kopis.call-limit is not set");
		}
		if (limit.perRun() <= 0) {
			throw new IllegalStateException("catticket.kopis.call-limit.per-run must be positive: " + limit.perRun());
		}
		if (limit.s2() < 0 || limit.s3() < 0 || limit.s4() < 0 || limit.s6() < 0) {
			throw new IllegalStateException("catticket.kopis.call-limit must not be negative: " + limit);
		}
		this.perRun = limit.perRun();
		// 間隔の最大を後で長くしても、再試行の送信が間隔の範囲より早くならないようにする
		this.retryWaits = BASE_RETRY_WAITS.stream().map(w -> w.compareTo(intervalMax) < 0 ? intervalMax : w).toList();
		long reserved = (long) limit.s2() + limit.s3() + limit.s4() + limit.s6();
		if (reserved >= perRun) {
			log.warn("KOPIS call limits of S2-S6 ({}) leave nothing for S1 (per-run {})", reserved, perRun);
		}
		// 起動のオプションで上限の段を変えたときに、使った値をこのログで確かめる（05 の 3.5）
		log.info("KOPIS calls: interval={}-{} (random), retry waits={}, per-run={}, S2 up to {} (planned + {}), "
				+ "S3={}, S4={}, S6={}", intervalMin, intervalMax, retryWaits, perRun, limit.s2(), S2_RETRY_MARGIN,
				limit.s3(), limit.s4(), limit.s6());
	}

	/**
	 * 実行の初めに1回（DailyCollectJob）。止めた印・送信の数・続けての失敗の数・今のステップを戻し、
	 * この実行の S2 の上限をその日の計画から決める（05 の 3.5）。
	 *
	 * @param s2PlannedCalls S2 の計画の回数（収集が終わっていない組の数。RankingPlan.plannedCalls()）
	 */
	public synchronized void startJob(int s2PlannedCalls) {
		if (s2PlannedCalls < 0) {
			throw new IllegalArgumentException("S2 planned calls must not be negative: " + s2PlannedCalls);
		}
		// 計画がない日は S2 に回数を取り置かず、S1 に回す
		s2Cap = s2PlannedCalls == 0 ? 0 : Math.min(s2PlannedCalls + S2_RETRY_MARGIN, limit.s2());
		long s1UpTo = Math.max(0, (long) perRun - s2Cap - limit.s3() - limit.s4() - limit.s6());
		log.info("KOPIS run: S2 planned={}, S2 cap={}, S1 up to {}", s2PlannedCalls, s2Cap, s1UpTo);
		stopReason = null;
		stopMessage = null;
		runCalls = 0;
		consecutiveFailures = 0;
		step = null;
		stepCalls = 0;
		stepAllowance = 0;
	}

	/**
	 * KOPIS のステップの初めに（DailyCollectJob が呼ぶ）。ステップの送信の数を 0 にし、割り当てを決める。
	 * 止めた印・続けての失敗の数は戻さない。
	 */
	public synchronized void startStep(String stepName) {
		int index = STEPS.indexOf(stepName);
		if (index < 0) {
			throw new IllegalArgumentException("not a KOPIS step: " + stepName);
		}
		long laterCaps = 0;
		for (String later : STEPS.subList(index + 1, STEPS.size())) {
			laterCaps += cap(later);
		}
		// 使い残しは後ろへ回さない（1日の回数を小さく保つ）
		long allowance = Math.min(cap(stepName), (long) perRun - runCalls - laterCaps);
		step = stepName;
		stepCalls = 0;
		stepAllowance = (int) Math.max(0, allowance);
	}

	/** この実行の S2 の上限（テスト・ログ用） */
	public synchronized int s2Cap() {
		return s2Cap;
	}

	public synchronized boolean stopped() {
		return stopReason != null;
	}

	/** 止めた理由（{@code {止めたステップ}: {メッセージ}}）。止めていなければ null */
	public synchronized String stopMessage() {
		return stopMessage;
	}

	/** 今のステップの残りの回数 */
	public synchronized int allowance() {
		return Math.max(0, stepAllowance - stepCalls);
	}

	public synchronized int stepCalls() {
		return stepCalls;
	}

	public synchronized int runCalls() {
		return runCalls;
	}

	public synchronized int perRun() {
		return perRun;
	}

	/**
	 * 1回の呼び出し。前の送信との間を interval-min〜interval-max の無作為な時間あけ、
	 * {@link KopisRetryableException} は 30・60 秒（間隔の最大より短くしない）あけて最大 2 回やり直す。
	 *
	 * @throws KopisStoppedException   遮断の印を受けた・続けて 5 回失敗した（止めた後は送らずに投げる）
	 * @throws KopisCallLimitException ステップの割り当てを使い切った（送らずに投げる）
	 */
	public synchronized <T> T call(Supplier<T> attempt) {
		if (stopReason != null) {
			throw new KopisStoppedException(stopReason, "KOPIS calls stopped in this run: " + stopMessage, null);
		}
		// 上限に当たる呼び出しで間隔を待たないよう、待つ前にも確かめる
		checkLimit();
		if (sentBefore) {
			sleeper.sleep(nextInterval());
		}
		Supplier<T> sending = () -> {
			// 再試行の送信も1回と数えるので、送るたびに確かめる
			checkLimit();
			stepCalls++;
			runCalls++;
			sentBefore = true;
			return attempt.get();
		};
		try {
			T result = retry.call(sending, retryWaits, e -> e instanceof KopisRetryableException);
			consecutiveFailures = 0;
			return result;
		}
		catch (KopisBlockedException e) {
			// 遮断の後に呼び続けると長くなるおそれがあるので、再試行せず実行の全体を止める
			String message = "KOPIS blocked: " + e.getMessage();
			stop(KopisStopReason.BLOCKED, message);
			log.error("KOPIS blocked in {}; stopping all KOPIS calls in this run: {}", step, e.getMessage());
			throw new KopisStoppedException(KopisStopReason.BLOCKED, message, e);
		}
		catch (KopisRetryableException | KopisFatalException e) {
			consecutiveFailures++;
			if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
				String message = "KOPIS calls stopped after " + consecutiveFailures + " consecutive failures; last: "
						+ e.getMessage();
				stop(KopisStopReason.CONSECUTIVE_FAILURES, message);
				log.error("KOPIS: {} consecutive failed calls in {}; stopping all KOPIS calls in this run",
						consecutiveFailures, step);
				throw new KopisStoppedException(KopisStopReason.CONSECUTIVE_FAILURES, message, e);
			}
			throw e;
		}
	}

	// 決まった間隔はボットの呼び出しに見えうるので、送信ごとに選び直す（両端を含むミリ秒の一様な値。05 の 3.5）
	private Duration nextInterval() {
		long ms = random.nextLong(intervalMin.toMillis(), intervalMax.toMillis() + 1);
		log.debug("KOPIS wait {} ms before {} call", ms, step);
		return Duration.ofMillis(ms);
	}

	private void checkLimit() {
		if (stepCalls >= stepAllowance) {
			// 送っていないので続けての失敗には数えない
			throw new KopisCallLimitException("KOPIS call limit reached in " + step + ": " + stepCalls + "/"
					+ stepAllowance + " (run " + runCalls + "/" + perRun + ")");
		}
	}

	private void stop(KopisStopReason reason, String message) {
		stopReason = reason;
		stopMessage = step + ": " + message;
	}

	// S1 は上限を持たず、1回の上限まで（残りは割り当ての式で決まる）
	private long cap(String stepName) {
		return switch (stepName) {
			case "S1" -> perRun;
			case "S2" -> s2Cap;
			case "S3" -> limit.s3();
			case "S4" -> limit.s4();
			case "S6" -> limit.s6();
			default -> throw new IllegalArgumentException("not a KOPIS step: " + stepName);
		};
	}

}
