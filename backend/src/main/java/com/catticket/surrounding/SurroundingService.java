package com.catticket.surrounding;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.catticket.common.code.Lang;
import com.catticket.common.display.LocalizedText;
import com.catticket.common.display.LocalizedTextFactory;
import com.catticket.common.display.PerformanceSummary;
import com.catticket.common.display.PerformanceSummaryRow;
import com.catticket.common.error.ApiException;
import com.catticket.common.error.ErrorCode;
import com.catticket.common.geo.GeoBounds;
import com.catticket.common.time.DateTimes;
import com.catticket.performance.PerformanceService;
import com.catticket.summary.PerformanceSummaryAssembler;
import com.catticket.surrounding.NearbyFilter.NearbyLocker;
import com.catticket.surrounding.NearbyFilter.NearbyStation;
import com.catticket.surrounding.NearbyFilter.NearbyVenueLocation;
import com.catticket.surrounding.dto.LocationSurroundingsResponse;
import com.catticket.surrounding.dto.LockerItem;
import com.catticket.surrounding.dto.NearbyVenue;
import com.catticket.surrounding.dto.StationItem;
import com.catticket.surrounding.dto.VenueInfo;
import com.catticket.surrounding.dto.VenueSurroundingsResponse;
import com.catticket.surrounding.row.StationRow;
import com.catticket.surrounding.row.VenueRow;
import com.catticket.translation.TranslationLookupService;

/**
 * 会場・現在地の周辺（06 の 4.2）。
 */
@Service
public class SurroundingService {

	private final SurroundingMapper mapper;

	private final TranslationLookupService translationLookupService;

	private final PerformanceService performanceService;

	private final PerformanceSummaryAssembler summaryAssembler;

	private final Clock clock;

	public SurroundingService(SurroundingMapper mapper, TranslationLookupService translationLookupService,
			PerformanceService performanceService, PerformanceSummaryAssembler summaryAssembler, Clock clock) {
		this.mapper = mapper;
		this.translationLookupService = translationLookupService;
		this.performanceService = performanceService;
		this.summaryAssembler = summaryAssembler;
		this.clock = clock;
	}

	/** API-04: 会場があるかだけを見る（公演の公開・非表示は見ない。03 の API-04、M-7 の 4-c） */
	@Transactional(readOnly = true)
	public VenueSurroundingsResponse getVenueSurroundings(String venueId, Lang lang) {
		VenueRow venue = mapper.findVenue(venueId).orElseThrow(() -> new ApiException(ErrorCode.VENUE_NOT_FOUND));

		Nearby nearby = venue.hasLocation() ? findNearby(venue.latitude(), venue.longitude()) : Nearby.EMPTY;

		List<String> originals = new ArrayList<>();
		originals.add(venue.name());
		originals.add(venue.address());
		addOriginals(originals, nearby);
		Map<String, String> translations = translations(lang, originals);
		VenueInfo info = new VenueInfo(venue.venueId(), LocalizedTextFactory.of(venue.name(), lang, translations),
				LocalizedTextFactory.of(venue.address(), lang, translations), venue.latitude(), venue.longitude());
		return new VenueSurroundingsResponse(info, venue.hasLocation(), stationItems(nearby, lang, translations),
				lockerItems(nearby, lang, translations));
	}

	/**
	 * API-05: 現在地から 500 m 以内の、公開中の公演がある会場・駅・コインロッカー（03 の API-05）。
	 * ソウルの外の座標でもエラーにせず、空の結果になる（03 の 4.5）。
	 */
	@Transactional(readOnly = true)
	public LocationSurroundingsResponse getAroundLocation(BigDecimal lat, BigDecimal lng, Lang lang) {
		LocalDate today = DateTimes.today(clock);
		Nearby nearby = findNearby(lat, lng);
		List<NearbyVenueLocation> venues = NearbyFilter.venues(lat, lng,
				mapper.findPublicVenuesInBounds(NearbyFilter.bounds(lat, lng), today));

		// 公演のカードは評価つき（03 の API-05 は PerformanceSummary。06 の 4.2）
		List<PerformanceSummaryRow> rows = performanceService
			.findPublicByVenueIds(venues.stream().map(v -> v.venue().venueId()).toList(), today);
		Map<String, List<PerformanceSummary>> byVenue = new LinkedHashMap<>();
		for (PerformanceSummary s : summaryAssembler.assemble(rows, lang, today, true)) {
			byVenue.computeIfAbsent(s.venue().venueId(), k -> new ArrayList<>()).add(s);
		}

		// 会場名・駅名・位置の文章の原文をまとめて1回だけ引く（公演名などは組み立ての部品が引く）
		List<String> originals = new ArrayList<>();
		for (NearbyVenueLocation v : venues) {
			originals.add(v.venue().name());
		}
		addOriginals(originals, nearby);
		Map<String, String> translations = translations(lang, originals);

		List<NearbyVenue> venueItems = new ArrayList<>();
		for (NearbyVenueLocation v : venues) {
			List<PerformanceSummary> performances = byVenue.get(v.venue().venueId());
			// 公演は 1 件以上（03 の API-05）。四角の照会と公演の照会は同じ条件・同じ今日なので、ふつうは空にならない
			if (performances == null || performances.isEmpty()) {
				continue;
			}
			venueItems.add(new NearbyVenue(v.venue().venueId(),
					LocalizedTextFactory.of(v.venue().name(), lang, translations), v.venue().latitude(),
					v.venue().longitude(), v.distanceMeters(), performances));
		}
		return new LocationSurroundingsResponse(List.copyOf(venueItems), stationItems(nearby, lang, translations),
				lockerItems(nearby, lang, translations));
	}

	// 500 m 以内の駅と、その駅のコインロッカー（03 の 4.5）
	private Nearby findNearby(BigDecimal latitude, BigDecimal longitude) {
		GeoBounds bounds = NearbyFilter.bounds(latitude, longitude);
		List<NearbyStation> stations = NearbyFilter.stations(latitude, longitude, mapper.findStationsInBounds(bounds));
		// IN () にならないよう、駅がなければロッカーを引かない
		if (stations.isEmpty()) {
			return Nearby.EMPTY;
		}
		List<NearbyLocker> lockers = NearbyFilter.lockers(stations,
				mapper.findLockersByStationIds(stations.stream().map(s -> s.station().id()).toList()));
		return new Nearby(stations, lockers);
	}

	private static List<StationItem> stationItems(Nearby nearby, Lang lang, Map<String, String> translations) {
		return nearby.stations()
			.stream()
			.map(s -> new StationItem(stationName(s.station(), lang, translations), s.station().line(),
					s.distanceMeters(), s.station().latitude(), s.station().longitude()))
			.toList();
	}

	private static List<LockerItem> lockerItems(Nearby nearby, Lang lang, Map<String, String> translations) {
		return nearby.lockers()
			.stream()
			.map(l -> new LockerItem(stationName(l.station().station(), lang, translations),
					l.station().station().line(), LocalizedTextFactory.of(l.locker().locationText(), lang, translations),
					l.station().distanceMeters()))
			.toList();
	}

	private static LocalizedText stationName(StationRow s, Lang lang, Map<String, String> translations) {
		return LocalizedTextFactory.ofStation(s.nameKo(), s.nameJa(), lang, translations);
	}

	private static void addOriginals(List<String> originals, Nearby nearby) {
		for (NearbyStation s : nearby.stations()) {
			// 公式の日本語表記がある駅は翻訳を使わない（03 の 7.2）
			if (s.station().nameJa() == null || s.station().nameJa().isBlank()) {
				originals.add(s.station().nameKo());
			}
		}
		for (NearbyLocker l : nearby.lockers()) {
			originals.add(l.locker().locationText());
		}
	}

	// lang = ja のときだけ引く（06 の 4.10）。訳すものがなければ呼ばない
	private Map<String, String> translations(Lang lang, List<String> originals) {
		if (lang != Lang.JA || originals.isEmpty()) {
			return Map.of();
		}
		return translationLookupService.lookup(originals);
	}

	/** 500 m 以内の駅・コインロッカー（並べ替え済み） */
	private record Nearby(List<NearbyStation> stations, List<NearbyLocker> lockers) {

		static final Nearby EMPTY = new Nearby(List.of(), List.of());

	}

}
