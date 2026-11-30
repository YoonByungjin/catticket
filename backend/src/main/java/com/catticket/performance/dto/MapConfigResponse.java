package com.catticket.performance.dto;

import com.catticket.common.text.Texts;

/**
 * API-07 の応答（03 の API-07。ADR 0018）。返すのは地図のキーだけ。
 */
public record MapConfigResponse(String apiKey) {

	/** 前後の空白を除き、設定されていない・空白だけなら null */
	public static MapConfigResponse of(String raw) {
		return new MapConfigResponse(Texts.stripToNull(raw));
	}

	// toString でキーをログに出さない（03 の API-07）
	@Override
	public String toString() {
		return "MapConfigResponse[apiKey=" + (apiKey == null ? "null" : "***") + "]";
	}

}
