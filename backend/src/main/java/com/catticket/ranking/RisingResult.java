package com.catticket.ranking;

import java.util.List;

/**
 * RisingCalculator の結果（06 の 4.4）。rows は応答の items の順。
 */
record RisingResult(RisingAvailability availability, List<RisingRow> rows) {
}
