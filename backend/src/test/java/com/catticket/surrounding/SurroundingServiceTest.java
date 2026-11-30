package com.catticket.surrounding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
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
import com.catticket.surrounding.dto.LockerItem;
import com.catticket.surrounding.dto.StationItem;
import com.catticket.surrounding.dto.VenueSurroundingsResponse;
import com.catticket.surrounding.row.LockerRow;
import com.catticket.surrounding.row.StationRow;
import com.catticket.surrounding.row.VenueRow;
import com.catticket.translation.TranslationLookupService;

/**
 * SurroundingService（Mapper・翻訳をモックにする）。API-04。
 */
class SurroundingServiceTest {

	private static final BigDecimal LAT = new BigDecimal("37.511044");

	private static final BigDecimal LNG = new BigDecimal("127.099164");

	private static final VenueRow VENUE = new VenueRow("FC001247", "샤롯데씨어터", "서울특별시 송파구 올림픽로 240", LAT, LNG);

	private SurroundingMapper mapper;

	private TranslationLookupService translations;

	private SurroundingService service;

	@BeforeEach
	void setUp() {
		mapper = mock(SurroundingMapper.class);
		translations = mock(TranslationLookupService.class);
		service = new SurroundingService(mapper, translations);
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

}
