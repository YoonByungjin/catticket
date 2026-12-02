package com.catticket.ranking;

/**
 * 人気急上昇の1行（06 の 4.4）。rise は UP のときだけ 1 以上、ほかは null。
 */
record RisingRow(VisibleTop.Ranked entry, RisingMovement movement, Integer rise) {
}
