package com.catticket.surrounding;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.catticket.common.geo.GeoBounds;
import com.catticket.common.geo.GeoDistance;
import com.catticket.surrounding.NearbyFilter.NearbyLocker;
import com.catticket.surrounding.NearbyFilter.NearbyStation;
import com.catticket.surrounding.NearbyFilter.NearbyVenueLocation;
import com.catticket.surrounding.row.LockerRow;
import com.catticket.surrounding.row.StationRow;
import com.catticket.surrounding.row.VenueLocationRow;

class NearbyFilterTest {

	private static final BigDecimal LAT = new BigDecimal("37.511044");

	private static final BigDecimal LNG = new BigDecimal("127.099164");

	/** 同じ経度で北へ meters 進んだ緯度（子午線の上ではハバーサインの距離 = R × 緯度の差） */
	private static BigDecimal northOf(double meters) {
		return BigDecimal.valueOf(LAT.doubleValue() + Math.toDegrees(meters / GeoDistance.EARTH_RADIUS_METERS));
	}

	private static StationRow station(long id, String name, int line, double metersNorth) {
		return new StationRow(id, name, null, line, northOf(metersNorth), LNG);
	}

	@Test
	void boundaryIsInclusiveAt500Meters() {
		// 500m 以下を「500m 以内」とする（03 の 4.5）
		assertThat(NearbyFilter.isWithin(499.9)).isTrue();
		assertThat(NearbyFilter.isWithin(500.0)).isTrue();
		assertThat(NearbyFilter.isWithin(500.1)).isFalse();
	}

	@Test
	void stationsAtBoundaryDistances() {
		List<NearbyStation> result = NearbyFilter.stations(LAT, LNG,
				List.of(station(1, "가", 1, 499.9), station(2, "나", 2, 500.1), station(3, "다", 3, 499.999)));

		assertThat(result).extracting(n -> n.station().id()).containsExactly(1L, 3L);
		// 判定は丸める前、表示は四捨五入（499.9 → 500）
		assertThat(result.get(0).meters()).isCloseTo(499.9, org.assertj.core.data.Offset.offset(1e-6));
		assertThat(result.get(0).distanceMeters()).isEqualTo(500);
		assertThat(result.get(1).distanceMeters()).isEqualTo(500);
	}

	@Test
	void roundsHalfUp() {
		assertThat(NearbyFilter.roundMeters(499.4)).isEqualTo(499);
		assertThat(NearbyFilter.roundMeters(499.5)).isEqualTo(500);
		assertThat(NearbyFilter.roundMeters(0.0)).isZero();
	}

	@Test
	void stationsAreSortedByDistanceThenNameThenLine() {
		List<NearbyStation> result = NearbyFilter.stations(LAT, LNG,
				List.of(station(1, "나", 2, 300), station(2, "나", 1, 300), station(3, "가", 4, 300),
						station(4, "가", 1, 100)));

		// 距離（丸める前）→ 駅名 → 路線（03 の 8.2）
		assertThat(result).extracting(n -> n.station().id()).containsExactly(4L, 3L, 2L, 1L);
	}

	@Test
	void lockersUseStationDistanceAndAreSorted() {
		List<NearbyStation> stations = NearbyFilter.stations(LAT, LNG,
				List.of(station(1, "나", 1, 200), station(2, "가", 1, 200), station(3, "다", 1, 100),
						station(9, "라", 1, 700)));
		List<NearbyLocker> result = NearbyFilter.lockers(stations,
				List.of(new LockerRow(1, "2번 출입구"), new LockerRow(1, "1번 출입구"), new LockerRow(2, "B"),
						new LockerRow(3, "A"), new LockerRow(9, "500m の外の駅")));

		// 距離 → 駅名 → 路線 → 位置の文章。500m の外の駅のロッカーは入らない
		assertThat(result).extracting(n -> n.station().station().id() + ":" + n.locker().locationText())
			.containsExactly("3:A", "2:B", "1:1번 출입구", "1:2번 출입구");
		assertThat(result.get(0).station().distanceMeters()).isEqualTo(100);
	}

	@Test
	void boundsCoverTheRadius() {
		GeoBounds b = NearbyFilter.bounds(LAT, LNG);
		// 500.1m 先の駅も四角の中に入る（SQL で落とさず、Java で判定する）
		assertThat(northOf(500.1)).isLessThan(b.maxLatitude());
		assertThat(b.minLatitude()).isLessThan(LAT);
		assertThat(b.minLongitude()).isLessThan(LNG);
		assertThat(b.maxLongitude()).isGreaterThan(LNG);
	}

	@Test
	void venuesAtBoundaryDistancesAreSortedByDistanceThenVenueId() {
		List<NearbyVenueLocation> result = NearbyFilter.venues(LAT, LNG,
				List.of(venue("FC3", 499.9), venue("FC4", 500.1), venue("FC2", 100), venue("FC1", 100)));

		// 500m 以下（丸める前）だけ。距離 → 会場 ID の順（03 の API-05）
		assertThat(result).extracting(n -> n.venue().venueId()).containsExactly("FC1", "FC2", "FC3");
		assertThat(result.get(0).distanceMeters()).isEqualTo(100);
		// 判定は丸める前、表示は四捨五入（499.9 → 500）
		assertThat(result.get(2).distanceMeters()).isEqualTo(500);
	}

	private static VenueLocationRow venue(String venueId, double metersNorth) {
		return new VenueLocationRow(venueId, "극장", northOf(metersNorth), LNG);
	}

}
