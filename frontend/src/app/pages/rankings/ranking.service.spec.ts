import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RankingService } from './ranking.service';
import { GenreTrendResponse, RankingResponse, RisingResponse } from './ranking.types';

describe('RankingService (API-20, API-21, API-22)', () => {
  let service: RankingService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(RankingService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('calls GET /api/rankings with period, genre and lang', () => {
    const body: RankingResponse = {
      periodType: 'WEEKLY',
      genre: 'GGGA',
      period: { start: '2026-10-26', end: '2026-11-01' },
      items: [],
    };
    let result: RankingResponse | undefined;
    service
      .getRanking({ period: 'weekly', genre: 'GGGA', lang: 'ja' })
      .subscribe((r) => (result = r));

    const req = http.expectOne(
      (r) =>
        r.url === '/api/rankings' &&
        r.params.get('period') === 'weekly' &&
        r.params.get('genre') === 'GGGA' &&
        r.params.get('lang') === 'ja',
    );
    expect(req.request.method).toBe('GET');
    req.flush(body);
    expect(result).toEqual(body);
  });

  it('calls GET /api/rankings/rising with the same query as API-20', () => {
    const body: RisingResponse = {
      periodType: 'DAILY',
      genre: 'ALL',
      availability: 'NO_RANKING',
      currentPeriod: null,
      previousPeriod: null,
      items: [],
    };
    let result: RisingResponse | undefined;
    service.getRising({ period: 'daily', genre: 'ALL', lang: 'ko' }).subscribe((r) => (result = r));

    const req = http.expectOne(
      (r) =>
        r.url === '/api/rankings/rising' &&
        r.params.get('period') === 'daily' &&
        r.params.get('genre') === 'ALL' &&
        r.params.get('lang') === 'ko',
    );
    expect(req.request.method).toBe('GET');
    req.flush(body);
    expect(result).toEqual(body);
  });

  it('calls GET /api/genre-trends without query parameters', () => {
    const body: GenreTrendResponse = { period: null, basis: null, items: [] };
    let result: GenreTrendResponse | undefined;
    service.getGenreTrends().subscribe((r) => (result = r));

    const req = http.expectOne('/api/genre-trends');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.keys()).toEqual([]);
    req.flush(body);
    expect(result).toEqual(body);
  });
});
