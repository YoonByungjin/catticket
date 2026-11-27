package com.catticket.performance.row;

/**
 * API-06 の会場の候補の行（06 の 4.1 の findVenueCandidates）。会場名・区は原文。区は決められなければ null。
 */
public record VenueCandidateRow(String venueId, String name, String district) {
}
