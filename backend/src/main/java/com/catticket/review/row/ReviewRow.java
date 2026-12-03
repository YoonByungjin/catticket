package com.catticket.review.row;

import java.time.LocalDateTime;

/**
 * レビューの行（06 の 4.3 の findByUserAndPerformance）。nickname は投稿者のもの、createdAt は Asia/Seoul の壁時計の時刻。
 */
public record ReviewRow(long reviewId, int rating, String body, String nickname, LocalDateTime createdAt) {
}
