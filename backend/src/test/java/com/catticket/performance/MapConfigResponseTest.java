package com.catticket.performance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.catticket.performance.dto.MapConfigResponse;

class MapConfigResponseTest {

	@Test
	void stripsAndTurnsBlankIntoNull() {
		assertThat(MapConfigResponse.of(" test-maps-key\n").apiKey()).isEqualTo("test-maps-key");
		assertThat(MapConfigResponse.of("").apiKey()).isNull();
		assertThat(MapConfigResponse.of("   ").apiKey()).isNull();
		assertThat(MapConfigResponse.of(null).apiKey()).isNull();
	}

	@Test
	void toStringHidesKey() {
		assertThat(MapConfigResponse.of("test-maps-key").toString()).doesNotContain("test-maps-key");
	}

}
