import { PerformanceFilter } from '../../../api/performance/performance.types';
import { ko } from '../testing/fixtures';
import { EMPTY_CONDITION, toFilter, toMapBounds, venueFilter } from './search-condition';

describe('search-condition', () => {
  const bounds = { swLat: 37.5, swLng: 126.9, neLat: 37.6, neLng: 127.1 };
  const base = {
    ...EMPTY_CONDITION,
    districts: ['종로구'],
    venue: { venueId: 'FC001247', name: ko('샤롯데씨어터') },
    genres: ['GGGA'],
  };

  it('sends only the value of the chosen place mode (P-04)', () => {
    expect(toFilter({ ...base, placeMode: 'district' }, bounds)).toMatchObject({
      districts: ['종로구'],
      bounds: null,
      venueId: null,
    });
    expect(toFilter({ ...base, placeMode: 'bounds' }, bounds)).toMatchObject({
      districts: [],
      bounds,
      venueId: null,
    });
    expect(toFilter({ ...base, placeMode: 'venue' }, bounds)).toMatchObject({
      districts: [],
      bounds: null,
      venueId: 'FC001247',
      genres: ['GGGA'],
    });
  });

  it('drops the place conditions and adds venueId for the venue performances (03 API-01)', () => {
    const filter: PerformanceFilter = toFilter({ ...base, placeMode: 'bounds' }, bounds);
    expect(venueFilter(filter, 'FC000001')).toMatchObject({
      districts: [],
      bounds: null,
      venueId: 'FC000001',
      genres: ['GGGA'],
    });
  });

  it('rounds the map bounds to 6 decimals (03 7.2)', () => {
    const latLng = (lat: number, lng: number) => ({ lat: () => lat, lng: () => lng });
    const mapBounds = {
      getSouthWest: () => latLng(37.12345678, 126.98765432),
      getNorthEast: () => latLng(37.6, 127.1),
    } as unknown as google.maps.LatLngBounds;
    expect(toMapBounds(mapBounds)).toEqual({
      swLat: 37.123457,
      swLng: 126.987654,
      neLat: 37.6,
      neLng: 127.1,
    });
  });
});
