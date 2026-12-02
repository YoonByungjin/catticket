import { MarkersResponse } from '../../../api/performance/performance.types';
import { VenueSurroundingsResponse } from '../../../api/surrounding/surrounding.types';
import { LocalizedText, PerformanceSummary } from '../../../core/api/api.types';

/** 単体テスト用のデータ（03 の API-02・API-04 の形。自分で作ったデータ） */
export function ko(text: string): LocalizedText {
  return { value: text, original: text, translated: false };
}

export const MARKERS: MarkersResponse = {
  markers: [
    {
      venueId: 'FC001247',
      name: ko('샤롯데씨어터'),
      latitude: 37.511044,
      longitude: 127.099164,
      performanceCount: 2,
    },
    {
      venueId: 'FC000001',
      name: ko('대학로 소극장'),
      latitude: 37.58,
      longitude: 127.0,
      performanceCount: 5,
    },
  ],
};

export const SURROUNDINGS: VenueSurroundingsResponse = {
  venue: {
    venueId: 'FC001247',
    name: { value: 'シャルロッテシアター', original: '샤롯데씨어터', translated: true },
    address: ko('서울특별시 송파구 올림픽로 240'),
    latitude: 37.511044,
    longitude: 127.099164,
  },
  hasLocation: true,
  stations: [
    {
      name: { value: '蚕室', original: '잠실', translated: true },
      line: 2,
      distanceMeters: 312,
      latitude: 37.513261,
      longitude: 127.100133,
    },
    {
      // 乗り換え駅は路線ごとに1行（同じ座標。03 の 4.5）
      name: { value: '蚕室', original: '잠실', translated: true },
      line: 8,
      distanceMeters: 312,
      latitude: 37.513261,
      longitude: 127.100133,
    },
    {
      name: { value: '蚕室セネ', original: '잠실새내', translated: true },
      line: 2,
      distanceMeters: 480,
      latitude: 37.511687,
      longitude: 127.086162,
    },
  ],
  lockers: [
    {
      stationName: { value: '蚕室', original: '잠실', translated: true },
      line: 8,
      location: { value: '1番出口付近', original: '1번 출입구 주변', translated: true },
      distanceMeters: 330,
    },
  ],
};

/** 公演のカード1件（03 の 7.2 PerformanceSummary。API-01 の形） */
export const SUMMARY: PerformanceSummary = {
  performanceId: 'PF270001',
  title: ko('오페라의 유령'),
  venue: { venueId: 'FC001247', name: ko('샤롯데씨어터') },
  startDate: '2026-09-01',
  endDate: '2027-02-28',
  genre: 'GGGA',
  status: 'ONGOING',
  posterUrl: null,
  hasAward: false,
  rating: { average: 4.3, count: 12 },
};

/** API-01 の1ページ */
export function page(items: PerformanceSummary[], totalElements = items.length, pageIndex = 0) {
  return {
    items,
    page: pageIndex,
    size: 20,
    totalElements,
    totalPages: Math.ceil(totalElements / 20),
  };
}
