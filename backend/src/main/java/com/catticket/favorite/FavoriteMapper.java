package com.catticket.favorite;

import org.apache.ibatis.annotations.Mapper;

/**
 * お気に入りの Mapper（mapper/favorite/FavoriteMapper.xml。06 の 4.7）。今は API-03 の読み取りだけ。一覧・登録・解除は W2-4 で足す。
 */
@Mapper
public interface FavoriteMapper {

	/** performanceId は内部の ID（performance.id） */
	boolean exists(long userId, long performanceId);

}
