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
import java.time.OffsetDateTime;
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
import com.catticket.common.code.PeriodType;
import com.catticket.common.config.CatticketProperties;
import com.catticket.common.config.JacksonConfig;
import com.catticket.common.display.LocalizedText;
import com.catticket.common.display.PageResponse;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.display.PerformanceSummary;
import com.catticket.common.display.Period;
import com.catticket.common.display.Rating;
import com.catticket.common.display.ReviewItem;
import com.catticket.common.display.VenueRef;
import com.catticket.common.error.ApiException;
import com.catticket.common.error.ErrorCode;
import com.catticket.common.security.Role;
import com.catticket.common.security.SecurityConfig;
import com.catticket.common.security.SessionUser;
import com.catticket.common.security.TestAuth;
import com.catticket.common.validation.PageQuery;
import com.catticket.performance.dto.MarkerItem;
import com.catticket.performance.dto.MarkersResponse;
import com.catticket.performance.dto.PerformanceDetailResponse;
import com.catticket.performance.dto.PerformanceDetailResponse.BookingSiteItem;
import com.catticket.performance.dto.PerformanceDetailResponse.VenueDetail;
import com.catticket.performance.dto.PerformanceDetailResponse.Viewer;
import com.catticket.performance.dto.PerformanceFilterQuery;
import com.catticket.performance.dto.VenueCandidate;
import com.catticket.performance.dto.VenueCandidatesResponse;
import com.catticket.ranking.dto.RankingBadge;

/**
 * API-01（公演の検索）・API-02（地図の印）・API-03（公演詳細）・API-06（会場の候補）の Controller（03 の 8.1、06 の 4.1）。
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

	// ---- API-01（公演の検索） ----

	private static PerformanceSummary card(String performanceId, Rating rating) {
		return new PerformanceSummary(performanceId, new LocalizedText("オペラ座の怪人", "오페라의 유령", true),
				new VenueRef("FC001247", new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true)),
				LocalDate.of(2026, 9, 1), LocalDate.of(2027, 2, 28), "GGGA", PerformanceStatus.ONGOING,
				"http://www.kopis.or.kr/upload/pfmPoster/PF_PF270001.gif", false, rating);
	}

	@Test
	void searchReturnsPageOfCardsWithRating() throws Exception {
		given(performanceService.search(any(), any())).willReturn(new PageResponse<>(
				List.of(card("PF270001", new Rating(new BigDecimal("4.3"), 12)), card("PF270002", new Rating(null, 0))),
				1, 20, 22, 2));

		mvc.perform(get("/api/performances").param("lang", "ja")
			.param("page", "1")
			.param("venueId", "FC001247")
			.param("genre", "GGGA", "AAAA")
			.param("status", "ongoing", "upcoming")
			.param("keyword", " 유령 "))
			.andExpect(status().isOk())
			.andExpect(content().json("""
					{ "items": [
					  { "performanceId": "PF270001",
					    "title": { "value": "オペラ座の怪人", "original": "오페라의 유령", "translated": true },
					    "venue": { "venueId": "FC001247", "name": { "value": "シャルロッテシアター", "original": "샤롯데씨어터", "translated": true } },
					    "startDate": "2026-09-01", "endDate": "2027-02-28", "genre": "GGGA", "status": "ONGOING",
					    "posterUrl": "http://www.kopis.or.kr/upload/pfmPoster/PF_PF270001.gif", "hasAward": false,
					    "rating": { "average": 4.3, "count": 12 } },
					  { "performanceId": "PF270002",
					    "title": { "value": "オペラ座の怪人", "original": "오페라의 유령", "translated": true },
					    "venue": { "venueId": "FC001247", "name": { "value": "シャルロッテシアター", "original": "샤롯데씨어터", "translated": true } },
					    "startDate": "2026-09-01", "endDate": "2027-02-28", "genre": "GGGA", "status": "ONGOING",
					    "posterUrl": "http://www.kopis.or.kr/upload/pfmPoster/PF_PF270001.gif", "hasAward": false,
					    "rating": { "average": null, "count": 0 } } ],
					  "page": 1, "size": 20, "totalElements": 22, "totalPages": 2 }
					""", JsonCompareMode.STRICT));

		ArgumentCaptor<PerformanceFilterQuery> q = ArgumentCaptor.forClass(PerformanceFilterQuery.class);
		ArgumentCaptor<PageQuery> pageQuery = ArgumentCaptor.forClass(PageQuery.class);
		verify(performanceService).search(q.capture(), pageQuery.capture());
		assertThat(q.getValue().toLang()).isEqualTo(Lang.JA);
		assertThat(q.getValue().venueId()).isEqualTo("FC001247");
		assertThat(q.getValue().genre()).containsExactly("GGGA", "AAAA");
		assertThat(q.getValue().status()).containsExactly("ongoing", "upcoming");
		assertThat(q.getValue().keyword()).isEqualTo("유령");
		// size の既定は 20（03 の 7.1）
		assertThat(pageQuery.getValue().page()).isEqualTo(1);
		assertThat(pageQuery.getValue().size()).isEqualTo(20);
	}

	@Test
	void searchAggregatesFilterAndPageErrors() throws Exception {
		// 2つのクエリの record（検索の条件・ページ）の誤りが1回の応答にまとまる（06 の 3.3）
		mvc.perform(get("/api/performances").param("page", "10001")
			.param("size", "0")
			.param("district", "종로구")
			.param("venueId", "FC001247")
			.param("lang", "en"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[*]", Matchers.hasSize(5)))
			.andExpect(jsonPath("$.errors[?(@.field == 'page')].reason").value("RANGE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'size')].reason").value("RANGE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'district')].reason").value("CONFLICT"))
			.andExpect(jsonPath("$.errors[?(@.field == 'venueId')].reason").value("CONFLICT"))
			.andExpect(jsonPath("$.errors[?(@.field == 'lang')].reason").value("INVALID_VALUE"));
		mvc.perform(get("/api/performances").param("size", "101").param("from", "2026-12-01").param("to", "2026-11-01"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*]", Matchers.hasSize(2)))
			.andExpect(jsonPath("$.errors[?(@.field == 'size')].reason").value("RANGE"))
			.andExpect(jsonPath("$.errors[?(@.field == 'to')].reason").value("DATE_ORDER"));
		verify(performanceService, never()).search(any(), any());
	}

	@Test
	void searchTypeErrorIsReturnedAlone() throws Exception {
		mvc.perform(get("/api/performances").param("page", "abc"))
			.andExpect(status().isBadRequest())
			.andExpect(content().json("{\"code\":\"VALIDATION_FAILED\",\"errors\":[{\"field\":\"page\",\"reason\":\"TYPE\"}]}"));
		verify(performanceService, never()).search(any(), any());
	}

	@Test
	void searchIsJsonEvenWhenXmlIsAccepted() throws Exception {
		given(performanceService.search(any(), any())).willReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

		mvc.perform(get("/api/performances").accept(MediaType.APPLICATION_XML))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(content().json("{\"items\":[],\"page\":0,\"size\":20,\"totalElements\":0,\"totalPages\":0}",
					JsonCompareMode.STRICT));
	}

	// ---- API-03（公演詳細） ----

	private static PerformanceDetailResponse detail(Viewer viewer) {
		LocalizedText phantom = new LocalizedText("오페라의 유령", "오페라의 유령", false);
		return new PerformanceDetailResponse("PF270001", phantom, PerformanceStatus.ONGOING, LocalDate.of(2026, 9, 1),
				LocalDate.of(2027, 2, 28), "GGGA",
				new VenueDetail("FC001247", new LocalizedText("샤롯데씨어터", "샤롯데씨어터", false),
						new LocalizedText("서울특별시 송파구 올림픽로 240", "서울특별시 송파구 올림픽로 240", false), true),
				new LocalizedText("조승우, 최재림", "조승우, 최재림", false),
				new LocalizedText("VIP석 190,000원", "VIP석 190,000원", false), null,
				new LocalizedText("2시간 30분", "2시간 30분", false), null, null, false, true,
				List.of(new BookingSiteItem(new LocalizedText("인터파크", "인터파크", false), "https://tickets.interpark.com/"),
						new BookingSiteItem(null, "https://ticket.example.com/")),
				new Rating(null, 0), true,
				List.of(new RankingBadge(PeriodType.WEEKLY, "ALL", 3,
						new Period(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1)))),
				viewer);
	}

	@Test
	void detailReturnsJsonWithoutLogin() throws Exception {
		given(performanceService.getDetail("PF270001", Lang.KO, null)).willReturn(detail(null));

		// 03 の API-03 の例と同じ形（viewer は未ログインなので null）
		mvc.perform(get("/api/performances/PF270001"))
			.andExpect(status().isOk())
			.andExpect(content().json("""
					{
					  "performanceId": "PF270001",
					  "title": { "value": "오페라의 유령", "original": "오페라의 유령", "translated": false },
					  "status": "ONGOING", "startDate": "2026-09-01", "endDate": "2027-02-28", "genre": "GGGA",
					  "venue": { "venueId": "FC001247", "name": { "value": "샤롯데씨어터", "original": "샤롯데씨어터", "translated": false }, "address": { "value": "서울특별시 송파구 올림픽로 240", "original": "서울특별시 송파구 올림픽로 240", "translated": false }, "hasLocation": true },
					  "cast": { "value": "조승우, 최재림", "original": "조승우, 최재림", "translated": false },
					  "ticketPrice": { "value": "VIP석 190,000원", "original": "VIP석 190,000원", "translated": false },
					  "schedule": null, "runtime": { "value": "2시간 30분", "original": "2시간 30분", "translated": false }, "ageLimit": null,
					  "posterUrl": null, "isOpenRun": false, "hasAward": true,
					  "bookingSites": [ { "name": { "value": "인터파크", "original": "인터파크", "translated": false }, "url": "https://tickets.interpark.com/" }, { "name": null, "url": "https://ticket.example.com/" } ],
					  "rating": { "average": null, "count": 0 },
					  "reviewOpen": true,
					  "rankings": [ { "periodType": "WEEKLY", "genre": "ALL", "rank": 3, "period": { "start": "2026-10-26", "end": "2026-11-01" } } ],
					  "viewer": null
					}
					""", JsonCompareMode.STRICT));
	}

	@Test
	void detailPassesLoggedInUserAndReturnsViewer() throws Exception {
		SessionUser user = new SessionUser(42, Role.USER, "고양이");
		given(performanceService.getDetail("PF270001", Lang.JA, user)).willReturn(detail(new Viewer(true,
				new ReviewItem(5, 4, "좋아요", "고양이", OffsetDateTime.parse("2026-11-05T14:03:00+09:00")))));

		mvc.perform(get("/api/performances/PF270001").param("lang", "ja").with(TestAuth.as(user)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.viewer.isFavorite").value(true))
			.andExpect(jsonPath("$.viewer.myReview.reviewId").value(5))
			.andExpect(jsonPath("$.viewer.myReview.rating").value(4))
			.andExpect(jsonPath("$.viewer.myReview.body").value("좋아요"))
			.andExpect(jsonPath("$.viewer.myReview.nickname").value("고양이"))
			.andExpect(jsonPath("$.viewer.myReview.createdAt").value("2026-11-05T14:03:00+09:00"));
	}

	@Test
	void detailViewerWithoutReviewHasNullMyReview() throws Exception {
		SessionUser user = new SessionUser(42, Role.USER, "고양이");
		given(performanceService.getDetail("PF270001", Lang.KO, user)).willReturn(detail(new Viewer(false, null)));

		mvc.perform(get("/api/performances/PF270001").with(TestAuth.as(user)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.viewer").value(Matchers.aMapWithSize(2)))
			.andExpect(jsonPath("$.viewer.isFavorite").value(false))
			.andExpect(jsonPath("$.viewer.myReview").value(Matchers.nullValue()));
	}

	@Test
	void detailNotFoundIs404() throws Exception {
		given(performanceService.getDetail("PF404", Lang.KO, null))
			.willThrow(new ApiException(ErrorCode.PERFORMANCE_NOT_FOUND));

		mvc.perform(get("/api/performances/PF404"))
			.andExpect(status().isNotFound())
			.andExpect(content().json("{\"code\":\"PERFORMANCE_NOT_FOUND\",\"errors\":[]}"));
	}

	@Test
	void malformedPerformanceIdIs404WithoutCallingService() throws Exception {
		// 英数字以外・21 文字以上は存在しない公演と同じ 404（03 の 7.1、06 の 3.3）
		// 本文も「ない公演」の 404 と同じ形（03 の 7.3 のエラーの形: code・message・空の errors）
		mvc.perform(get("/api/performances/PF-001"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$").value(Matchers.aMapWithSize(3)))
			.andExpect(jsonPath("$.code").value("PERFORMANCE_NOT_FOUND"))
			.andExpect(jsonPath("$.message").value(Matchers.not(Matchers.emptyOrNullString())))
			.andExpect(jsonPath("$.errors").value(Matchers.empty()));
		mvc.perform(get("/api/performances/" + "A".repeat(21)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$").value(Matchers.aMapWithSize(3)))
			.andExpect(jsonPath("$.code").value("PERFORMANCE_NOT_FOUND"))
			.andExpect(jsonPath("$.message").value(Matchers.not(Matchers.emptyOrNullString())))
			.andExpect(jsonPath("$.errors").value(Matchers.empty()));
		verify(performanceService, never()).getDetail(anyString(), any(), any());
	}

	@Test
	void detailInvalidLangIs400() throws Exception {
		mvc.perform(get("/api/performances/PF270001").param("lang", "en"))
			.andExpect(status().isBadRequest())
			.andExpect(content().json("{\"code\":\"VALIDATION_FAILED\",\"errors\":[{\"field\":\"lang\",\"reason\":\"INVALID_VALUE\"}]}"));
		verify(performanceService, never()).getDetail(anyString(), any(), any());
	}

}
