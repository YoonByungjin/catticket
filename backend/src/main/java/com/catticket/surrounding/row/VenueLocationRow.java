package com.catticket.surrounding.row;

import java.math.BigDecimal;

/**
 * API-05 の会場（06 の 4.2 の findPublicVenuesInBounds）。座標のある会場だけなので緯度・経度は null にならない。名前は原文。
 */
public record VenueLocationRow(String venueId, String name, BigDecimal latitude, BigDecimal longitude) {
}
