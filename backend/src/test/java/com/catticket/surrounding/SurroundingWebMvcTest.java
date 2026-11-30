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
import java.util.List;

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
import com.catticket.common.error.ApiException;
import com.catticket.common.error.ErrorCode;
import com.catticket.common.security.SecurityConfig;
import com.catticket.surrounding.dto.LockerItem;
import com.catticket.surrounding.dto.StationItem;
import com.catticket.surrounding.dto.VenueInfo;
import com.catticket.surrounding.dto.VenueSurroundingsResponse;

/**
 * API-04（会場の周辺）の Controller（03 の 8.2、06 の 4.2）。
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

}
