package com.catticket.favorite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

/**
 * FavoriteService.isFavorite（06 の 4.7。API-03 の viewer.isFavorite）。
 */
class FavoriteServiceTest {

	private final FavoriteMapper favoriteMapper = mock(FavoriteMapper.class);

	private final FavoriteService service = new FavoriteService(favoriteMapper);

	@Test
	void isFavoriteAsksMapperWithUserAndInternalPerformanceId() {
		when(favoriteMapper.exists(42, 7)).thenReturn(true);

		assertThat(service.isFavorite(42, 7)).isTrue();
		assertThat(service.isFavorite(42, 8)).isFalse();
	}

}
