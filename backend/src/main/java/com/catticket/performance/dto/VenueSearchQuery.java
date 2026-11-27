package com.catticket.performance.dto;

import jakarta.validation.constraints.NotNull;

import com.catticket.common.code.Lang;
import com.catticket.common.text.Texts;
import com.catticket.common.validation.CodePointLength;
import com.catticket.common.validation.NoControlChars;
import com.catticket.common.validation.OneOf;

/**
 * API-06（会場の候補）のクエリ（03 の 8.1）。keyword は前後の空白を除いて 1〜50 文字。
 */
public record VenueSearchQuery(
		@NotNull(message = "REQUIRED") @CodePointLength(max = 50) @NoControlChars String keyword,
		@OneOf({ "ko", "ja" }) String lang) {

	public VenueSearchQuery {
		// 空白だけは除いた後に空になり、REQUIRED にする（03 の 7.3）
		keyword = Texts.stripToNull(keyword);
	}

	public Lang toLang() {
		return "ja".equals(lang) ? Lang.JA : Lang.KO;
	}

}
