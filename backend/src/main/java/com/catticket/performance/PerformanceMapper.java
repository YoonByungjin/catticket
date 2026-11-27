package com.catticket.performance;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.catticket.common.code.Lang;
import com.catticket.performance.row.MarkerRow;
import com.catticket.performance.row.PerformanceCondition;
import com.catticket.performance.row.VenueCandidateRow;

/**
 * 公演・会場の参照（mapper/performance/PerformanceMapper.xml。06 の 4.1）。
 */
@Mapper
public interface PerformanceMapper {

	/** API-02: 検索の条件に合う公開中の公演の、座標のある会場ごとの数。会場 ID の順 */
	List<MarkerRow> findMarkers(PerformanceCondition condition);

	/**
	 * API-06: 公開中の公演がある会場のうち、会場名（lang = ja なら翻訳した名前も）に keywordLike を含むもの。
	 * 会場名 → 会場 ID の順で最大 20 件。today は公開中の判定に使う（SQL で CURRENT_DATE を使わない。06 の 3.1）
	 */
	List<VenueCandidateRow> findVenueCandidates(String keywordLike, Lang lang, LocalDate today);

}
