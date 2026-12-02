package com.catticket.surrounding;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.catticket.common.geo.GeoBounds;
import com.catticket.surrounding.row.LockerRow;
import com.catticket.surrounding.row.StationRow;
import com.catticket.surrounding.row.VenueLocationRow;
import com.catticket.surrounding.row.VenueRow;

/**
 * SurroundingMapper（実際の MySQL のテスト用 DB）。各テストはロールバックされる。
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SurroundingMapperTest {

	@Autowired
	SurroundingMapper mapper;

	@Autowired
	JdbcTemplate jdbc;

	private long station(String code, int line, String nameKo, String nameJa, String lat, String lng) {
		jdbc.update("INSERT INTO station (external_station_code, line, name_ko, name_ja, latitude, longitude)"
				+ " VALUES (?, ?, ?, ?, ?, ?)", code, line, nameKo, nameJa, new BigDecimal(lat), new BigDecimal(lng));
		return jdbc.queryForObject("SELECT id FROM station WHERE external_station_code = ?", Long.class, code);
	}

	private void locker(long stationId, String name, String location) {
		jdbc.update("INSERT INTO coin_locker (station_id, name, location_text) VALUES (?, ?, ?)", stationId, name,
				location);
	}

	@Test
	void findVenueWithAndWithoutLocation() {
		jdbc.update("INSERT INTO venue (kopis_venue_id, name, address, latitude, longitude)"
				+ " VALUES ('FC001247', '샤롯데씨어터', '서울특별시 송파구 올림픽로 240', 37.511044, 127.099164)");
		jdbc.update("INSERT INTO venue (kopis_venue_id, name) VALUES ('FC000009', '좌표 없는 극장')");

		VenueRow v = mapper.findVenue("FC001247").orElseThrow();
		assertThat(v.venueId()).isEqualTo("FC001247");
		assertThat(v.name()).isEqualTo("샤롯데씨어터");
		assertThat(v.address()).isEqualTo("서울특별시 송파구 올림픽로 240");
		assertThat(v.latitude()).isEqualByComparingTo("37.511044");
		assertThat(v.longitude()).isEqualByComparingTo("127.099164");
		assertThat(v.hasLocation()).isTrue();

		VenueRow none = mapper.findVenue("FC000009").orElseThrow();
		assertThat(none.address()).isNull();
		assertThat(none.hasLocation()).isFalse();

		assertThat(mapper.findVenue("NOPE")).isEmpty();
		// 会場 ID は大文字・小文字を区別する（utf8mb4_bin）
		assertThat(mapper.findVenue("fc001247")).isEmpty();
	}

	@Test
	void stationsInBoundsIncludeEdges() {
		long in = station("S1", 2, "잠실", "チャムシル", "37.513300", "127.100100");
		long edge = station("S2", 8, "잠실", null, "37.500000", "127.200000");
		station("S3", 1, "서울", null, "37.553150", "126.972533");

		List<StationRow> rows = mapper.findStationsInBounds(new GeoBounds(new BigDecimal("37.500000"),
				new BigDecimal("37.520000"), new BigDecimal("127.090000"), new BigDecimal("127.200000")));

		assertThat(rows).extracting(StationRow::id).containsExactlyInAnyOrder(in, edge);
		StationRow first = rows.stream().filter(r -> r.id() == in).findFirst().orElseThrow();
		assertThat(first.nameKo()).isEqualTo("잠실");
		assertThat(first.nameJa()).isEqualTo("チャムシル");
		assertThat(first.line()).isEqualTo(2);
		// DECIMAL(9,6) の値がそのまま（scale も 6。StationItem の座標にそのまま使う。M-8）
		assertThat(first.latitude()).isEqualTo(new BigDecimal("37.513300"));
		assertThat(first.longitude()).isEqualTo(new BigDecimal("127.100100"));
	}

	@Test
	void lockersByStationIds() {
		long a = station("S1", 2, "잠실", null, "37.513300", "127.100100");
		long b = station("S2", 8, "잠실", null, "37.514000", "127.103000");
		long c = station("S3", 1, "서울", null, "37.553150", "126.972533");
		locker(a, "잠실A", "1번 출입구 주변");
		locker(b, "잠실B", "10번 출입구");
		locker(c, "서울A", "2번 출입구");

		List<LockerRow> rows = mapper.findLockersByStationIds(List.of(a, b));

		assertThat(rows).containsExactly(new LockerRow(a, "1번 출입구 주변"), new LockerRow(b, "10번 출입구"));
	}

	@Test
	void publicVenuesInBoundsHaveLocationAndPublicPerformances() {
		LocalDate today = LocalDate.of(2026, 11, 30);
		long in = venue("FC000001", "샤롯데씨어터", "37.511044", "127.099164");
		long edge = venue("FC000002", "끝 극장", "37.520000", "127.090000");
		long out = venue("FC000003", "먼 극장", "37.600000", "127.099164");
		long noPublic = venue("FC000004", "끝난 극장", "37.511000", "127.099000");
		long hiddenOnly = venue("FC000005", "숨김 극장", "37.511000", "127.099100");
		jdbc.update("INSERT INTO venue (kopis_venue_id, name) VALUES ('FC000006', '좌표 없는 극장')");
		long noLocation = jdbc.queryForObject("SELECT id FROM venue WHERE kopis_venue_id = 'FC000006'", Long.class);
		performance("PF1", in, today, today, true, false);
		performance("PF2", edge, today.plusDays(180), today.plusDays(200), true, false);
		performance("PF3", out, today, today, true, false);
		performance("PF4", noPublic, today.minusDays(5), today.minusDays(1), true, false);
		performance("PF5", hiddenOnly, today, today, true, true);
		performance("PF6", noLocation, today, today, true, false);
		performance("PF7", noPublic, today.plusDays(181), today.plusDays(200), true, false);
		performance("PF8", noPublic, today, today, false, false);

		List<VenueLocationRow> rows = mapper.findPublicVenuesInBounds(new GeoBounds(new BigDecimal("37.500000"),
				new BigDecimal("37.520000"), new BigDecimal("127.090000"), new BigDecimal("127.200000")), today);

		// 四角の端は含む。公開中の公演（03 の 1.6）がない会場・座標のない会場は出ない
		assertThat(rows).extracting(VenueLocationRow::venueId).containsExactlyInAnyOrder("FC000001", "FC000002");
		VenueLocationRow first = rows.stream().filter(r -> r.venueId().equals("FC000001")).findFirst().orElseThrow();
		assertThat(first.name()).isEqualTo("샤롯데씨어터");
		assertThat(first.latitude()).isEqualTo(new BigDecimal("37.511044"));
		assertThat(first.longitude()).isEqualTo(new BigDecimal("127.099164"));
	}

	private long venue(String kopisId, String name, String lat, String lng) {
		jdbc.update("INSERT INTO venue (kopis_venue_id, name, latitude, longitude) VALUES (?, ?, ?, ?)", kopisId, name,
				new BigDecimal(lat), new BigDecimal(lng));
		return jdbc.queryForObject("SELECT id FROM venue WHERE kopis_venue_id = ?", Long.class, kopisId);
	}

	private void performance(String kopisId, long venueId, LocalDate start, LocalDate end, boolean seoul,
			boolean hidden) {
		jdbc.update("INSERT INTO performance (kopis_performance_id, venue_id, title, start_date, end_date, genre_code,"
				+ " is_seoul, is_hidden, collected_at) VALUES (?, ?, '공연', ?, ?, 'AAAA', ?, ?, '2026-11-30 06:00:00')",
				kopisId, venueId, start, end, seoul, hidden);
	}

}
