package com.catticket.performance;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.catticket.common.config.CatticketProperties;
import com.catticket.performance.dto.MapConfigResponse;
import com.catticket.performance.dto.MarkersResponse;
import com.catticket.performance.dto.PerformanceFilterQuery;
import com.catticket.performance.dto.VenueCandidatesResponse;
import com.catticket.performance.dto.VenueSearchQuery;

/**
 * 公演・会場の API（06 の 4.1）。
 */
@RestController
@RequestMapping("/api")
public class PerformanceController {

	private final PerformanceService performanceService;

	private final CatticketProperties properties;

	public PerformanceController(PerformanceService performanceService, CatticketProperties properties) {
		this.performanceService = performanceService;
		this.properties = properties;
	}

	/** API-02: 地図の印（条件は API-01 と同じ。ページなし） */
	@GetMapping("/performances/markers")
	public MarkersResponse markers(@Valid PerformanceFilterQuery filter) {
		return performanceService.markers(filter);
	}

	/** API-06: 会場の候補 */
	@GetMapping("/venues")
	public VenueCandidatesResponse venues(@Valid VenueSearchQuery query) {
		return performanceService.findVenueCandidates(query.keyword(), query.toLang());
	}

	/**
	 * API-07: 地図のキー。設定の値を DTO にするだけで業務ロジック・DB がないので Service を通さない
	 * （Issue #48 の M-2。この例外は API-07 だけ。06 の 1.1・4.1）
	 */
	@GetMapping("/map-config")
	public MapConfigResponse mapConfig() {
		CatticketProperties.GoogleMaps googleMaps = properties.googleMaps();
		return MapConfigResponse.of(googleMaps == null ? null : googleMaps.apiKey());
	}

}
