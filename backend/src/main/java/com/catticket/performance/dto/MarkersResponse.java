package com.catticket.performance.dto;

import java.util.List;

/**
 * API-02 の応答（03 の API-02）。並び順は会場 ID の順。
 */
public record MarkersResponse(List<MarkerItem> markers) {
}
