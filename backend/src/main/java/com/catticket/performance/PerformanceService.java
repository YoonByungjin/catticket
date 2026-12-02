package com.catticket.performance;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.catticket.common.code.Lang;
import com.catticket.common.db.Likes;
import com.catticket.common.display.LocalizedTextFactory;
import com.catticket.common.display.PageResponse;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.display.PerformanceSummary;
import com.catticket.common.display.PerformanceSummaryRow;
import com.catticket.common.display.Rating;
import com.catticket.common.error.ApiException;
import com.catticket.common.error.ErrorCode;
import com.catticket.common.security.Role;
import com.catticket.common.security.SessionUser;
import com.catticket.common.time.DateTimes;
import com.catticket.common.validation.PageQuery;
import com.catticket.favorite.FavoriteService;
import com.catticket.performance.dto.MarkerItem;
import com.catticket.performance.dto.MarkersResponse;
import com.catticket.performance.dto.PerformanceDetailResponse;
import com.catticket.performance.dto.PerformanceDetailResponse.BookingSiteItem;
import com.catticket.performance.dto.PerformanceDetailResponse.VenueDetail;
import com.catticket.performance.dto.PerformanceDetailResponse.Viewer;
import com.catticket.performance.dto.PerformanceFilterQuery;
import com.catticket.performance.dto.VenueCandidate;
import com.catticket.performance.dto.VenueCandidatesResponse;
import com.catticket.performance.row.BookingSiteRow;
import com.catticket.performance.row.MarkerRow;
import com.catticket.performance.row.PerformanceCondition;
import com.catticket.performance.row.PerformanceDetailRow;
import com.catticket.performance.row.VenueCandidateRow;
import com.catticket.ranking.RankingService;
import com.catticket.ranking.dto.RankingBadge;
import com.catticket.review.RatingStat;
import com.catticket.review.ReviewService;
import com.catticket.summary.PerformanceSummaryAssembler;
import com.catticket.translation.TranslationLookupService;

/**
 * 公演・会場の参照（06 の 4.1）。
 */
@Service
public class PerformanceService {

	/** 予約サイトの行の出どころ（04 の booking_site.source） */
	static final String SOURCE_ADMIN = "ADMIN";

	static final String SOURCE_COLLECTED = "COLLECTED";

	private final PerformanceMapper mapper;

	private final TranslationLookupService translationLookupService;

	private final PerformanceSummaryAssembler summaryAssembler;

	private final ReviewService reviewService;

	private final RankingService rankingService;

	private final FavoriteService favoriteService;

	private final Clock clock;

	public PerformanceService(PerformanceMapper mapper, TranslationLookupService translationLookupService,
			PerformanceSummaryAssembler summaryAssembler, ReviewService reviewService, RankingService rankingService,
			FavoriteService favoriteService, Clock clock) {
		this.mapper = mapper;
		this.translationLookupService = translationLookupService;
		this.summaryAssembler = summaryAssembler;
		this.reviewService = reviewService;
		this.rankingService = rankingService;
		this.favoriteService = favoriteService;
		this.clock = clock;
	}

	/** API-01: 公演の検索。カードには評価を入れる（03 の 7.2。Issue #48 の M-15） */
	@Transactional(readOnly = true)
	public PageResponse<PerformanceSummary> search(PerformanceFilterQuery filter, PageQuery page) {
		LocalDate today = DateTimes.today(clock);
		PerformanceCondition condition = filter.toCondition(today);
		long total = mapper.count(condition);
		List<PerformanceSummaryRow> rows = mapper.search(condition.withPage(page.size(), page.offset()));
		List<PerformanceSummary> items = summaryAssembler.assemble(rows, filter.toLang(), today, true);
		return PageResponse.of(items, page, total);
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

	/**
	 * API-03: 公演詳細（03 の API-03）。表示できる公演（非表示でない）だけ。
	 *
	 * @param user 未ログインは null。viewer は一般ユーザーのときだけ作る（管理者は null）
	 */
	@Transactional(readOnly = true)
	public PerformanceDetailResponse getDetail(String performanceId, Lang lang, SessionUser user) {
		LocalDate today = DateTimes.today(clock);
		PerformanceDetailRow row = mapper.findVisibleDetail(performanceId)
			.orElseThrow(() -> new ApiException(ErrorCode.PERFORMANCE_NOT_FOUND));
		// 修正があれば修正の行だけ、なければ自動収集の行（04 の DB-02）
		List<BookingSiteRow> sites = mapper.findBookingSites(row.id(),
				row.hasBookingSiteOverride() ? SOURCE_ADMIN : SOURCE_COLLECTED);
		RatingStat stat = reviewService.findRatingStats(List.of(row.id())).get(row.id());
		Rating rating = stat == null ? Rating.of(0, 0) : Rating.of(stat.sum(), stat.count());
		List<RankingBadge> rankings = rankingService.findRankingsOf(row.performanceId(), row.genreCode(), today);
		Viewer viewer = null;
		if (user != null && user.role() == Role.USER) {
			viewer = new Viewer(favoriteService.isFavorite(user.userId(), row.id()),
					reviewService.findMine(row.id(), user.userId()).orElse(null));
		}

		Map<String, String> translations = translations(lang, detailOriginals(row, sites));
		VenueDetail venue = new VenueDetail(row.venueId(), LocalizedTextFactory.of(row.venueName(), lang, translations),
				LocalizedTextFactory.of(row.venueAddress(), lang, translations), row.hasLocation());
		List<BookingSiteItem> bookingSites = sites.stream()
			.map(s -> new BookingSiteItem(LocalizedTextFactory.of(s.name(), lang, translations), s.url()))
			.toList();
		return new PerformanceDetailResponse(row.performanceId(),
				LocalizedTextFactory.of(row.title(), lang, translations),
				PerformanceStatus.of(row.startDate(), row.endDate(), today), row.startDate(), row.endDate(),
				row.genreCode(), venue, LocalizedTextFactory.of(row.castText(), lang, translations),
				LocalizedTextFactory.of(row.ticketPrice(), lang, translations),
				LocalizedTextFactory.of(row.scheduleText(), lang, translations),
				LocalizedTextFactory.of(row.runtime(), lang, translations),
				LocalizedTextFactory.of(row.ageLimit(), lang, translations), row.posterUrl(), row.openRun(),
				row.hasAward(), bookingSites, rating, !today.isBefore(row.startDate()), rankings, viewer);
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

	/**
	 * API-05 用（surrounding から呼ぶ）。会場（KOPIS の ID）ごとの公開中の公演。並び順は API-01 と同じ。
	 *
	 * @param today 呼ぶ側のリクエストで1回だけ求めた今日（03 の 7.1）
	 */
	@Transactional(readOnly = true)
	public List<PerformanceSummaryRow> findPublicByVenueIds(Collection<String> venueIds, LocalDate today) {
		// 空の IN は SQL の誤りになるので、SQL を呼ばない
		if (venueIds == null || venueIds.isEmpty()) {
			return List.of();
		}
		return mapper.findPublicByVenueIds(List.copyOf(venueIds), today);
	}

	// API-03 で訳す原文（公演名・会場名・住所・出演者などと予約サイトの名前）。null は lookup が除く
	private static List<String> detailOriginals(PerformanceDetailRow row, List<BookingSiteRow> sites) {
		List<String> originals = new ArrayList<>();
		originals.add(row.title());
		originals.add(row.venueName());
		originals.add(row.venueAddress());
		originals.add(row.castText());
		originals.add(row.ticketPrice());
		originals.add(row.scheduleText());
		originals.add(row.runtime());
		originals.add(row.ageLimit());
		for (BookingSiteRow s : sites) {
			originals.add(s.name());
		}
		return originals;
	}

	// 翻訳は lang = ja のときだけ、まとめて1回引く（1行ずつ引かない。06 の 4.10）
	private Map<String, String> translations(Lang lang, Collection<String> originals) {
		if (lang != Lang.JA || originals.isEmpty()) {
			return Map.of();
		}
		return translationLookupService.lookup(originals);
	}

}
