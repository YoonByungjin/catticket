package com.catticket.surrounding;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.catticket.common.code.Lang;
import com.catticket.common.display.LocalizedText;
import com.catticket.common.display.LocalizedTextFactory;
import com.catticket.common.error.ApiException;
import com.catticket.common.error.ErrorCode;
import com.catticket.surrounding.NearbyFilter.NearbyLocker;
import com.catticket.surrounding.NearbyFilter.NearbyStation;
import com.catticket.surrounding.dto.LockerItem;
import com.catticket.surrounding.dto.StationItem;
import com.catticket.surrounding.dto.VenueInfo;
import com.catticket.surrounding.dto.VenueSurroundingsResponse;
import com.catticket.surrounding.row.StationRow;
import com.catticket.surrounding.row.VenueRow;
import com.catticket.translation.TranslationLookupService;

/**
 * 会場の周辺（06 の 4.2）。
 */
@Service
public class SurroundingService {

	private final SurroundingMapper mapper;

	private final TranslationLookupService translationLookupService;

	public SurroundingService(SurroundingMapper mapper, TranslationLookupService translationLookupService) {
		this.mapper = mapper;
		this.translationLookupService = translationLookupService;
	}

	/** API-04: 会場があるかだけを見る（公演の公開・非表示は見ない。03 の API-04、M-7 の 4-c） */
	@Transactional(readOnly = true)
	public VenueSurroundingsResponse getVenueSurroundings(String venueId, Lang lang) {
		VenueRow venue = mapper.findVenue(venueId).orElseThrow(() -> new ApiException(ErrorCode.VENUE_NOT_FOUND));

		List<NearbyStation> stations = List.of();
		List<NearbyLocker> lockers = List.of();
		if (venue.hasLocation()) {
			List<StationRow> candidates = mapper
				.findStationsInBounds(NearbyFilter.bounds(venue.latitude(), venue.longitude()));
			stations = NearbyFilter.stations(venue.latitude(), venue.longitude(), candidates);
			// IN () にならないよう、駅がなければロッカーを引かない
			if (!stations.isEmpty()) {
				lockers = NearbyFilter.lockers(stations,
						mapper.findLockersByStationIds(stations.stream().map(s -> s.station().id()).toList()));
			}
		}

		Map<String, String> translations = translations(lang, venue, stations, lockers);
		VenueInfo info = new VenueInfo(venue.venueId(), LocalizedTextFactory.of(venue.name(), lang, translations),
				LocalizedTextFactory.of(venue.address(), lang, translations), venue.latitude(), venue.longitude());
		List<StationItem> stationItems = stations.stream()
			.map(s -> new StationItem(stationName(s.station(), lang, translations), s.station().line(),
					s.distanceMeters(), s.station().latitude(), s.station().longitude()))
			.toList();
		List<LockerItem> lockerItems = lockers.stream()
			.map(l -> new LockerItem(stationName(l.station().station(), lang, translations),
					l.station().station().line(), LocalizedTextFactory.of(l.locker().locationText(), lang, translations),
					l.station().distanceMeters()))
			.toList();
		return new VenueSurroundingsResponse(info, venue.hasLocation(), stationItems, lockerItems);
	}

	private static LocalizedText stationName(StationRow s, Lang lang, Map<String, String> translations) {
		return LocalizedTextFactory.ofStation(s.nameKo(), s.nameJa(), lang, translations);
	}

	// 会場名・住所・駅名・位置の文章の原文をまとめて1回だけ引く（lang = ja のときだけ。06 の 4.10）
	private Map<String, String> translations(Lang lang, VenueRow venue, List<NearbyStation> stations,
			List<NearbyLocker> lockers) {
		if (lang != Lang.JA) {
			return Map.of();
		}
		List<String> originals = new ArrayList<>();
		originals.add(venue.name());
		originals.add(venue.address());
		for (NearbyStation s : stations) {
			// 公式の日本語表記がある駅は翻訳を使わない（03 の 7.2）
			if (s.station().nameJa() == null || s.station().nameJa().isBlank()) {
				originals.add(s.station().nameKo());
			}
		}
		for (NearbyLocker l : lockers) {
			originals.add(l.locker().locationText());
		}
		return translationLookupService.lookup(originals);
	}

}
