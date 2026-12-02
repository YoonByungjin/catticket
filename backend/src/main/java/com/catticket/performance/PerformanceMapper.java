package com.catticket.performance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;

import com.catticket.common.code.Lang;
import com.catticket.common.display.PerformanceSummaryRow;
import com.catticket.performance.row.BookingSiteRow;
import com.catticket.performance.row.MarkerRow;
import com.catticket.performance.row.PerformanceCondition;
import com.catticket.performance.row.PerformanceDetailRow;
import com.catticket.performance.row.VenueCandidateRow;

/**
 * 公演・会場の参照（mapper/performance/PerformanceMapper.xml。06 の 4.1）。
 */
@Mapper
public interface PerformanceMapper {

	/** API-01: 検索の条件に合う公開中の公演の1ページ。公演開始日 → 公演 ID の順（limit・offset が必要） */
	List<PerformanceSummaryRow> search(PerformanceCondition condition);

	/** API-01: search と同じ条件の件数（limit・offset は使わない） */
	long count(PerformanceCondition condition);

	/** API-02: 検索の条件に合う公開中の公演の、座標のある会場ごとの数。会場 ID の順 */
	List<MarkerRow> findMarkers(PerformanceCondition condition);

	/** API-03: 表示できる公演（非表示でない。終わった公演を含む。03 の 1.6）と会場 */
	Optional<PerformanceDetailRow> findVisibleDetail(String kopisPerformanceId);

	/** API-03: 予約サイト。source は ADMIN（修正あり）か COLLECTED。並び順のとおり */
	List<BookingSiteRow> findBookingSites(long performanceId, String source);

	/**
	 * API-06: 公開中の公演がある会場のうち、会場名（lang = ja なら翻訳した名前も）に keywordLike を含むもの。
	 * 会場名 → 会場 ID の順で最大 20 件。today は公開中の判定に使う（SQL で CURRENT_DATE を使わない。06 の 3.1）
	 */
	List<VenueCandidateRow> findVenueCandidates(String keywordLike, Lang lang, LocalDate today);

	/** API-05: 会場（KOPIS の ID）ごとの公開中の公演。並び順は API-01 と同じ。venueIds は空にしない（IN () は SQL の誤り） */
	List<PerformanceSummaryRow> findPublicByVenueIds(Collection<String> venueIds, LocalDate today);

}
