import { LocalizedText } from '../../core/api/api.types';

/** API-02 の印1つ（03 の API-02）。会場ごとに1つ（P-01） */
export interface MarkerItem {
  venueId: string;
  name: LocalizedText;
  latitude: number;
  longitude: number;
  /** 条件に合う公開中の公演の数（1 以上） */
  performanceCount: number;
}

/** API-02 GET /api/performances/markers のレスポンス */
export interface MarkersResponse {
  markers: MarkerItem[];
}
