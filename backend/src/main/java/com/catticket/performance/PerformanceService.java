package com.catticket.performance;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.catticket.common.code.Lang;
import com.catticket.common.db.Likes;
import com.catticket.common.display.LocalizedTextFactory;
import com.catticket.common.time.DateTimes;
import com.catticket.performance.dto.MarkerItem;
import com.catticket.performance.dto.MarkersResponse;
import com.catticket.performance.dto.PerformanceFilterQuery;
import com.catticket.performance.dto.VenueCandidate;
import com.catticket.performance.dto.VenueCandidatesResponse;
import com.catticket.performance.row.MarkerRow;
import com.catticket.performance.row.VenueCandidateRow;
import com.catticket.translation.TranslationLookupService;

/**
 * 公演・会場の参照（06 の 4.1）。
 */
@Service
public class PerformanceService {

	private final PerformanceMapper mapper;

	private final TranslationLookupService translationLookupService;

	private final Clock clock;

	public PerformanceService(PerformanceMapper mapper, TranslationLookupService translationLookupService,
			Clock clock) {
		this.mapper = mapper;
		this.translationLookupService = translationLookupService;
		this.clock = clock;
	}

	/** API-02: 地図の印。会場名は lang = ja のときだけ翻訳を引く */
	@Transactional(readOnly = true)
	public MarkersResponse markers(PerformanceFilterQuery filter) {
		LocalDate today = DateTimes.today(clock);
		Lang lang = filter.toLang();
		List<MarkerRow> rows = mapper.findMarkers(filter.toCondition(today));
		Map<String, String> translations = translations(lang, rows.stream().map(MarkerRow::name).toList());
		List<MarkerItem> markers = rows.stream()
			.map(r -> new MarkerItem(r.venueId(), LocalizedTextFactory.of(r.name(), lang, translations), r.latitude(),
					r.longitude(), Math.toIntExact(r.performanceCount())))
			.toList();
		return new MarkersResponse(markers);
	}

	/** API-06: 会場の候補。keyword は前後の空白を除いた 1〜50 文字（Controller の入力チェック済み） */
	@Transactional(readOnly = true)
	public VenueCandidatesResponse findVenueCandidates(String keyword, Lang lang) {
		LocalDate today = DateTimes.today(clock);
		List<VenueCandidateRow> rows = mapper.findVenueCandidates(Likes.contains(keyword), lang, today);
		Map<String, String> translations = translations(lang, rows.stream().map(VenueCandidateRow::name).toList());
		List<VenueCandidate> items = rows.stream()
			.map(r -> new VenueCandidate(r.venueId(), LocalizedTextFactory.of(r.name(), lang, translations),
					r.district()))
			.toList();
		return new VenueCandidatesResponse(items);
	}

	// 翻訳は lang = ja のときだけ、まとめて1回引く（1行ずつ引かない。06 の 4.10）
	private Map<String, String> translations(Lang lang, Collection<String> originals) {
		if (lang != Lang.JA || originals.isEmpty()) {
			return Map.of();
		}
		return translationLookupService.lookup(originals);
	}

}
