package com.catticket.performance;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.catticket.common.config.CatticketProperties;
import com.catticket.performance.dto.MapConfigResponse;

/**
 * 公演・会場の API（06 の 4.1）。
 */
@RestController
@RequestMapping("/api")
public class PerformanceController {

	private final CatticketProperties properties;

	public PerformanceController(CatticketProperties properties) {
		this.properties = properties;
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
