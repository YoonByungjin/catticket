package com.catticket.surrounding;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;

import com.catticket.common.geo.GeoBounds;
import com.catticket.surrounding.row.LockerRow;
import com.catticket.surrounding.row.StationRow;
import com.catticket.surrounding.row.VenueLocationRow;
import com.catticket.surrounding.row.VenueRow;

/**
 * 周辺の参照（mapper/surrounding/SurroundingMapper.xml。06 の 4.2）。
 */
@Mapper
public interface SurroundingMapper {

	Optional<VenueRow> findVenue(String kopisVenueId);

	/** SQL の前の絞り込み（四角の中）。500 m の判定は Java の NearbyFilter で行う */
	List<StationRow> findStationsInBounds(GeoBounds bounds);

	/** stationIds は空にしない（IN () は SQL の誤り。呼ぶ側が空なら呼ばない） */
	List<LockerRow> findLockersByStationIds(Collection<Long> stationIds);

	/**
	 * API-05: 四角の中の、公開中の公演（03 の 1.6）がある会場（座標のある会場だけ）。500 m の判定は Java の NearbyFilter で行う。
	 * today は公開中の判定に使う（SQL で CURRENT_DATE を使わない。06 の 3.1）
	 */
	List<VenueLocationRow> findPublicVenuesInBounds(GeoBounds bounds, LocalDate today);

}
