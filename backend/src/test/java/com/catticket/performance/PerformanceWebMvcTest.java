package com.catticket.performance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import com.catticket.auth.AuthSessionService;
import com.catticket.common.code.Lang;
import com.catticket.common.config.CatticketProperties;
import com.catticket.common.config.JacksonConfig;
import com.catticket.common.display.LocalizedText;
import com.catticket.common.security.SecurityConfig;
import com.catticket.performance.dto.MarkerItem;
import com.catticket.performance.dto.MarkersResponse;
import com.catticket.performance.dto.PerformanceFilterQuery;
import com.catticket.performance.dto.VenueCandidate;
import com.catticket.performance.dto.VenueCandidatesResponse;

/**
 * API-02（地図の印）・API-06（会場の候補）の Controller（03 の 8.1、06 の 4.1）。
 */
@WebMvcTest(controllers = PerformanceController.class)
@Import({ SecurityConfig.class, JacksonConfig.class, PerformanceWebMvcTest.Config.class })
class PerformanceWebMvcTest {

	// @WebMvcTest では @ConfigurationPropertiesScan の Bean が作られない（PerformanceController の依存）
	@TestConfiguration
	@EnableConfigurationProperties(CatticketProperties.class)
	static class Config {

	}

	@Autowired
	MockMvc mvc;

	@MockitoBean
	PerformanceService performanceService;

	@MockitoBean
	AuthSessionService authSessionService;

	private static final MarkersResponse MARKERS = new MarkersResponse(List.of(new MarkerItem("FC001247",
			new LocalizedText("샤롯데씨어터", "샤롯데씨어터", false), new BigDecimal("37.511044"), new BigDecimal("127.099164"), 2)));

	@Test
	void markersReturnsJsonWithoutLogin() throws Exception {
		given(performanceService.markers(any())).willReturn(MARKERS);

		mvc.perform(get("/api/performances/markers").param("lang", "ja")
			.param("from", "2026-11-01")
			.param("to", "2026-11-30")
			.param("district", "송파구", "송파구")
			.param("genre", "GGGA")
			.param("status", "ongoing")
			.param("keyword", " 유령 "))
			.andExpect(status().isOk())
			.andExpect(content().json("""
					{ "markers": [ { "venueId": "FC001247",
					  "name": { "value": "샤롯데씨어터", "original": "샤롯데씨어터", "translated": false },
					  "latitude": 37.511044, "longitude": 127.099164, "performanceCount": 2 } ] }
					""", JsonCompareMode.STRICT));

		ArgumentCaptor<PerformanceFilterQuery> q = ArgumentCaptor.forClass(PerformanceFilterQuery.class);
		verify(performanceService).markers(q.capture());
		assertThat(q.getValue().toLang()).isEqualTo(Lang.JA);
		assertThat(q.getValue().from()).isEqualTo(LocalDate.of(2026, 11, 1));
		assertThat(q.getValue().to()).isEqualTo(LocalDate.of(2026, 11, 30));
		assertThat(q.getValue().district()).containsExactly("송파구");
		assertThat(q.getValue().genre()).containsExactly("GGGA");
		assertThat(q.getValue().status()).containsExactly("ongoing");
		assertThat(q.getValue().keyword()).isEqualTo("유령");
	}

	@Test
	void markersWithBoundsAndNoCondition() throws Exception {
		given(performanceService.markers(any())).willReturn(new MarkersResponse(List.of()));

		mvc.perform(get("/api/performances/markers"))
			.andExpect(status().isOk())
			.andExpect(content().json("{\"markers\":[]}", JsonCompareMode.STRICT));
		mvc.perform(get("/api/performances/markers").param("swLat", "37.5")
			.param("swLng", "126.9")
			.param("neLat", "37.6")
			.param("neLng", "127.1")).andExpect(status().isOk());
	}

	@Test
	void markersAggregateFieldAndCombinationErrors() throws Exception {
		// 項目の誤りと組み合わせの誤りが1回の応答にまとまる（03 の 7.3）
		mvc.perform(get("/api/performances/markers").param("lang", "en")
			.param("from", "2026-12-01")
			.param("to", "2026-11-01")
			.param("district", "없는구")
			.param("swLat", "37.5")
			.param("genre", "ZZZZ")
			.param("status", "ended")
			.param("keyword", "a".repeat(101)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[*]", Matchers.hasSize(11)))
			.andExpect(jsonPath("$.errors[?(@.field == 'lang')].reason").value("INVALID_VALUE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'to')].reason").value("DATE_ORDER"))
			.andExpect(jsonPath("$.errors[?(@.field == 'district')].reason",
					Matchers.containsInAnyOrder("INVALID_VALUE", "CONFLICT")))
			.andExpect(jsonPath("$.errors[?(@.field == 'swLat')].reason").value("CONFLICT"))
			.andExpect(jsonPath("$.errors[?(@.field == 'swLng')].reason").value("INCOMPLETE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'neLat')].reason").value("INCOMPLETE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'neLng')].reason").value("INCOMPLETE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'genre')].reason").value("INVALID_VALUE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'status')].reason").value("INVALID_VALUE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'keyword')].reason").value("LENGTH"));
		verify(performanceService, never()).markers(any());
	}

	@Test
	void markersRangeAndFormatErrors() throws Exception {
		mvc.perform(get("/api/performances/markers").param("swLat", "37.6")
			.param("swLng", "-181")
			.param("neLat", "37.5")
			.param("neLng", "127.1")
			.param("venueId", "FC-1"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[?(@.field == 'swLng')].reason").value("RANGE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'neLat')].reason").value("RANGE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'venueId')].reason",
					Matchers.containsInAnyOrder("FORMAT", "CONFLICT")));
	}

	@Test
	void markersTypeErrors() throws Exception {
		mvc.perform(get("/api/performances/markers").param("from", "2026/11/01"))
			.andExpect(status().isBadRequest())
			.andExpect(content().json("{\"code\":\"VALIDATION_FAILED\",\"errors\":[{\"field\":\"from\",\"reason\":\"TYPE\"}]}"));
		mvc.perform(get("/api/performances/markers").param("swLat", "NaN"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("swLat"))
			.andExpect(jsonPath("$.errors[0].reason").value("TYPE"));
	}

	@Test
	void markersAreJsonEvenWhenXmlIsAccepted() throws Exception {
		given(performanceService.markers(any())).willReturn(MARKERS);

		mvc.perform(get("/api/performances/markers").accept(MediaType.APPLICATION_XML))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
	}

	@Test
	void venuesReturnsCandidates() throws Exception {
		given(performanceService.findVenueCandidates("샤롯데", Lang.JA))
			.willReturn(new VenueCandidatesResponse(List.of(new VenueCandidate("FC001247",
					new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true), "송파구"),
					new VenueCandidate("FC000009", new LocalizedText("샤롯데홀", "샤롯데홀", false), null))));

		mvc.perform(get("/api/venues").param("keyword", "  샤롯데 ").param("lang", "ja"))
			.andExpect(status().isOk())
			.andExpect(content().json("""
					{ "items": [
					  { "venueId": "FC001247", "name": { "value": "シャルロッテシアター", "original": "샤롯데씨어터", "translated": true }, "district": "송파구" },
					  { "venueId": "FC000009", "name": { "value": "샤롯데홀", "original": "샤롯데홀", "translated": false }, "district": null } ] }
					""", JsonCompareMode.STRICT));
	}

	@Test
	void venuesKeywordErrors() throws Exception {
		mvc.perform(get("/api/venues"))
			.andExpect(status().isBadRequest())
			.andExpect(content().json("{\"code\":\"VALIDATION_FAILED\",\"errors\":[{\"field\":\"keyword\",\"reason\":\"REQUIRED\"}]}"));
		mvc.perform(get("/api/venues").param("keyword", "   "))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].reason").value("REQUIRED"));
		mvc.perform(get("/api/venues").param("keyword", "가".repeat(51)).param("lang", "zh"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*]", Matchers.hasSize(2)))
			.andExpect(jsonPath("$.errors[?(@.field == 'keyword')].reason").value("LENGTH"))
			.andExpect(jsonPath("$.errors[?(@.field == 'lang')].reason").value("INVALID_VALUE"));
		mvc.perform(get("/api/venues").param("keyword", "a\u0007b"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].reason").value("FORMAT"));
		verify(performanceService, never()).findVenueCandidates(anyString(), any());
	}

}
