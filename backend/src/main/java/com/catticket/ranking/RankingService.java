package com.catticket.ranking;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.catticket.common.code.Lang;
import com.catticket.common.code.PeriodType;
import com.catticket.common.display.Period;
import com.catticket.common.display.PerformanceSummary;
import com.catticket.common.display.PerformanceSummaryRow;
import com.catticket.common.time.DateTimes;
import com.catticket.ranking.dto.GenreTrendItem;
import com.catticket.ranking.dto.GenreTrendResponse;
import com.catticket.ranking.dto.RankingBadge;
import com.catticket.ranking.dto.RankingItem;
import com.catticket.ranking.dto.RankingResponse;
import com.catticket.ranking.dto.RisingItem;
import com.catticket.ranking.dto.RisingResponse;
import com.catticket.ranking.row.CollectionRow;
import com.catticket.ranking.row.GenreTrendRow;
import com.catticket.ranking.row.RankingEntryRow;
import com.catticket.summary.PerformanceSummaryAssembler;

/**
 * 人気順位・人気急上昇・ジャンル別トレンド（06 の 4.4）。
 */
@Service
public class RankingService {

	/** 全体の順位のジャンルのコード（04 の ranking_collection.genre_code） */
	static final String GENRE_ALL = "ALL";

	/** 表示する上位の数（01 の F-29） */
	static final int TOP_SIZE = 10;

	private final RankingMapper rankingMapper;

	private final PerformanceSummaryAssembler summaryAssembler;

	private final Clock clock;

	public RankingService(RankingMapper rankingMapper, PerformanceSummaryAssembler summaryAssembler, Clock clock) {
		this.rankingMapper = rankingMapper;
		this.summaryAssembler = summaryAssembler;
		this.clock = clock;
	}

	/**
	 * API-20（03 の API-20）。表示する期間（03 の 4.9）の、振り直した上位 10 位（03 の 9.1）。
	 *
	 * @param genre ALL かジャンルのコード（Controller で検証済み）
	 * @return 表示できる期間がなければ period = null、items = []
	 */
	@Transactional(readOnly = true)
	public RankingResponse getRanking(PeriodType type, String genre, Lang lang) {
		LocalDate today = DateTimes.today(clock);
		Optional<VisibleTop> top = findVisibleTop(type, genre, today);
		if (top.isEmpty()) {
			return new RankingResponse(type, genre, null, List.of());
		}
		List<VisibleTop.Ranked> entries = top.get().entries();
		List<PerformanceSummaryRow> rows = entries.stream().map(e -> e.row().toSummaryRow()).toList();
		// SC-03 のカードは評価を除く（03 の 7.2）ので withRating = false
		List<PerformanceSummary> summaries = summaryAssembler.assemble(rows, lang, today, false);
		List<RankingItem> items = new ArrayList<>(entries.size());
		for (int i = 0; i < entries.size(); i++) {
			items.add(new RankingItem(entries.get(i).rank(), summaries.get(i)));
		}
		return new RankingResponse(type, genre, top.get().period(), List.copyOf(items));
	}

	/**
	 * API-21（03 の API-21・4.9・9.3、06 の 4.4 の「getRising の手順」）。判定の順番は 06 のとおり。
	 *
	 * @param genre ALL かジャンルのコード（Controller で検証済み）
	 */
	@Transactional(readOnly = true)
	public RisingResponse getRising(PeriodType type, String genre, Lang lang) {
		LocalDate today = DateTimes.today(clock);
		Optional<CollectionRow> current = rankingMapper.findLatestCompleted(type, genre, today);
		if (current.isEmpty()) {
			return new RisingResponse(type, genre, RisingAvailability.NO_RANKING.name(), null, null, List.of());
		}
		Period currentPeriod = current.get().period();
		// 直前の期間は暦から計算する（完了の記録がなくても P-17 の文言に要る）
		Period previousPeriod = RankingPeriods.previous(type, current.get().periodStart());
		Optional<CollectionRow> previous = rankingMapper.findCollection(type, genre, previousPeriod.start());
		if (previous.isEmpty()) {
			return new RisingResponse(type, genre, RisingAvailability.NO_PREVIOUS_RANKING.name(), currentPeriod,
					previousPeriod, List.of());
		}
		RisingResult result = RisingCalculator.calculate(Optional.of(toVisibleTop(current.get())),
				Optional.of(toVisibleTop(previous.get())));
		List<PerformanceSummaryRow> rows = result.rows().stream().map(r -> r.entry().row().toSummaryRow()).toList();
		// SC-03 のカードは評価を除く（03 の 7.2）ので withRating = false
		List<PerformanceSummary> summaries = summaryAssembler.assemble(rows, lang, today, false);
		List<RisingItem> items = new ArrayList<>(rows.size());
		for (int i = 0; i < rows.size(); i++) {
			RisingRow row = result.rows().get(i);
			items.add(new RisingItem(row.entry().rank(), row.movement().name(), row.rise(), summaries.get(i)));
		}
		return new RisingResponse(type, genre, result.availability().name(), currentPeriod, previousPeriod,
				List.copyOf(items));
	}

	/**
	 * API-22（03 の API-22、06 の 4.4 の「getGenreTrend の手順」）。並びは SQL の順のまま。
	 */
	@Transactional(readOnly = true)
	public GenreTrendResponse getGenreTrend() {
		Optional<Period> period = rankingMapper.findLatestGenreTrendPeriod();
		if (period.isEmpty()) {
			return new GenreTrendResponse(null, null, List.of());
		}
		List<GenreTrendRow> rows = rankingMapper.findGenreTrends(period.get());
		if (rows.isEmpty()) {
			// 同じトランザクションなので普段は起きないが、basis を決められないので「データなし」と同じにする
			return new GenreTrendResponse(null, null, List.of());
		}
		// 同じ期間の行はみな同じ基準（04 の DB-09）
		String basis = rows.get(0).basis();
		List<GenreTrendItem> items = rows.stream()
			.map(r -> new GenreTrendItem(r.genreCode(), r.bookingCount(), r.share().setScale(1, RoundingMode.HALF_UP)))
			.toList();
		return new GenreTrendResponse(period.get(), basis, items);
	}

	/**
	 * API-03 の rankings（03 の 4.3）。3 期間 × 全体・その公演のジャンルの組で API-20 と同じ上位 10 位を求め、入っているものだけ返す。
	 *
	 * @param performanceId KOPIS の公演 ID
	 * @param genre その公演の、修正を反映したジャンルのコード
	 * @return 並び順は DAILY → WEEKLY → MONTHLY、それぞれ ALL → ジャンル（03 の API-03）
	 */
	@Transactional(readOnly = true)
	public List<RankingBadge> findRankingsOf(String performanceId, String genre, LocalDate today) {
		List<RankingBadge> badges = new ArrayList<>();
		for (PeriodType type : PeriodType.values()) {
			for (String genreCode : List.of(GENRE_ALL, genre)) {
				findVisibleTop(type, genreCode, today).ifPresent(top -> top.entries()
					.stream()
					.filter(e -> e.row().performanceId().equals(performanceId))
					.findFirst()
					.ifPresent(e -> badges.add(new RankingBadge(type, genreCode, e.rank(), top.period()))));
			}
		}
		return badges;
	}

	/**
	 * 表示する期間の上位 10 位（API-20 の getRanking と共通）。表示できる期間がなければ空。
	 * 除く行は SQL で落としているので、並んだ順に 1 から振る（同じ提供元の順位でも別の番号。03 の 9.1）。
	 */
	Optional<VisibleTop> findVisibleTop(PeriodType type, String genreCode, LocalDate today) {
		return rankingMapper.findLatestCompleted(type, genreCode, today).map(this::toVisibleTop);
	}

	/** その組の上位 10 位を 1 から振り直す（API-20・API-03・API-21 で共通。03 の 9.1） */
	private VisibleTop toVisibleTop(CollectionRow collection) {
		List<RankingEntryRow> rows = rankingMapper.findTopVisible(collection.id(), TOP_SIZE);
		List<VisibleTop.Ranked> ranked = new ArrayList<>(rows.size());
		for (int i = 0; i < rows.size(); i++) {
			ranked.add(new VisibleTop.Ranked(i + 1, rows.get(i)));
		}
		return new VisibleTop(collection.period(), List.copyOf(ranked));
	}

}
