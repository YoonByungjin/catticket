package com.catticket.favorite;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * お気に入り（06 の 4.7）。今は API-03 の viewer.isFavorite の読み取りだけ。一覧・登録・解除（API-43〜45）は W2-4 で足す。
 */
@Service
public class FavoriteService {

	private final FavoriteMapper favoriteMapper;

	public FavoriteService(FavoriteMapper favoriteMapper) {
		this.favoriteMapper = favoriteMapper;
	}

	/** performanceId は内部の ID（performance.id） */
	@Transactional(readOnly = true)
	public boolean isFavorite(long userId, long performanceId) {
		return favoriteMapper.exists(userId, performanceId);
	}

}
