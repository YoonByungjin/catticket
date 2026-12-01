package com.catticket.collect.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import com.catticket.common.batch.Retry;
import com.catticket.common.config.CatticketProperties;
import com.catticket.common.config.CatticketProperties.Kopis.CallLimit;

/**
 * KopisCallPolicy（05 の 3.5、06 の 4.9 の「呼び出しの方針のテスト」）。Retry は本物、Sleeper は待たずに記録だけする。
 * 乱数はモック（ふだんは 20 秒を返す）か、種を決めた SplittableRandom。
 */
class KopisCallPolicyTest {

	private static final Duration MIN = Duration.ofSeconds(15);

	private static final Duration MAX = Duration.ofSeconds(30);

	/** モックの乱数がふだん返す間隔 */
	private static final Duration INTERVAL = Duration.ofSeconds(20);

	private static final Duration WAIT_30 = Duration.ofSeconds(30);

	private static final Duration WAIT_60 = Duration.ofSeconds(60);

	/** 本番の値（05 の 3.5。2026-11-30） */
	static final CallLimit PROD = new CallLimit(60, 22, 4, 4, 3);

	/** 開発の値（05 の 3.5） */
	static final CallLimit DEV = new CallLimit(20, 4, 2, 2, 1);

	private final List<Duration> slept = new ArrayList<>();

	private final RandomGenerator random = mock(RandomGenerator.class);

	private KopisCallPolicy policy;

	static KopisCallPolicy newPolicy(List<Duration> slept, Duration min, Duration max, CallLimit limit,
			RandomGenerator random) {
		CatticketProperties props = new CatticketProperties(null, null,
				new CatticketProperties.Kopis("http://kopis.test", "k", min, max, limit), null, null, null, null,
				null, null);
		return new KopisCallPolicy(new Retry(slept::add), slept::add, props, random);
	}

	private KopisCallPolicy newPolicy(CallLimit limit) {
		return newPolicy(slept, MIN, MAX, limit, random);
	}

	@BeforeEach
	void setUp() {
		when(random.nextLong(anyLong(), anyLong())).thenReturn(INTERVAL.toMillis());
		policy = newPolicy(PROD);
		policy.startJob(10);
		policy.startStep("S1");
	}

	private static Supplier<String> failing(AtomicInteger attempts, RuntimeException e) {
		return () -> {
			attempts.incrementAndGet();
			throw e;
		};
	}

	private void failOnce(AtomicInteger attempts) {
		assertThatThrownBy(() -> policy.call(failing(attempts, new KopisFatalException("returncode=01"))))
			.isInstanceOf(KopisFatalException.class);
	}

	private static void use(KopisCallPolicy p, int n) {
		for (int i = 0; i < n; i++) {
			p.call(() -> "x");
		}
	}

	@Nested
	class Interval {

		@Test
		void firstSendDoesNotWaitAndLaterSendsWaitARandomTimeBothEndsIncluded() {
			when(random.nextLong(15_000L, 30_001L)).thenReturn(15_000L, 30_000L);

			assertThat(policy.call(() -> "a")).isEqualTo("a");
			// 起動して最初の送信は待たない
			assertThat(slept).isEmpty();

			policy.call(() -> "b");
			policy.call(() -> "c");

			assertThat(slept).containsExactly(Duration.ofSeconds(15), Duration.ofSeconds(30));
			// 両端を含む（上限 + 1 ミリ秒を渡す）
			verify(random, times(2)).nextLong(15_000L, 30_001L);
		}

		@Test
		void seededRandomStaysWithin15To30Seconds() {
			KopisCallPolicy seeded = newPolicy(slept, MIN, MAX, new CallLimit(2000, 0, 0, 0, 0),
					new SplittableRandom(1L));
			seeded.startJob(0);
			seeded.startStep("S1");

			use(seeded, 1000);

			assertThat(slept).hasSize(999).allSatisfy(d -> assertThat(d).isBetween(MIN, MAX));
			// 偏りの検定まではしない。範囲の両側（15 秒台・29 秒台）が出ること
			assertThat(slept).anySatisfy(d -> assertThat(d).isLessThan(Duration.ofSeconds(16)));
			assertThat(slept).anySatisfy(d -> assertThat(d).isGreaterThanOrEqualTo(Duration.ofSeconds(29)));
		}

		@Test
		void sameMinAndMaxIsAlwaysThatValue() {
			KopisCallPolicy fixed = newPolicy(slept, MIN, MIN, DEV, new SplittableRandom(1L));
			fixed.startJob(0);
			fixed.startStep("S1");

			use(fixed, 5);

			assertThat(slept).containsExactly(MIN, MIN, MIN, MIN);
		}

		@Test
		void intervalIsKeptAcrossJobs() {
			policy.call(() -> "a");
			policy.startJob(10);
			policy.startStep("S1");

			policy.call(() -> "b");

			// 間隔はアプリの中の前の送信からなので、実行が変わっても待つ
			assertThat(slept).containsExactly(INTERVAL);
		}

	}

	@Nested
	class Retries {

		@Test
		void retryableIsSentAtMostThreeTimesWaiting30And60Seconds() {
			AtomicInteger attempts = new AtomicInteger();

			assertThatThrownBy(() -> policy.call(failing(attempts, new KopisRetryableException("HTTP 503"))))
				.isInstanceOf(KopisRetryableException.class)
				.hasMessage("HTTP 503");

			assertThat(attempts).hasValue(3);
			assertThat(policy.stepCalls()).isEqualTo(3);
			assertThat(policy.runCalls()).isEqualTo(3);
			assertThat(slept).containsExactly(WAIT_30, WAIT_60);
		}

		@Test
		void retryDoesNotAddTheIntervalBeforeRetrySends() {
			policy.call(() -> "first");
			AtomicInteger attempts = new AtomicInteger();

			String result = policy.call(() -> {
				if (attempts.incrementAndGet() == 1) {
					throw new KopisRetryableException("once");
				}
				return "ok";
			});

			assertThat(result).isEqualTo("ok");
			// 2回目の呼び出しの前の間隔 → 再試行の 30 秒（間隔は足さない）
			assertThat(slept).containsExactly(INTERVAL, WAIT_30);
			// 乱数を引くのは2回目の呼び出しの前の1回だけ
			verify(random, times(1)).nextLong(anyLong(), anyLong());
		}

		@Test
		void retryWaitsAreNotShorterThanTheIntervalMax() {
			KopisCallPolicy longer = newPolicy(slept, MIN, Duration.ofSeconds(45), DEV, random);
			longer.startJob(0);
			longer.startStep("S1");
			AtomicInteger attempts = new AtomicInteger();

			assertThatThrownBy(() -> longer.call(failing(attempts, new KopisRetryableException("HTTP 503"))))
				.isInstanceOf(KopisRetryableException.class);

			// max(30 秒, 45 秒)・max(60 秒, 45 秒)
			assertThat(slept).containsExactly(Duration.ofSeconds(45), WAIT_60);
			verify(random, never()).nextLong(anyLong(), anyLong());
		}

		@Test
		void fatalIsNotRetried() {
			AtomicInteger attempts = new AtomicInteger();

			failOnce(attempts);

			assertThat(attempts).hasValue(1);
			assertThat(slept).isEmpty();
		}

	}

	@Nested
	class Blocked {

		@Test
		void blockedIsSentOnceAndStopsTheRun() {
			AtomicInteger attempts = new AtomicInteger();
			KopisBlockedException blocked = new KopisBlockedException(
					"KOPIS pblprfr blocked: HTTP 400 (Request Blocked)");

			KopisStoppedException e = catchThrowableOfType(KopisStoppedException.class,
					() -> policy.call(failing(attempts, blocked)));

			assertThat(e.reason()).isEqualTo(KopisStopReason.BLOCKED);
			assertThat(e).hasMessage("KOPIS blocked: KOPIS pblprfr blocked: HTTP 400 (Request Blocked)");
			assertThat(e.getCause()).isSameAs(blocked);
			// 再試行しない
			assertThat(attempts).hasValue(1);
			assertThat(slept).isEmpty();
			assertThat(policy.stopped()).isTrue();
			assertThat(policy.stopMessage())
				.isEqualTo("S1: KOPIS blocked: KOPIS pblprfr blocked: HTTP 400 (Request Blocked)");
		}

		@Test
		void afterBlockedNoCallIsSentEvenInLaterStepsUntilStartJob() {
			AtomicInteger attempts = new AtomicInteger();
			assertThatThrownBy(() -> policy.call(failing(attempts, new KopisBlockedException("blocked"))))
				.isInstanceOf(KopisStoppedException.class);
			slept.clear();

			AtomicInteger later = new AtomicInteger();
			KopisStoppedException e = catchThrowableOfType(KopisStoppedException.class,
					() -> policy.call(failing(later, new IllegalStateException("must not be called"))));
			assertThat(e.reason()).isEqualTo(KopisStopReason.BLOCKED);
			assertThat(e).hasMessage("KOPIS calls stopped in this run: S1: KOPIS blocked: blocked");

			// ステップの初めには戻さない
			policy.startStep("S3");
			assertThatThrownBy(() -> policy.call(failing(later, new IllegalStateException("must not be called"))))
				.isInstanceOf(KopisStoppedException.class);
			assertThat(later).hasValue(0);
			// 送らないので待たない
			assertThat(slept).isEmpty();
			assertThat(policy.stopped()).isTrue();

			// 次の実行は通常どおり呼ぶ
			policy.startJob(10);
			policy.startStep("S1");
			assertThat(policy.stopped()).isFalse();
			assertThat(policy.stopMessage()).isNull();
			assertThat(policy.call(() -> "next run")).isEqualTo("next run");
		}

	}

	@Nested
	class ConsecutiveFailures {

		@Test
		void successAfterFourFailuresResetsTheCount() {
			AtomicInteger attempts = new AtomicInteger();
			for (int i = 0; i < 4; i++) {
				failOnce(attempts);
			}
			policy.call(() -> "ok");

			for (int i = 0; i < 4; i++) {
				failOnce(attempts);
			}
			assertThat(policy.stopped()).isFalse();
		}

		@Test
		void fifthFailureAcrossStepsStopsTheRun() {
			policy.startStep("S2");
			AtomicInteger attempts = new AtomicInteger();
			for (int i = 0; i < 4; i++) {
				// 4 回目までは元の例外がそのまま出る
				failOnce(attempts);
			}
			policy.startStep("S3");
			KopisFatalException last = new KopisFatalException("returncode=02");

			KopisStoppedException e = catchThrowableOfType(KopisStoppedException.class,
					() -> policy.call(failing(attempts, last)));

			assertThat(e.reason()).isEqualTo(KopisStopReason.CONSECUTIVE_FAILURES);
			assertThat(e).hasMessage("KOPIS calls stopped after 5 consecutive failures; last: returncode=02");
			assertThat(e.getCause()).isSameAs(last);
			assertThat(policy.stopped()).isTrue();
			assertThat(policy.stopMessage()).startsWith("S3: KOPIS calls stopped after 5 consecutive failures");
			assertThatThrownBy(() -> policy.call(() -> "x")).isInstanceOf(KopisStoppedException.class);
		}

		@Test
		void retryableFailuresCountAfterTheirRetries() {
			AtomicInteger attempts = new AtomicInteger();
			for (int i = 0; i < 4; i++) {
				assertThatThrownBy(() -> policy.call(failing(attempts, new KopisRetryableException("timeout"))))
					.isInstanceOf(KopisRetryableException.class);
			}
			assertThatThrownBy(() -> policy.call(failing(attempts, new KopisRetryableException("timeout"))))
				.isInstanceOf(KopisStoppedException.class)
				.hasCauseInstanceOf(KopisRetryableException.class);

			// 5 回 × 最大 3 回の送信
			assertThat(attempts).hasValue(15);
		}

		@Test
		void startJobResetsTheCount() {
			AtomicInteger attempts = new AtomicInteger();
			for (int i = 0; i < 4; i++) {
				failOnce(attempts);
			}
			policy.startJob(10);
			policy.startStep("S1");

			failOnce(attempts);
			assertThat(policy.stopped()).isFalse();
		}

	}

	@Nested
	class Allowance {

		@Test
		void usualDayReservesThePlanPlusTwoForS2() {
			// P = 10（ふだんの日）→ S2 は 12、S1 は 60 − (12 + 4 + 4 + 3) = 37
			assertThat(policy.s2Cap()).isEqualTo(12);
			assertThat(policy.allowance()).isEqualTo(37);
			use(policy, 37);

			policy.startStep("S2");
			assertThat(policy.allowance()).isEqualTo(12);
			use(policy, 12);
			policy.startStep("S3");
			assertThat(policy.allowance()).isEqualTo(4);
			use(policy, 4);
			policy.startStep("S4");
			assertThat(policy.allowance()).isEqualTo(4);
			use(policy, 4);
			policy.startStep("S6");
			assertThat(policy.allowance()).isEqualTo(3);
		}

		@Test
		void unusedCallsAreNotPassedOn() {
			use(policy, 20);

			policy.startStep("S2");

			// min(12, 60 − 20 − 11) = 12
			assertThat(policy.allowance()).isEqualTo(12);
		}

		@Test
		void mondayFirstDayAndTheFirstRunAreCappedAt22() {
			for (int planned : new int[] { 20, 30, 60 }) {
				policy.startJob(planned);
				policy.startStep("S1");

				assertThat(policy.s2Cap()).isEqualTo(22);
				assertThat(policy.allowance()).isEqualTo(27);
			}
		}

		@Test
		void noPlanGivesS2NothingAndS1FortyNine() {
			policy.startJob(0);
			policy.startStep("S1");

			assertThat(policy.s2Cap()).isZero();
			assertThat(policy.allowance()).isEqualTo(49);
			policy.startStep("S2");
			assertThat(policy.allowance()).isZero();
		}

		@Test
		void nextStartJobDecidesTheS2CapAgain() {
			policy.startJob(0);
			assertThat(policy.s2Cap()).isZero();

			policy.startJob(1);

			assertThat(policy.s2Cap()).isEqualTo(3);
		}

		@Test
		void negativePlanIsRejected() {
			assertThatThrownBy(() -> policy.startJob(-1)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		void developmentValues() {
			KopisCallPolicy dev = newPolicy(DEV);
			dev.startJob(10);
			dev.startStep("S1");

			assertThat(dev.s2Cap()).isEqualTo(4);
			assertThat(dev.allowance()).isEqualTo(11);
			assertThat(dev.perRun()).isEqualTo(20);

			dev.startJob(0);
			dev.startStep("S1");
			assertThat(dev.allowance()).isEqualTo(15);
		}

		@Test
		void ladderStepsOnlyChangeS1() {
			// 上限を変える段階（05 の 3.5 の表）。式・コードは変えず、設定の値だけが変わる
			record Rung(CallLimit limit, int usual, int monday, int none) {
			}
			List<Rung> rungs = List.of(new Rung(new CallLimit(150, 22, 4, 4, 3), 127, 117, 139),
					new Rung(new CallLimit(100, 22, 4, 4, 3), 77, 67, 89), new Rung(PROD, 37, 27, 49),
					new Rung(new CallLimit(40, 22, 4, 4, 3), 17, 7, 29), new Rung(DEV, 11, 11, 15));
			for (Rung rung : rungs) {
				KopisCallPolicy p = newPolicy(rung.limit());
				int[] planned = { 10, 20, 0 };
				int[] expected = { rung.usual(), rung.monday(), rung.none() };
				for (int i = 0; i < planned.length; i++) {
					p.startJob(planned[i]);
					p.startStep("S1");
					assertThat(p.allowance()).as("%s P=%d", rung.limit(), planned[i]).isEqualTo(expected[i]);
				}
			}
		}

	}

	@Nested
	class Limit {

		private KopisCallPolicy dev;

		@BeforeEach
		void setUp() {
			dev = newPolicy(DEV);
			// P = 10 → S2 は min(12, 4) = 4
			dev.startJob(10);
			dev.startStep("S2");
		}

		@Test
		void callAfterTheAllowanceIsNotSent() {
			AtomicInteger attempts = new AtomicInteger();
			for (int i = 0; i < 3; i++) {
				assertThatThrownBy(() -> dev.call(failing(attempts, new KopisFatalException("x"))))
					.isInstanceOf(KopisFatalException.class);
			}
			dev.call(() -> "4th");
			slept.clear();

			assertThatThrownBy(() -> dev.call(failing(attempts, new IllegalStateException("must not be sent"))))
				.isInstanceOf(KopisCallLimitException.class)
				.hasMessage("KOPIS call limit reached in S2: 4/4 (run 4/20)");
			assertThat(attempts).hasValue(3);
			// 送らないので間隔も待たない
			assertThat(slept).isEmpty();
			assertThat(dev.allowance()).isZero();
			assertThat(dev.stopped()).isFalse();
		}

		@Test
		void limitDoesNotCountAsFailure() {
			AtomicInteger attempts = new AtomicInteger();
			dev.call(() -> "1");
			for (int i = 0; i < 3; i++) {
				assertThatThrownBy(() -> dev.call(failing(attempts, new KopisFatalException("x"))))
					.isInstanceOf(KopisFatalException.class);
			}
			for (int i = 0; i < 3; i++) {
				assertThatThrownBy(() -> dev.call(() -> "x")).isInstanceOf(KopisCallLimitException.class);
			}

			dev.startStep("S3");
			// 続けての失敗は 3 のまま。4 回目は元の例外、5 回目で止まる
			assertThatThrownBy(() -> dev.call(failing(attempts, new KopisFatalException("x"))))
				.isInstanceOf(KopisFatalException.class);
			assertThatThrownBy(() -> dev.call(failing(attempts, new KopisFatalException("x"))))
				.isInstanceOf(KopisStoppedException.class);
		}

		@Test
		void retryHittingTheAllowanceIsNotSent() {
			dev.call(() -> "1");
			dev.call(() -> "2");
			AtomicInteger attempts = new AtomicInteger();

			// 3 回目の送信は割り当ての 3 回目、再試行の 1 回目が 4 回目（最後）、2 回目は送らない
			assertThatThrownBy(() -> dev.call(failing(attempts, new KopisRetryableException("timeout"))))
				.isInstanceOf(KopisCallLimitException.class)
				.hasMessage("KOPIS call limit reached in S2: 4/4 (run 4/20)");
			assertThat(attempts).hasValue(2);
			assertThat(dev.stepCalls()).isEqualTo(4);
		}

		@Test
		void nextStepCallsWithItsOwnAllowance() {
			use(dev, 4);
			assertThatThrownBy(() -> dev.call(() -> "x")).isInstanceOf(KopisCallLimitException.class);

			dev.startStep("S3");

			assertThat(dev.allowance()).isEqualTo(2);
			assertThat(dev.call(() -> "S3")).isEqualTo("S3");
			assertThat(dev.stepCalls()).isEqualTo(1);
			assertThat(dev.runCalls()).isEqualTo(5);
		}

	}

	@Test
	void runTotalNeverExceedsPerRun() {
		for (CallLimit limit : List.of(PROD, DEV)) {
			for (int planned : new int[] { 0, 10, 60 }) {
				KopisCallPolicy p = newPolicy(limit);
				p.startJob(planned);
				for (String step : KopisCallPolicy.STEPS) {
					p.startStep(step);
					// 割り当てまで使い、さらに呼ぼうとする
					while (true) {
						try {
							p.call(() -> "x");
						}
						catch (KopisCallLimitException e) {
							break;
						}
					}
				}
				assertThat(p.runCalls()).as("%s P=%d", limit, planned).isEqualTo(limit.perRun());
			}
		}
	}

	@Test
	void misconfigurationFailsAtStartup() {
		assertThatThrownBy(() -> newPolicy(new CallLimit(0, 4, 2, 2, 1))).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> newPolicy(new CallLimit(20, -1, 2, 2, 1)))
			.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> newPolicy(new CallLimit(20, 4, 2, 2, -1)))
			.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> newPolicy(slept, MIN, MAX, null, random)).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> newPolicy(slept, null, MAX, DEV, random)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("catticket.kopis.interval-min");
		assertThatThrownBy(() -> newPolicy(slept, MIN, null, DEV, random)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("catticket.kopis.interval-max");
		assertThatThrownBy(() -> newPolicy(slept, Duration.ofSeconds(-1), MAX, DEV, random))
			.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> newPolicy(slept, MIN, Duration.ofSeconds(-1), DEV, random))
			.isInstanceOf(IllegalStateException.class);
		// 最大 < 最小
		assertThatThrownBy(() -> newPolicy(slept, MAX, MIN, DEV, random)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("catticket.kopis.interval-max");
		assertThatThrownBy(() -> newPolicy(slept, MIN, MAX, DEV, null)).isInstanceOf(NullPointerException.class);
	}

	@Test
	void unknownStepNameIsRejected() {
		assertThatThrownBy(() -> policy.startStep("S5")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> policy.startStep("S7")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void callOutsideAStepIsNotSent() {
		KopisCallPolicy fresh = newPolicy(DEV);
		AtomicInteger attempts = new AtomicInteger();

		// 割り当てが決まる前（startStep の前）は 0 回
		assertThatThrownBy(() -> fresh.call(failing(attempts, new IllegalStateException("must not be sent"))))
			.isInstanceOf(KopisCallLimitException.class);
		assertThat(attempts).hasValue(0);
	}

	/** 起動のログ（05 の 3.5 の「起動のログで確かめること」。使った上限の値をこの行で確かめる） */
	@Nested
	class StartupLog {

		private final Logger logger = (Logger) LoggerFactory.getLogger(KopisCallPolicy.class);

		private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

		@BeforeEach
		void attach() {
			appender.start();
			logger.addAppender(appender);
		}

		@AfterEach
		void detach() {
			logger.detachAppender(appender);
		}

		private List<String> messages(Level level) {
			return appender.list.stream()
				.filter(e -> e.getLevel() == level)
				.map(ILoggingEvent::getFormattedMessage)
				.toList();
		}

		@Test
		void infoShowsTheIntervalsRetryWaitsAndAllFiveLimits() {
			newPolicy(new CallLimit(40, 22, 4, 4, 3));

			assertThat(messages(Level.INFO)).containsExactly("KOPIS calls: interval=PT15S-PT30S (random), "
					+ "retry waits=[PT30S, PT1M], per-run=40, S2 up to 22 (planned + 2), S3=4, S4=4, S6=3");
			assertThat(messages(Level.WARN)).isEmpty();
		}

		@Test
		void twentyWithAllFiveValuesDoesNotWarn() {
			newPolicy(DEV);

			assertThat(messages(Level.INFO)).singleElement()
				.asString()
				.contains("per-run=20, S2 up to 4 (planned + 2), S3=2, S4=2, S6=1");
			assertThat(messages(Level.WARN)).isEmpty();
		}

		@Test
		void twentyWithTheProductionStepLimitsWarns() {
			// 20 の段で per-run だけを渡した（s2〜s6 が本番の値のまま）。後ろの上限の和 33 ≥ 20
			newPolicy(new CallLimit(20, 22, 4, 4, 3));

			assertThat(messages(Level.WARN)).singleElement().asString().contains("leave nothing for S1");
		}

		@Test
		void startJobLogsThePlanAndTheS1Allowance() {
			KopisCallPolicy p = newPolicy(PROD);
			appender.list.clear();

			p.startJob(10);

			assertThat(messages(Level.INFO)).containsExactly("KOPIS run: S2 planned=10, S2 cap=12, S1 up to 37");
		}

	}

}
