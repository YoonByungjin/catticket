package com.catticket.surrounding;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.catticket.common.geo.GeoBounds;
import com.catticket.common.geo.GeoDistance;
import com.catticket.surrounding.row.LockerRow;
import com.catticket.surrounding.row.StationRow;
import com.catticket.surrounding.row.VenueLocationRow;

/**
 * 周辺の距離の判定と並べ替え（03 の 4.5・8.2。06 の 4.2）。Spring に依存しない。
 * 500 m の判定は丸める前の距離で行い、500 m ちょうどは含める。
 */
public final class NearbyFilter {

	/** 「500m 以内」（03 の 4.5） */
	public static final int RADIUS_METERS = 500;

	/** SQL の前の絞り込みの四角（06 の 3.6 の GeoBounds。境目の取りこぼしがないよう半径より広く取る） */
	public static final int BOUNDS_METERS = 600;

	private NearbyFilter() {
	}

	public static GeoBounds bounds(BigDecimal latitude, BigDecimal longitude) {
		return GeoBounds.around(latitude, longitude, BOUNDS_METERS);
	}

	/** 丸める前の距離で判定する（03 の 7.2） */
	public static boolean isWithin(double meters) {
		return meters <= RADIUS_METERS;
	}

	/** 画面に出す距離（整数の m、四捨五入。03 の 7.2） */
	public static int roundMeters(double meters) {
		return (int) Math.round(meters);
	}

	public static double meters(BigDecimal lat1, BigDecimal lng1, BigDecimal lat2, BigDecimal lng2) {
		return GeoDistance.meters(lat1.doubleValue(), lng1.doubleValue(), lat2.doubleValue(), lng2.doubleValue());
	}

	/** 500 m 以内の駅。距離（丸める前）→ 駅名（原文）→ 路線の順（03 の 8.2） */
	public static List<NearbyStation> stations(BigDecimal latitude, BigDecimal longitude, List<StationRow> candidates) {
		List<NearbyStation> result = new ArrayList<>();
		for (StationRow s : candidates) {
			double d = meters(latitude, longitude, s.latitude(), s.longitude());
			if (isWithin(d)) {
				result.add(new NearbyStation(s, d));
			}
		}
		result.sort(Comparator.comparingDouble(NearbyStation::meters)
			.thenComparing(n -> n.station().nameKo())
			.thenComparingInt(n -> n.station().line()));
		return List.copyOf(result);
	}

	/**
	 * コインロッカーに属する駅の距離を付ける。距離 → 駅名（原文）→ 路線 → 位置の文章（原文）の順（03 の 8.2）。
	 * 500 m 以内の駅（{@link #stations} の結果）に属さないロッカーは除く。
	 */
	public static List<NearbyLocker> lockers(List<NearbyStation> stations, List<LockerRow> lockers) {
		Map<Long, NearbyStation> byId = new HashMap<>();
		for (NearbyStation s : stations) {
			byId.put(s.station().id(), s);
		}
		List<NearbyLocker> result = new ArrayList<>();
		for (LockerRow l : lockers) {
			NearbyStation s = byId.get(l.stationId());
			if (s != null) {
				result.add(new NearbyLocker(l, s));
			}
		}
		result.sort(Comparator.comparingDouble((NearbyLocker n) -> n.station().meters())
			.thenComparing(n -> n.station().station().nameKo())
			.thenComparingInt(n -> n.station().station().line())
			.thenComparing(n -> n.locker().locationText()));
		return List.copyOf(result);
	}

	/** API-05: 500 m 以内の会場。距離（丸める前）→ 会場 ID の順（03 の API-05） */
	public static List<NearbyVenueLocation> venues(BigDecimal latitude, BigDecimal longitude,
			List<VenueLocationRow> candidates) {
		List<NearbyVenueLocation> result = new ArrayList<>();
		for (VenueLocationRow v : candidates) {
			double d = meters(latitude, longitude, v.latitude(), v.longitude());
			if (isWithin(d)) {
				result.add(new NearbyVenueLocation(v, d));
			}
		}
		result.sort(Comparator.comparingDouble(NearbyVenueLocation::meters)
			.thenComparing(n -> n.venue().venueId()));
		return List.copyOf(result);
	}

	/** 500 m 以内の会場と、丸める前の距離 */
	public record NearbyVenueLocation(VenueLocationRow venue, double meters) {

		public int distanceMeters() {
			return roundMeters(meters);
		}

	}

	/** 500 m 以内の駅と、丸める前の距離 */
	public record NearbyStation(StationRow station, double meters) {

		public int distanceMeters() {
			return roundMeters(meters);
		}

	}

	/** コインロッカーと、属する駅（距離は駅の座標で決める。03 の 4.5） */
	public record NearbyLocker(LockerRow locker, NearbyStation station) {
	}

}
