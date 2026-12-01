package com.catticket.ranking;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;

import com.catticket.common.code.PeriodType;
import com.catticket.common.display.Period;
import com.catticket.ranking.row.CollectionRow;
import com.catticket.ranking.row.GenreTrendRow;
import com.catticket.ranking.row.RankingEntryRow;

/**
 * 人気順位・ジャンル別トレンドの Mapper（mapper/ranking/RankingMapper.xml。06 の 4.4）。
 */
@Mapper
public interface RankingMapper {

	/** すでに終わった期間（末日 &lt; 今日）のうち、収集が終わっている直近の期間（03 の 4.9）。genreCode は ALL かジャンルのコード */
	Optional<CollectionRow> findLatestCompleted(PeriodType periodType, String genreCode, LocalDate today);

	/** 表示できない公演（非表示・公演の行がない）を除いた上位（03 の 9.1）。提供元の順位 → 公演 ID の順 */
	List<RankingEntryRow> findTopVisible(long collectionId, int limit);

	/** 組と初日が一致する収集の完了の記録（API-21 の直前の期間。0〜1 行） */
	Optional<CollectionRow> findCollection(PeriodType periodType, String genreCode, LocalDate periodStart);

	/** 保存したジャンル別トレンドのうち、末日が最も新しい期間（03 の API-22） */
	Optional<Period> findLatestGenreTrendPeriod();

	/** その期間のジャンル別トレンド。保存した割合の大きい順 → ジャンルのコードの順 */
	List<GenreTrendRow> findGenreTrends(Period period);

}
