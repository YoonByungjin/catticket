package com.catticket.performance.dto;

import java.util.List;

/**
 * API-06 の応答（03 の API-06）。最大 20 件。
 */
public record VenueCandidatesResponse(List<VenueCandidate> items) {
}
