package com.catticket.favorite;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FavoriteMapper（実際の MySQL のテスト用 DB）。各テストはロールバックされる。
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FavoriteMapperTest {

	@Autowired
	FavoriteMapper favoriteMapper;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void existsOnlyForTheUserAndPerformance() {
		jdbc.update("INSERT INTO venue (kopis_venue_id, name) VALUES ('FCFV01', '극장')");
		long venueId = id("SELECT id FROM venue WHERE kopis_venue_id = 'FCFV01'");
		long p1 = performance("PFFV01", venueId);
		long p2 = performance("PFFV02", venueId);
		long u1 = user("f1@example.com", "고양이");
		long u2 = user("f2@example.com", "개");
		jdbc.update("INSERT INTO favorite (user_id, performance_id, created_at, updated_at)"
				+ " VALUES (?, ?, '2026-11-29 10:00:00', '2026-11-29 10:00:00')", u1, p1);

		assertThat(favoriteMapper.exists(u1, p1)).isTrue();
		assertThat(favoriteMapper.exists(u1, p2)).isFalse();
		assertThat(favoriteMapper.exists(u2, p1)).isFalse();
	}

	private long id(String sql) {
		return jdbc.queryForObject(sql, Long.class);
	}

	private long performance(String kopisId, long venueId) {
		jdbc.update("INSERT INTO performance (kopis_performance_id, venue_id, title, start_date, end_date, genre_code,"
				+ " is_seoul, collected_at)"
				+ " VALUES (?, ?, '공연', '2026-11-01', '2026-12-31', 'GGGA', TRUE, '2026-11-10 06:00:00')", kopisId,
				venueId);
		return id("SELECT id FROM performance WHERE kopis_performance_id = '" + kopisId + "'");
	}

	private long user(String email, String nickname) {
		jdbc.update("INSERT INTO app_user (email, password_hash, nickname, role, status, created_at, updated_at)"
				+ " VALUES (?, '{bcrypt}x', ?, 'USER', 'ACTIVE', '2026-11-10 10:00:00', '2026-11-10 10:00:00')", email,
				nickname);
		return id("SELECT id FROM app_user WHERE email = '" + email + "'");
	}

}
