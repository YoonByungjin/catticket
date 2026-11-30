package com.catticket.performance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.catticket.common.code.Lang;
import com.catticket.common.display.LocalizedText;
import com.catticket.common.display.PerformanceStatus;
import com.catticket.common.time.DateTimes;
import com.catticket.performance.dto.MarkerItem;
import com.catticket.performance.dto.MarkersResponse;
import com.catticket.performance.dto.PerformanceFilterQuery;
import com.catticket.performance.dto.VenueCandidate;
import com.catticket.performance.dto.VenueCandidatesResponse;
import com.catticket.performance.row.MarkerRow;
import com.catticket.performance.row.PerformanceCondition;
import com.catticket.performance.row.VenueCandidateRow;
import com.catticket.translation.TranslationLookupService;

/**
 * PerformanceService（Mapper・翻訳をモックにする）。API-02・06。
 */
class PerformanceServiceTest {

	// 2026-11-30 00:30 のソウル（UTC では前日）。「今日」は Asia/Seoul で決まること
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T15:30:00Z"), DateTimes.SEOUL);

	private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);

	private PerformanceMapper mapper;

	private TranslationLookupService translations;

	private PerformanceService service;

	@BeforeEach
	void setUp() {
		mapper = mock(PerformanceMapper.class);
		translations = mock(TranslationLookupService.class);
		service = new PerformanceService(mapper, translations, CLOCK);
	}

	private static PerformanceFilterQuery filter(String lang, List<String> status, String keyword) {
		return new PerformanceFilterQuery(lang, null, null, null, null, null, null, null, null, null, status, keyword);
	}

	private static final MarkerRow CHARLOTTE = new MarkerRow("FC001247", "샤롯데씨어터", new BigDecimal("37.511044"),
			new BigDecimal("127.099164"), 2);

	private static final MarkerRow DAEHAKRO = new MarkerRow("FC001300", "대학로 극장", new BigDecimal("37.582000"),
			new BigDecimal("127.002000"), 1);

	@Test
	void markersInKoreanDoNotLookUpTranslations() {
		given(mapper.findMarkers(any())).willReturn(List.of(CHARLOTTE, DAEHAKRO));

		MarkersResponse res = service.markers(filter(null, List.of("ongoing"), " 유령 "));

		assertThat(res.markers()).containsExactly(
				new MarkerItem("FC001247", new LocalizedText("샤롯데씨어터", "샤롯데씨어터", false), new BigDecimal("37.511044"),
						new BigDecimal("127.099164"), 2),
				new MarkerItem("FC001300", new LocalizedText("대학로 극장", "대학로 극장", false), new BigDecimal("37.582000"),
						new BigDecimal("127.002000"), 1));
		verify(translations, never()).lookup(anyCollection());

		ArgumentCaptor<PerformanceCondition> c = ArgumentCaptor.forClass(PerformanceCondition.class);
		verify(mapper).findMarkers(c.capture());
		assertThat(c.getValue().today()).isEqualTo(TODAY);
		assertThat(c.getValue().statuses()).containsExactly(PerformanceStatus.ONGOING);
		assertThat(c.getValue().keywordLike()).isEqualTo("%유령%");
		assertThat(c.getValue().lang()).isEqualTo(Lang.KO);
	}

	@Test
	void markersInJapaneseLookUpVenueNamesOnce() {
		given(mapper.findMarkers(any())).willReturn(List.of(CHARLOTTE, DAEHAKRO));
		given(translations.lookup(anyCollection())).willReturn(Map.of("샤롯데씨어터", "シャルロッテシアター"));

		MarkersResponse res = service.markers(filter("ja", null, null));

		assertThat(res.markers()).extracting(MarkerItem::name)
			.containsExactly(new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true),
					// 翻訳がない会場は原文（translated = false）
					new LocalizedText("대학로 극장", "대학로 극장", false));
		@SuppressWarnings("unchecked")
		ArgumentCaptor<java.util.Collection<String>> originals = ArgumentCaptor.forClass(java.util.Collection.class);
		verify(translations).lookup(originals.capture());
		assertThat(originals.getValue()).containsExactly("샤롯데씨어터", "대학로 극장");
	}

	@Test
	void noMarkersDoNotLookUp() {
		given(mapper.findMarkers(any())).willReturn(List.of());

		assertThat(service.markers(filter("ja", null, null)).markers()).isEmpty();
		verify(translations, never()).lookup(anyCollection());
	}

	@Test
	void venueCandidatesEscapeKeywordAndUseToday() {
		given(mapper.findVenueCandidates("%100\\%%", Lang.KO, TODAY))
			.willReturn(List.of(new VenueCandidateRow("FC1", "100% 홀", "종로구"), new VenueCandidateRow("FC2", "100% 극장", null)));

		VenueCandidatesResponse res = service.findVenueCandidates("100%", Lang.KO);

		assertThat(res.items()).containsExactly(
				new VenueCandidate("FC1", new LocalizedText("100% 홀", "100% 홀", false), "종로구"),
				new VenueCandidate("FC2", new LocalizedText("100% 극장", "100% 극장", false), null));
		verify(translations, never()).lookup(anyCollection());
	}

	@Test
	void venueCandidatesInJapaneseLookUpNamesOnce() {
		given(mapper.findVenueCandidates("%シアター%", Lang.JA, TODAY))
			.willReturn(List.of(new VenueCandidateRow("FC001247", "샤롯데씨어터", "송파구")));
		given(translations.lookup(List.of("샤롯데씨어터"))).willReturn(Map.of("샤롯데씨어터", "シャルロッテシアター"));

		VenueCandidatesResponse res = service.findVenueCandidates("シアター", Lang.JA);

		assertThat(res.items()).containsExactly(
				new VenueCandidate("FC001247", new LocalizedText("シャルロッテシアター", "샤롯데씨어터", true), "송파구"));
		verify(translations).lookup(List.of("샤롯데씨어터"));
	}

	@Test
	void noVenueCandidatesDoNotLookUp() {
		given(mapper.findVenueCandidates("%없음%", Lang.JA, TODAY)).willReturn(List.of());

		assertThat(service.findVenueCandidates("없음", Lang.JA).items()).isEmpty();
		verify(translations, never()).lookup(anyCollection());
	}

}
