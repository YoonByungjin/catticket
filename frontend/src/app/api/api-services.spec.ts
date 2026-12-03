import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MapConfigService } from './map-config/map-config.service';
import { PerformanceService, filterParams } from './performance/performance.service';
import { SurroundingService } from './surrounding/surrounding.service';

describe('API services (03 API-01〜07)', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('API-07: GET /api/map-config without query', () => {
    let apiKey: string | null | undefined;
    TestBed.inject(MapConfigService)
      .get()
      .subscribe((res) => (apiKey = res.apiKey));
    const req = http.expectOne((r) => r.url === '/api/map-config');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.keys()).toEqual([]);
    req.flush({ apiKey: null });
    expect(apiKey).toBeNull();
  });

  it('API-02: GET /api/performances/markers with lang', () => {
    const body = {
      markers: [
        {
          venueId: 'FC001247',
          name: { value: '샤롯데씨어터', original: '샤롯데씨어터', translated: false },
          latitude: 37.511044,
          longitude: 127.099164,
          performanceCount: 2,
        },
      ],
    };
    let count = 0;
    TestBed.inject(PerformanceService)
      .markers('ja')
      .subscribe((res) => (count = res.markers.length));
    const req = http.expectOne((r) => r.url === '/api/performances/markers');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('lang')).toBe('ja');
    req.flush(body);
    expect(count).toBe(1);
  });

  it('API-04: GET /api/venues/{venueId}/surroundings with lang (path is encoded)', () => {
    TestBed.inject(SurroundingService).venueSurroundings('FC001247', 'ko').subscribe();
    const req = http.expectOne((r) => r.url === '/api/venues/FC001247/surroundings');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('lang')).toBe('ko');
    req.flush({});

    TestBed.inject(SurroundingService).venueSurroundings('a/b', 'ko').subscribe();
    http.expectOne((r) => r.url === '/api/venues/a%2Fb/surroundings').flush({});
  });
  it('API-01: GET /api/performances with all conditions, page and size 20 (03 4.1)', () => {
    TestBed.inject(PerformanceService)
      .search(
        {
          from: '2026-11-01',
          to: '2026-11-30',
          districts: ['종로구', '마포구'],
          genres: ['AAAA', 'GGGA'],
          statuses: ['ongoing', 'upcoming'],
          keyword: '  유령 ',
        },
        2,
        'ja',
      )
      .subscribe();
    const req = http.expectOne((r) => r.url === '/api/performances');
    const p = req.request.params;
    expect(req.request.method).toBe('GET');
    expect(p.get('lang')).toBe('ja');
    expect(p.get('page')).toBe('2');
    expect(p.get('size')).toBe('20');
    expect(p.get('from')).toBe('2026-11-01');
    expect(p.get('to')).toBe('2026-11-30');
    // 複数の値は同じ名前を繰り返す（03 の 7.1）
    expect(p.getAll('district')).toEqual(['종로구', '마포구']);
    expect(p.getAll('genre')).toEqual(['AAAA', 'GGGA']);
    expect(p.getAll('status')).toEqual(['ongoing', 'upcoming']);
    expect(p.get('keyword')).toBe('유령');
    req.flush({ items: [], page: 2, size: 20, totalElements: 0, totalPages: 0 });
  });

  it('filterParams: sends only the given conditions, bounds as 4 values and venueId', () => {
    let p = filterParams({}, 'ko');
    expect(p.keys()).toEqual(['lang']);
    p = filterParams({ keyword: '   ', districts: [], genres: [], from: null }, 'ko');
    expect(p.keys()).toEqual(['lang']);
    p = filterParams({ bounds: { swLat: 37.5, swLng: 126.9, neLat: 37.6, neLng: 127.1 } }, 'ko');
    expect([p.get('swLat'), p.get('swLng'), p.get('neLat'), p.get('neLng')]).toEqual([
      '37.5',
      '126.9',
      '37.6',
      '127.1',
    ]);
    p = filterParams({ venueId: 'FC001247' }, 'ko');
    expect(p.get('venueId')).toBe('FC001247');
  });

  it('API-02: sends the same conditions as API-01 without page', () => {
    TestBed.inject(PerformanceService).markers('ko', { genres: ['AAAA'] }).subscribe();
    const req = http.expectOne((r) => r.url === '/api/performances/markers');
    expect(req.request.params.getAll('genre')).toEqual(['AAAA']);
    expect(req.request.params.has('page')).toBe(false);
    req.flush({ markers: [] });
  });

  it('API-03: GET /api/performances/{performanceId} with lang (path is encoded)', () => {
    TestBed.inject(PerformanceService).detail('PF270001', 'ja').subscribe();
    const req = http.expectOne((r) => r.url === '/api/performances/PF270001');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('lang')).toBe('ja');
    req.flush({});

    TestBed.inject(PerformanceService).detail('a/b', 'ko').subscribe();
    http.expectOne((r) => r.url === '/api/performances/a%2Fb').flush({});
  });

  it('API-05: GET /api/surroundings with lat, lng and lang', () => {
    TestBed.inject(SurroundingService).nearby(37.5663, 126.9779, 'ko').subscribe();
    const req = http.expectOne((r) => r.url === '/api/surroundings');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('lat')).toBe('37.5663');
    expect(req.request.params.get('lng')).toBe('126.9779');
    expect(req.request.params.get('lang')).toBe('ko');
    req.flush({ venues: [], stations: [], lockers: [] });
  });

  it('API-06: GET /api/venues with the trimmed keyword and lang', () => {
    TestBed.inject(PerformanceService).venues(' 대학로 ', 'ja').subscribe();
    const req = http.expectOne((r) => r.url === '/api/venues');
    expect(req.request.params.get('keyword')).toBe('대학로');
    expect(req.request.params.get('lang')).toBe('ja');
    req.flush({ items: [] });
  });
});
