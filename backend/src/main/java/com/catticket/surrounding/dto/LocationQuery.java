package com.catticket.surrounding.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import com.catticket.common.code.Lang;
import com.catticket.common.validation.OneOf;

/**
 * API-05（現在地の周辺）のクエリ（03 の API-05）。座標は BigDecimal で受ける（NaN・Infinity は型の変換で TYPE。06 の 3.3）。
 */
public record LocationQuery(
		@NotNull(message = "REQUIRED") @DecimalMin(value = "-90", message = "RANGE")
		@DecimalMax(value = "90", message = "RANGE") BigDecimal lat,
		@NotNull(message = "REQUIRED") @DecimalMin(value = "-180", message = "RANGE")
		@DecimalMax(value = "180", message = "RANGE") BigDecimal lng,
		@OneOf({ "ko", "ja" }) String lang) {

	public Lang toLang() {
		return "ja".equals(lang) ? Lang.JA : Lang.KO;
	}

}
