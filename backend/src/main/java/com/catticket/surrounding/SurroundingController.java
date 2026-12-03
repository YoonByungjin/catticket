package com.catticket.surrounding;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.catticket.common.validation.LangQuery;
import com.catticket.common.validation.PathIds;
import com.catticket.surrounding.dto.LocationQuery;
import com.catticket.surrounding.dto.LocationSurroundingsResponse;
import com.catticket.surrounding.dto.VenueSurroundingsResponse;

/**
 * 周辺の API（06 の 4.2）。
 */
@RestController
@RequestMapping("/api")
public class SurroundingController {

	private final SurroundingService surroundingService;

	public SurroundingController(SurroundingService surroundingService) {
		this.surroundingService = surroundingService;
	}

	/** API-04。会場 ID の形が合わなければ Service を呼ばずに 404（06 の 3.3） */
	@GetMapping("/venues/{venueId}/surroundings")
	public VenueSurroundingsResponse venueSurroundings(@PathVariable String venueId, @Valid LangQuery lang) {
		return surroundingService.getVenueSurroundings(PathIds.requireVenueId(venueId), lang.toLang());
	}

	/** API-05: 現在地の周辺 */
	@GetMapping("/surroundings")
	public LocationSurroundingsResponse aroundLocation(@Valid LocationQuery query) {
		return surroundingService.getAroundLocation(query.lat(), query.lng(), query.toLang());
	}

}
