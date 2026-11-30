import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MapConfigService } from './map-config/map-config.service';
import { PerformanceService } from './performance/performance.service';
import { SurroundingService } from './surrounding/surrounding.service';

describe('API services (03 API-02, API-04, API-07)', () => {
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
});
