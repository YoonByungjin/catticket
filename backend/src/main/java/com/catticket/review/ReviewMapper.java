package com.catticket.review;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;

import com.catticket.review.row.RatingStatRow;
import com.catticket.review.row.ReviewRow;

/**
 * レビューの Mapper（mapper/review/ReviewMapper.xml。06 の 4.3）。書き込みのメソッドは W2-4 で足す。
 */
@Mapper
public interface ReviewMapper {

	/** performanceIds は内部の ID。空なら呼ばない（空の IN は SQL の誤り）。レビューのない公演は行が返らない */
	List<RatingStatRow> sumAndCount(Collection<Long> performanceIds);

	/** API-03 の自分のレビュー。performanceId は内部の ID。1人1公演1件（uk_review_user_performance） */
	Optional<ReviewRow> findByUserAndPerformance(long userId, long performanceId);

}
