package com.catticket.surrounding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.catticket.common.code.Lang;
import com.catticket.common.display.LocalizedText;
import com.catticket.common.error.ApiException;
import com.catticket.common.error.ErrorCode;
import com.catticket.common.geo.GeoBounds;
import com.catticket.common.geo.GeoDistance;
import com.catticket.common.time.DateTimes;
import com.catticket.performance.PerformanceService;
import com.catticket.summary.PerformanceSummaryAssembler;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.display.PerformanceSummary;
import com.catticket.common.display.PerformanceSummaryRow;
import com.catticket.common.display.Rating;
import com.catticket.common.display.VenueRef;
import com.catticket.surrounding.dto.LocationSurroundingsResponse;
import com.catticket.surrounding.dto.LockerItem;
import com.catticket.surrounding.dto.NearbyVenue;
import com.catticket.surrounding.dto.StationItem;
import com.catticket.surrounding.dto.VenueSurroundingsResponse;
import com.catticket.surrounding.row.LockerRow;
import com.catticket.surrounding.row.StationRow;
import com.catticket.surrounding.row.VenueLocationRow;
import com.catticket.surrounding.row.VenueRow;
import com.catticket.translation.TranslationLookupService;

/**
 * SurroundingService（Mapper・翻訳・公演の Service・カードの組み立てをモックにする）。API-04・05。
 */
class SurroundingServiceTest {

	private static final BigDecimal LAT = new BigDecimal("37.511044");

	private static final BigDecimal LNG = new BigDecimal("127.099164");

	private static final VenueRow VENUE = new VenueRow("FC001247", "샤롯데씨어터", "서울특별시 송파구 올림픽로 240", LAT, LNG);

	private SurroundingMapper mapper;

	private TranslationLookupService translations;

	private PerformanceService performanceService;

	private PerformanceSummaryAssembler assembler;

	private SurroundingService service;

	// 2026-11-30 00:30 のソウル（UTC では前日）。「今日」は Asia/Seoul で決まること
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T15:30:00Z"), DateTimes.SEOUL);

	private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);

	@BeforeEach
	void setUp() {
		mapper = mock(SurroundingMapper.class);
		translations = mock(TranslationLookupService.class);
		performanceService = mock(PerformanceService.class);
		assembler = mock(PerformanceSummaryAssembler.class);
		service = new SurroundingService(mapper, translations, performanceService, assembler, CLOCK);
	}

	/** 会場から北へ meters 進んだ駅 */
	private static StationRow station(long id, String nameKo, String nameJa, int line, double meters) {
		BigDecimal lat = BigDecimal.valueOf(LAT.doubleValue() + Math.toDegrees(meters / GeoDistance.EARTH_RADIUS_METERS));
		return new StationRow(id, nameKo, nameJa, line, lat, LNG);
	}

	@Test
	void missingVenueIsNotFound() {
		given(mapper.findVenue("NOPE")).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.getVenueSurroundings("NOPE", Lang.KO)).isInstanceOf(ApiException.class)
			.extracting(e -> ((ApiException) e).code())
			.isEqualTo(ErrorCode.VENUE_NOT_FOUND);
	}

	@Test
	void venueWithoutLocationHasEmptyLists() {
		given(mapper.findVenue("FC000009")).willReturn(Optional.of(new VenueRow("FC000009", "좌표 없는 극장", null, null, null)));

		VenueSurroundingsResponse res = service.getVenueSurroundings("FC000009", Lang.KO);

		assertThat(res.hasLocation()).isFalse();
		assertThat(res.stations()).isEmpty();
		assertThat(res.lockers()).isEmpty();
		assertThat(res.venue().address()).isNull();
		assertThat(res.venue().latitude()).isNull();
		verify(mapper, never()).findStationsInBounds(any());
		verify(mapper, never()).findLockersByStationIds(anyCollection());
	}

	@Test
	void venueWithoutLocationStillTranslatesVenueInJapanese() {
		// 座標がなくても会場名・住所は翻訳する（06 の 4.2、M-13 の 13-b）
		given(mapper.findVenue("FC000009"))
			.willReturn(Optional.of(new VenueRow("FC000009", "좌표 없는 극장", "서울특별시 종로구", null, null)));
		given(translations.lookup(anyCollection())).willReturn(Map.of("좌표 없는 극장", "座標のない劇場"));

		VenueSurroundingsResponse res = service.getVenueSurroundings("FC000009", Lang.JA);

		assertThat(res.hasLocation()).isFalse();
		assertThat(res.venue().name()).isEqualTo(new LocalizedText("座標のない劇場", "좌표 없는 극장", true));
		assertThat(res.venue().address()).isEqualTo(new LocalizedText("서울특별시 종로구", "서울특별시 종로구", false));
		verify(translations).lookup(List.of("좌표 없는 극장", "서울특별시 종로구"));
	}

	@Test
	void stationsAndLockersWithin500MetersInKorean() {
		given(mapper.findVenue("FC001247")).willReturn(Optional.of(VENUE));
		StationRow jamsil2 = station(1, "잠실", "チャムシル", 2, 499.9);
		StationRow jamsil8 = new StationRow(2, "잠실", null, 8, new BigDecimal("37.512127"), new BigDecimal("127.099164"));
		given(mapper.findStationsInBounds(any()))
			.willReturn(List.of(jamsil2, jamsil8, station(3, "몽촌토성", null, 8, 500.1)));
		given(mapper.findLockersByStationIds(List.of(2L, 1L)))
			.willReturn(List.of(new LockerRow(1, "1번 출입구 주변"), new LockerRow(2, "10번 출입구")));

		VenueSurroundingsResponse res = service.getVenueSurroundings("FC001247", Lang.KO);

		assertThat(res.hasLocation()).isTrue();
		assertThat(res.venue().venueId()).isEqualTo("FC001247");
		assertThat(res.venue().name()).isEqualTo(new LocalizedText("샤롯데씨어터", "샤롯데씨어터", false));
		assertThat(res.venue().latitude()).isEqualTo(LAT);
		// 500.1m の駅は入らない。距離の近い順。ko では公式の日本語表記を使わない
		// 駅の座標は station の値のまま（M-8）
		assertThat(res.stations()).containsExactly(
				new StationItem(new LocalizedText("잠실", "잠실", false), 8, 120, new BigDecimal("37.512127"),
						new BigDecimal("127.099164")),
				new StationItem(new LocalizedText("잠실", "잠실", false), 2, 500, jamsil2.latitude(), jamsil2.longitude()));
		assertThat(res.lockers()).containsExactly(
				new LockerItem(new LocalizedText("잠실", "잠실", false), 8, new LocalizedText("10번 출입구", "10번 출입구", false),
						120),
				new LockerItem(new LocalizedText("잠실", "잠실", false), 2,
						new LocalizedText("1번 출입구 주변", "1번 출입구 주변", false), 500));
		verify(translations, never()).lookup(anyCollection());

		// SQL の前の絞り込みは会場のまわり 600m の四角
		ArgumentCaptor<GeoBounds> bounds = ArgumentCaptor.forClass(GeoBounds.class);
		verify(mapper).findStationsInBounds(bounds.capture());
		assertThat(bounds.getValue()).isEqualTo(GeoBounds.around(LAT, LNG, 600));
	}

	@Test
	void noStationsDoNotQueryLockers() {
		given(mapper.findVenue("FC001247")).willReturn(Optional.of(VENUE));
		given(mapper.findStationsInBounds(any())).willReturn(List.of(station(3, "몽촌토성", null, 8, 550)));

		VenueSurroundingsResponse res = service.getVenueSurroundings("FC001247", Lang.KO);

		assertThat(res.hasLocation()).isTrue();
		assertThat(res.stations()).isEmpty();
		assertThat(res.lockers()).isEmpty();
		verify(mapper, never()).findLockersByStationIds(anyCollection());
	}

	@Test
	void japaneseLooksUpAllOriginalsOnce() {
		given(mapper.findVenue("FC001247")).willReturn(Optional.of(VENUE));
		given(mapper.findStationsInBounds(any()))
			.willReturn(List.of(station(1, "잠실", "チャムシル", 2, 100), station(2, "몽촌토성", null, 8, 200)));
		given(mapper.findLockersByStationIds(any()))
			.willReturn(List.of(new LockerRow(1, "1번 출입구 주변"), new LockerRow(2, "2번 출입구")));
		given(translations.lookup(anyCollection())).willReturn(Map.of("샤롯데씨어터", "シャルロッテシアター",
				"서울특별시 송파구 올림픽로 240", "ソウル特別市松坡区オリンピック路240", "몽촌토성", "夢村土城", "1번 출입구 주변", "1番出口周辺"));

		VenueSurroundingsResponse res = service.getVenueSurroundings("FC001247", Lang.JA);

		assertThat(res.venue().name()).isEqualTo(new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true));
		assertThat(res.venue().address())
			.isEqualTo(new LocalizedText("ソウル特別市松坡区オリンピック路240", "서울특별시 송파구 올림픽로 240", true));
		// 駅名: 公式の日本語表記 → 翻訳 → 原文（03 の 7.2）
		assertThat(res.stations()).extracting(StationItem::name)
			.containsExactly(new LocalizedText("チャムシル", "잠실", true), new LocalizedText("夢村土城", "몽촌토성", true));
		assertThat(res.lockers()).extracting(LockerItem::stationName, LockerItem::location)
			.containsExactly(
					org.assertj.core.groups.Tuple.tuple(new LocalizedText("チャムシル", "잠실", true),
							new LocalizedText("1番出口周辺", "1번 출입구 주변", true)),
					org.assertj.core.groups.Tuple.tuple(new LocalizedText("夢村土城", "몽촌토성", true),
							new LocalizedText("2번 출입구", "2번 출입구", false)));

		// 1回だけ。公式の日本語表記がある駅名は引かない
		@SuppressWarnings("unchecked")
		ArgumentCaptor<Collection<String>> originals = ArgumentCaptor.forClass(Collection.class);
		verify(translations).lookup(originals.capture());
		assertThat(originals.getValue()).containsExactlyInAnyOrder("샤롯데씨어터", "서울특별시 송파구 올림픽로 240", "몽촌토성",
				"1번 출입구 주변", "2번 출입구");
	}

	// ---- API-05（現在地の周辺） ----

	/** 現在地（LAT, LNG）から北へ meters 進んだ会場 */
	private static VenueLocationRow venueAt(String venueId, String name, double meters) {
		BigDecimal lat = BigDecimal.valueOf(LAT.doubleValue() + Math.toDegrees(meters / GeoDistance.EARTH_RADIUS_METERS));
		return new VenueLocationRow(venueId, name, lat, LNG);
	}

	private static PerformanceSummaryRow summaryRow(long id, String performanceId, String venueId, String venueName) {
		return new PerformanceSummaryRow(id, performanceId, "공연 " + performanceId, TODAY, TODAY.plusDays(10), "GGGA",
				venueId, venueName, null, false);
	}

	private static PerformanceSummary summary(String performanceId, String venueId, String venueName) {
		return new PerformanceSummary(performanceId, new LocalizedText("공연 " + performanceId, "공연 " + performanceId, false),
				new VenueRef(venueId, new LocalizedText(venueName, venueName, false)), TODAY, TODAY.plusDays(10), "GGGA",
				PerformanceStatus.ONGOING, null, false, Rating.of(0, 0));
	}

	@Test
	void aroundLocationGroupsPublicPerformancesByVenueWithin500Meters() {
		VenueLocationRow near = venueAt("FC9", "극장 9", 100);
		VenueLocationRow nearSameDistance = venueAt("FC1", "극장 1", 100);
		VenueLocationRow edge = venueAt("FC2", "극장 2", 499.9);
		VenueLocationRow outside = venueAt("FC3", "극장 3", 500.1);
		given(mapper.findPublicVenuesInBounds(any(), any())).willReturn(List.of(edge, outside, near, nearSameDistance));
		StationRow jamsil = station(1, "잠실", "チャムシル", 2, 300);
		given(mapper.findStationsInBounds(any())).willReturn(List.of(jamsil));
		given(mapper.findLockersByStationIds(List.of(1L))).willReturn(List.of(new LockerRow(1, "1번 출입구 주변")));
		List<PerformanceSummaryRow> rows = List.of(summaryRow(11, "PF11", "FC2", "극장 2"),
				summaryRow(12, "PF12", "FC1", "극장 1"), summaryRow(13, "PF13", "FC2", "극장 2"));
		given(performanceService.findPublicByVenueIds(List.of("FC1", "FC9", "FC2"), TODAY)).willReturn(rows);
		given(assembler.assemble(rows, Lang.KO, TODAY, true)).willReturn(List.of(summary("PF11", "FC2", "극장 2"),
				summary("PF12", "FC1", "극장 1"), summary("PF13", "FC2", "극장 2")));

		LocationSurroundingsResponse res = service.getAroundLocation(LAT, LNG, Lang.KO);

		// 500.1m の会場は入らない。距離 → 会場 ID の順。公演のない会場（FC9）は出さない（公演は 1 件以上。03 の API-05）
		assertThat(res.venues()).extracting(NearbyVenue::venueId).containsExactly("FC1", "FC2");
		NearbyVenue first = res.venues().get(0);
		assertThat(first.name()).isEqualTo(new LocalizedText("극장 1", "극장 1", false));
		assertThat(first.latitude()).isEqualTo(nearSameDistance.latitude());
		assertThat(first.longitude()).isEqualTo(LNG);
		assertThat(first.distanceMeters()).isEqualTo(100);
		assertThat(first.performances()).extracting(PerformanceSummary::performanceId).containsExactly("PF12");
		// 499.9m は四捨五入で 500。公演は組み立ての順（API-01 と同じ並び）のまま
		assertThat(res.venues().get(1).distanceMeters()).isEqualTo(500);
		assertThat(res.venues().get(1).performances()).extracting(PerformanceSummary::performanceId)
			.containsExactly("PF11", "PF13");
		// 駅・ロッカーは現在地からの距離（座標は station の値のまま。M-8）
		assertThat(res.stations()).containsExactly(new StationItem(new LocalizedText("잠실", "잠실", false), 2, 300,
				jamsil.latitude(), jamsil.longitude()));
		assertThat(res.lockers()).extracting(LockerItem::distanceMeters).containsExactly(300);
		verify(translations, never()).lookup(anyCollection());

		// 会場・駅の SQL の前の絞り込みは現在地のまわり 600m の四角。今日は Asia/Seoul
		ArgumentCaptor<GeoBounds> bounds = ArgumentCaptor.forClass(GeoBounds.class);
		verify(mapper).findPublicVenuesInBounds(bounds.capture(), eq(TODAY));
		assertThat(bounds.getValue()).isEqualTo(GeoBounds.around(LAT, LNG, 600));
		verify(mapper).findStationsInBounds(GeoBounds.around(LAT, LNG, 600));
	}

	@Test
	void aroundLocationInJapaneseLooksUpVenueStationAndLockerOnce() {
		VenueLocationRow venue = venueAt("FC001247", "샤롯데씨어터", 50);
		given(mapper.findPublicVenuesInBounds(any(), any())).willReturn(List.of(venue));
		given(mapper.findStationsInBounds(any()))
			.willReturn(List.of(station(1, "잠실", "チャムシル", 2, 100), station(2, "몽촌토성", null, 8, 200)));
		given(mapper.findLockersByStationIds(any())).willReturn(List.of(new LockerRow(2, "2번 출입구")));
		List<PerformanceSummaryRow> rows = List.of(summaryRow(1, "PF1", "FC001247", "샤롯데씨어터"));
		given(performanceService.findPublicByVenueIds(List.of("FC001247"), TODAY)).willReturn(rows);
		given(assembler.assemble(rows, Lang.JA, TODAY, true))
			.willReturn(List.of(summary("PF1", "FC001247", "샤롯데씨어터")));
		given(translations.lookup(anyCollection()))
			.willReturn(Map.of("샤롯데씨어터", "シャルロッテシアター", "몽촌토성", "夢村土城", "2번 출입구", "2番出口"));

		LocationSurroundingsResponse res = service.getAroundLocation(LAT, LNG, Lang.JA);

		assertThat(res.venues()).extracting(NearbyVenue::name)
			.containsExactly(new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true));
		assertThat(res.stations()).extracting(StationItem::name)
			.containsExactly(new LocalizedText("チャムシル", "잠실", true), new LocalizedText("夢村土城", "몽촌토성", true));
		assertThat(res.lockers()).extracting(LockerItem::location)
			.containsExactly(new LocalizedText("2番出口", "2번 출입구", true));
		// 会場名・駅名・位置の文章は1回でまとめて引く（公演名などはカードの組み立てが引く）
		@SuppressWarnings("unchecked")
		ArgumentCaptor<Collection<String>> originals = ArgumentCaptor.forClass(Collection.class);
		verify(translations).lookup(originals.capture());
		assertThat(originals.getValue()).containsExactlyInAnyOrder("샤롯데씨어터", "몽촌토성", "2번 출입구");
	}

	@Test
	void aroundLocationWithNothingNearbyIsEmpty() {
		// ソウルの外でもエラーにしない（03 の 4.5）
		BigDecimal lat = new BigDecimal("35.000000");
		BigDecimal lng = new BigDecimal("129.000000");
		given(mapper.findPublicVenuesInBounds(any(), any())).willReturn(List.of());
		given(mapper.findStationsInBounds(any())).willReturn(List.of());

		LocationSurroundingsResponse res = service.getAroundLocation(lat, lng, Lang.JA);

		assertThat(res.venues()).isEmpty();
		assertThat(res.stations()).isEmpty();
		assertThat(res.lockers()).isEmpty();
		verify(mapper, never()).findLockersByStationIds(anyCollection());
		verify(translations, never()).lookup(anyCollection());
	}

}
