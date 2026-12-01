package com.catticket.ranking;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.catticket.ranking.dto.GenreTrendResponse;
import com.catticket.ranking.dto.RankingResponse;
import com.catticket.ranking.dto.RisingResponse;

/**
 * 人気順位・人気急上昇・ジャンル別トレンドの API（06 の 4.4）。
 */
@RestController
@RequestMapping("/api")
public class RankingController {

	private final RankingService rankingService;

	public RankingController(RankingService rankingService) {
		this.rankingService = rankingService;
	}

	/** API-20 */
	@GetMapping("/rankings")
	public RankingResponse rankings(@Valid RankingQuery query) {
		return rankingService.getRanking(query.toPeriodType(), query.genre(), query.toLang());
	}

	/** API-21。クエリの検証は API-20 と同じ */
	@GetMapping("/rankings/rising")
	public RisingResponse rising(@Valid RankingQuery query) {
		return rankingService.getRising(query.toPeriodType(), query.genre(), query.toLang());
	}

	/** API-22（クエリなし） */
	@GetMapping("/genre-trends")
	public GenreTrendResponse genreTrends() {
		return rankingService.getGenreTrend();
	}

}
