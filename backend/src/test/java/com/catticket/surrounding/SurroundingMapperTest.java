package com.catticket.surrounding;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.catticket.common.geo.GeoBounds;
import com.catticket.surrounding.row.LockerRow;
import com.catticket.surrounding.row.StationRow;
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

}
