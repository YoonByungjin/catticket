package com.catticket.surrounding;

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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import com.catticket.auth.AuthSessionService;
import com.catticket.common.code.Lang;
import com.catticket.common.config.JacksonConfig;
import com.catticket.common.display.LocalizedText;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.display.PerformanceSummary;
import com.catticket.common.display.Rating;
import com.catticket.common.display.VenueRef;
import com.catticket.common.error.ApiException;
import com.catticket.common.error.ErrorCode;
import com.catticket.common.security.SecurityConfig;
import com.catticket.surrounding.dto.LocationSurroundingsResponse;
import com.catticket.surrounding.dto.LockerItem;
import com.catticket.surrounding.dto.NearbyVenue;
import com.catticket.surrounding.dto.StationItem;
import com.catticket.surrounding.dto.VenueInfo;
import com.catticket.surrounding.dto.VenueSurroundingsResponse;

/**
 * API-04（会場の周辺）・API-05（現在地の周辺）の Controller（03 の 8.2、06 の 4.2）。
 */
@WebMvcTest(controllers = SurroundingController.class)
@Import({ SecurityConfig.class, JacksonConfig.class })
class SurroundingWebMvcTest {

	@Autowired
	MockMvc mvc;

	@MockitoBean
	SurroundingService surroundingService;

	@MockitoBean
	AuthSessionService authSessionService;

	private static LocalizedText ko(String s) {
		return new LocalizedText(s, s, false);
	}

	@Test
	void returnsSurroundingsWithoutLogin() throws Exception {
		given(surroundingService.getVenueSurroundings("FC001247", Lang.JA)).willReturn(new VenueSurroundingsResponse(
				new VenueInfo("FC001247", new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true), null,
						new BigDecimal("37.511044"), new BigDecimal("127.099164")),
				true, List.of(new StationItem(new LocalizedText("チャムシル", "잠실", true), 2, 120,
						new BigDecimal("37.513300"), new BigDecimal("127.100100"))),
				List.of(new LockerItem(new LocalizedText("チャムシル", "잠실", true), 2, ko("1번 출입구 주변"), 120))));

		mvc.perform(get("/api/venues/FC001247/surroundings").param("lang", "ja"))
			.andExpect(status().isOk())
			.andExpect(content().json("""
					{ "venue": { "venueId": "FC001247",
					    "name": { "value": "シャルロッテシアター", "original": "샤롯데씨어터", "translated": true },
					    "address": null, "latitude": 37.511044, "longitude": 127.099164 },
					  "hasLocation": true,
					  "stations": [ { "name": { "value": "チャムシル", "original": "잠실", "translated": true }, "line": 2, "distanceMeters": 120,
					    "latitude": 37.513300, "longitude": 127.100100 } ],
					  "lockers": [ { "stationName": { "value": "チャムシル", "original": "잠실", "translated": true }, "line": 2,
					    "location": { "value": "1번 출입구 주변", "original": "1번 출입구 주변", "translated": false }, "distanceMeters": 120 } ] }
					""", JsonCompareMode.STRICT));
	}

	@Test
	void venueWithoutLocationHasEmptyArraysAndNullCoordinates() throws Exception {
		given(surroundingService.getVenueSurroundings("FC000009", Lang.KO)).willReturn(new VenueSurroundingsResponse(
				new VenueInfo("FC000009", ko("좌표 없는 극장"), null, null, null), false, List.of(), List.of()));

		mvc.perform(get("/api/venues/FC000009/surroundings"))
			.andExpect(status().isOk())
			.andExpect(content().json("""
					{ "venue": { "venueId": "FC000009", "name": { "value": "좌표 없는 극장", "original": "좌표 없는 극장", "translated": false },
					    "address": null, "latitude": null, "longitude": null },
					  "hasLocation": false, "stations": [], "lockers": [] }
					""", JsonCompareMode.STRICT));
	}

	@Test
	void missingVenueIs404() throws Exception {
		given(surroundingService.getVenueSurroundings("NOPE", Lang.KO))
			.willThrow(new ApiException(ErrorCode.VENUE_NOT_FOUND));

		mvc.perform(get("/api/venues/NOPE/surroundings"))
			.andExpect(status().isNotFound())
			.andExpect(content().json("{\"code\":\"VENUE_NOT_FOUND\",\"errors\":[]}"));
	}

	@Test
	void malformedVenueIdIs404WithoutCallingService() throws Exception {
		// 英数字以外・21 文字以上は存在しない会場と同じ 404（03 の 7.1、06 の 3.3）
		mvc.perform(get("/api/venues/FC-001/surroundings"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("VENUE_NOT_FOUND"));
		mvc.perform(get("/api/venues/" + "A".repeat(21) + "/surroundings"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("VENUE_NOT_FOUND"));
		verify(surroundingService, never()).getVenueSurroundings(anyString(), any());
	}

	@Test
	void invalidLangIs400() throws Exception {
		mvc.perform(get("/api/venues/FC001247/surroundings").param("lang", "en"))
			.andExpect(status().isBadRequest())
			.andExpect(content().json("{\"code\":\"VALIDATION_FAILED\",\"errors\":[{\"field\":\"lang\",\"reason\":\"INVALID_VALUE\"}]}"));
		verify(surroundingService, never()).getVenueSurroundings(anyString(), any());
	}

	@Test
	void jsonEvenWhenXmlIsAccepted() throws Exception {
		given(surroundingService.getVenueSurroundings("FC000009", Lang.KO)).willReturn(new VenueSurroundingsResponse(
				new VenueInfo("FC000009", ko("극장"), null, null, null), false, List.of(), List.of()));

		mvc.perform(get("/api/venues/FC000009/surroundings").accept(MediaType.APPLICATION_XML))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
	}

	// ---- API-05（現在地の周辺） ----

	@Test
	void aroundLocationReturnsJsonWithoutLogin() throws Exception {
		PerformanceSummary card = new PerformanceSummary("PF270001", ko("오페라의 유령"),
				new VenueRef("FC001247", ko("샤롯데씨어터")), LocalDate.of(2026, 9, 1), LocalDate.of(2027, 2, 28), "GGGA",
				PerformanceStatus.ONGOING, null, true, new Rating(new BigDecimal("4.3"), 12));
		given(surroundingService.getAroundLocation(new BigDecimal("37.5133"), new BigDecimal("127.1001"), Lang.KO))
			.willReturn(new LocationSurroundingsResponse(
					List.of(new NearbyVenue("FC001247", ko("샤롯데씨어터"), new BigDecimal("37.511044"),
							new BigDecimal("127.099164"), 260, List.of(card))),
					List.of(new StationItem(ko("잠실"), 2, 0, new BigDecimal("37.513300"), new BigDecimal("127.100100"))),
					List.of(new LockerItem(ko("잠실"), 2, ko("1번 출입구 주변"), 0))));

		mvc.perform(get("/api/surroundings").param("lat", "37.5133").param("lng", "127.1001"))
			.andExpect(status().isOk())
			.andExpect(content().json("""
					{ "venues": [ { "venueId": "FC001247",
					    "name": { "value": "샤롯데씨어터", "original": "샤롯데씨어터", "translated": false },
					    "latitude": 37.511044, "longitude": 127.099164, "distanceMeters": 260,
					    "performances": [ { "performanceId": "PF270001",
					      "title": { "value": "오페라의 유령", "original": "오페라의 유령", "translated": false },
					      "venue": { "venueId": "FC001247", "name": { "value": "샤롯데씨어터", "original": "샤롯데씨어터", "translated": false } },
					      "startDate": "2026-09-01", "endDate": "2027-02-28", "genre": "GGGA", "status": "ONGOING",
					      "posterUrl": null, "hasAward": true, "rating": { "average": 4.3, "count": 12 } } ] } ],
					  "stations": [ { "name": { "value": "잠실", "original": "잠실", "translated": false }, "line": 2, "distanceMeters": 0,
					    "latitude": 37.513300, "longitude": 127.100100 } ],
					  "lockers": [ { "stationName": { "value": "잠실", "original": "잠실", "translated": false }, "line": 2,
					    "location": { "value": "1번 출입구 주변", "original": "1번 출입구 주변", "translated": false }, "distanceMeters": 0 } ] }
					""", JsonCompareMode.STRICT));
	}

	@Test
	void aroundLocationPassesLangAndReturnsEmptyArrays() throws Exception {
		given(surroundingService.getAroundLocation(new BigDecimal("35.1"), new BigDecimal("129.0"), Lang.JA))
			.willReturn(new LocationSurroundingsResponse(List.of(), List.of(), List.of()));

		// ソウルの外でもエラーにしない（03 の 4.5）
		mvc.perform(get("/api/surroundings").param("lat", "35.1").param("lng", "129.0").param("lang", "ja"))
			.andExpect(status().isOk())
			.andExpect(content().json("{\"venues\":[],\"stations\":[],\"lockers\":[]}", JsonCompareMode.STRICT));
	}

	@Test
	void aroundLocationRequiresCoordinates() throws Exception {
		mvc.perform(get("/api/surroundings"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[*]", Matchers.hasSize(2)))
			.andExpect(jsonPath("$.errors[?(@.field == 'lat')].reason").value("REQUIRED"))
			.andExpect(jsonPath("$.errors[?(@.field == 'lng')].reason").value("REQUIRED"));
		verify(surroundingService, never()).getAroundLocation(any(), any(), any());
	}

	@Test
	void aroundLocationRangeAndLangErrors() throws Exception {
		mvc.perform(get("/api/surroundings").param("lat", "90.000001").param("lng", "-180.1").param("lang", "en"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*]", Matchers.hasSize(3)))
			.andExpect(jsonPath("$.errors[?(@.field == 'lat')].reason").value("RANGE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'lng')].reason").value("RANGE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'lang')].reason").value("INVALID_VALUE"));
		// 端の値は通る
		given(surroundingService.getAroundLocation(any(), any(), any()))
			.willReturn(new LocationSurroundingsResponse(List.of(), List.of(), List.of()));
		mvc.perform(get("/api/surroundings").param("lat", "-90").param("lng", "180")).andExpect(status().isOk());
	}

	@Test
	void aroundLocationTypeError() throws Exception {
		mvc.perform(get("/api/surroundings").param("lat", "abc").param("lng", "127.0"))
			.andExpect(status().isBadRequest())
			.andExpect(content().json("{\"code\":\"VALIDATION_FAILED\",\"errors\":[{\"field\":\"lat\",\"reason\":\"TYPE\"}]}"));
		mvc.perform(get("/api/surroundings").param("lat", "37.5").param("lng", "Infinity"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("lng"))
			.andExpect(jsonPath("$.errors[0].reason").value("TYPE"));
		verify(surroundingService, never()).getAroundLocation(any(), any(), any());
	}

}
