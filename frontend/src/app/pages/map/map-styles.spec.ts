import {
  DARK_MAP_SUPPORTED,
  SEOUL_CITY_HALL,
  currentLocationMarkerOptions,
  mapOptions,
  mapSchemeFor,
  stationMarkerOptions,
  surroundingCircleOptions,
  venueMarkerOptions,
} from './map-styles';
import { installFakeGoogleMaps, removeFakeGoogleMaps } from './testing/fake-google-maps';

describe('map styles (02 3.8, 07 4.5)', () => {
  beforeEach(() => installFakeGoogleMaps());
  afterEach(() => removeFakeGoogleMaps());

  function svgOf(options: google.maps.MarkerOptions): string {
    const icon = options.icon as google.maps.Icon;
    return decodeURIComponent(icon.url.split(',')[1]);
  }

  it('creates the map with the color scheme and the given view', () => {
    expect(mapOptions('dark', { center: SEOUL_CITY_HALL, zoom: 12 })).toEqual({
      center: SEOUL_CITY_HALL,
      zoom: 12,
      colorScheme: 'DARK',
    });
    expect(mapOptions('light', { center: SEOUL_CITY_HALL, zoom: 15 }).colorScheme).toBe('LIGHT');
  });

  it('follows the app scheme while the dark map is supported', () => {
    expect(mapSchemeFor('light')).toBe('light');
    expect(mapSchemeFor('dark')).toBe(DARK_MAP_SUPPORTED ? 'dark' : 'light');
  });

  it('draws a 32px primary venue marker with the count in a 44px hit box', () => {
    const options = venueMarkerOptions('light', 3, '샤롯데씨어터', false);
    const icon = options.icon as google.maps.Icon;
    expect(icon.size).toEqual(expect.objectContaining({ width: 44, height: 44 }));
    expect(svgOf(options)).toContain('r="16" fill="#5148D7"');
    expect(options.title).toBe('샤롯데씨어터');
    // キーボードで選べる印にする（公式の Marker Accessibility の例と同じ）
    expect(options.optimized).toBe(false);
    expect(options.label).toEqual(
      expect.objectContaining({ text: '3', color: '#FFFFFF', fontSize: '12px' }),
    );
  });

  it('draws a 40px selected marker with a surface border, with dark values on a dark map', () => {
    const options = venueMarkerOptions('dark', 2, 'x', true);
    expect(svgOf(options)).toContain('r="19" fill="#C3C0FF" stroke="#091421" stroke-width="2"');
    expect((options.label as google.maps.MarkerLabel).color).toBe('#1F00A4');
    expect(options.zIndex).toBeGreaterThan(venueMarkerOptions('dark', 2, 'x', false).zIndex ?? 0);
  });

  it('draws a station marker: on-surface circle with a surface train icon, not clickable', () => {
    const light = stationMarkerOptions('light', '잠실');
    expect(svgOf(light)).toContain('r="14" fill="#121C2A"');
    expect(light.label).toEqual(
      expect.objectContaining({
        text: 'train',
        color: '#F8F9FF',
        fontFamily: 'Material Symbols Outlined',
      }),
    );
    expect(light.title).toBe('잠실');
    expect(light.clickable).toBe(false);
    // 会場の印より下
    expect(light.zIndex).toBeLessThan(venueMarkerOptions('light', 1, 'x', false).zIndex ?? 1);

    const dark = stationMarkerOptions('dark', '잠실');
    expect(svgOf(dark)).toContain('fill="#D9E3F6"');
    expect((dark.label as google.maps.MarkerLabel).color).toBe('#091421');
  });

  it('draws the 500m circle with a primary line and 12% fill', () => {
    expect(surroundingCircleOptions('light')).toEqual(
      expect.objectContaining({ strokeColor: '#5148D7', fillColor: '#5148D7', fillOpacity: 0.12 }),
    );
    expect(surroundingCircleOptions('dark').strokeColor).toBe('#C3C0FF');
  });

  it('draws the current location marker: primary circle with a surface border, on top', () => {
    const light = currentLocationMarkerOptions('light', '현재 위치');
    expect(svgOf(light)).toContain('fill="#5148D7" stroke="#F8F9FF"');
    expect(light.title).toBe('현재 위치');
    expect(light.clickable).toBe(false);
    expect(light.zIndex).toBeGreaterThan(venueMarkerOptions('light', 1, 'x', true).zIndex ?? 0);
    expect(svgOf(currentLocationMarkerOptions('dark', 'x'))).toContain(
      'fill="#C3C0FF" stroke="#091421"',
    );
  });
});
