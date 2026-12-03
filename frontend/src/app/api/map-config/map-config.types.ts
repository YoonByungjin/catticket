/** API-07 GET /api/map-config のレスポンス（03 の API-07、ADR 0018）。設定されていなければ null */
export interface MapConfigResponse {
  apiKey: string | null;
}
