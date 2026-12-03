package com.catticket.performance.dto;

import com.catticket.common.display.LocalizedText;

/**
 * API-06 の会場の候補（03 の API-06）。区は原文の名前（決められなかった会場は null）。
 */
public record VenueCandidate(String venueId, LocalizedText name, String district) {
}
