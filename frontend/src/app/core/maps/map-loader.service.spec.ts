import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Lang } from '../i18n/messages';
import { BROWSER_STORAGE } from '../storage/safe-storage';
import { GoogleMapsApi } from './google-maps-api';
import { MapLoaderService } from './map-loader.service';

// テスト用の偽のキー（本物のキーはどのファイルにも書かない。ADR 0018）
const FAKE_KEY = 'test-maps-key';

/** Google の読み込みの偽物（Google へ通信しない。ADR 0018 決定4） */
class FakeGoogleMapsApi extends GoogleMapsApi {
  readonly load = vi.fn<(apiKey: string, language: Lang) => Promise<void>>(() => Promise.resolve());
  authFailure?: () => void;
  onAuthFailure(callback: () => void): void {
    this.authFailure = callback;
  }
}

describe('MapLoaderService (ADR 0018, 02 6.1)', () => {
  let fake: FakeGoogleMapsApi;
  let http: HttpTestingController;
  let storage: Record<string, string>;

  beforeEach(() => {
    fake = new FakeGoogleMapsApi();
    storage = {};
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: GoogleMapsApi, useValue: fake },
        {
          provide: BROWSER_STORAGE,
          useValue: {
            getItem: (k: string) => storage[k] ?? null,
            setItem: (k: string, v: string) => (storage[k] = v),
            removeItem: (k: string) => delete storage[k],
          },
        },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('starts idle and does not call API-07 until the map is needed', () => {
    const loader = TestBed.inject(MapLoaderService);
    expect(loader.state()).toBe('idle');
    http.expectNone('/api/map-config');
  });

  it('loads Google Maps with the key from API-07 and the display language', async () => {
    storage['catticket.lang'] = 'ja';
    const loader = TestBed.inject(MapLoaderService);
    const done = loader.ensureLoaded();
    expect(loader.state()).toBe('loading');

    http.expectOne({ method: 'GET', url: '/api/map-config' }).flush({ apiKey: FAKE_KEY });
    await done;

    expect(fake.load).toHaveBeenCalledWith(FAKE_KEY, 'ja');
    expect(loader.state()).toBe('ready');
  });

  it('remembers the result and does not call API-07 again', async () => {
    const loader = TestBed.inject(MapLoaderService);
    const first = loader.ensureLoaded();
    http.expectOne('/api/map-config').flush({ apiKey: FAKE_KEY });
    await first;

    await loader.ensureLoaded();
    http.expectNone('/api/map-config');
    expect(fake.load).toHaveBeenCalledTimes(1);
  });

  it('is unavailable when apiKey is null (no Google loading)', async () => {
    const loader = TestBed.inject(MapLoaderService);
    const done = loader.ensureLoaded();
    http.expectOne('/api/map-config').flush({ apiKey: null });
    await done;

    expect(loader.state()).toBe('unavailable');
    expect(fake.load).not.toHaveBeenCalled();
  });

  it('is unavailable when API-07 fails', async () => {
    const loader = TestBed.inject(MapLoaderService);
    const done = loader.ensureLoaded();
    http
      .expectOne('/api/map-config')
      .flush({ code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'Server Error' });
    await done;

    expect(loader.state()).toBe('unavailable');
  });

  it('is unavailable when importLibrary fails', async () => {
    fake.load.mockRejectedValueOnce(new Error('could not load'));
    const loader = TestBed.inject(MapLoaderService);
    const done = loader.ensureLoaded();
    http.expectOne('/api/map-config').flush({ apiKey: FAKE_KEY });
    await done;

    expect(loader.state()).toBe('unavailable');
  });

  it('becomes unavailable on gm_authFailure, even after the map is ready', async () => {
    const loader = TestBed.inject(MapLoaderService);
    const done = loader.ensureLoaded();
    http.expectOne('/api/map-config').flush({ apiKey: FAKE_KEY });
    await done;
    expect(loader.state()).toBe('ready');

    fake.authFailure?.();
    expect(loader.state()).toBe('unavailable');
  });

  it('stays unavailable when gm_authFailure arrives before loading finishes', async () => {
    let finish!: () => void;
    fake.load.mockReturnValueOnce(new Promise<void>((resolve) => (finish = resolve)));
    const loader = TestBed.inject(MapLoaderService);
    const done = loader.ensureLoaded();
    http.expectOne('/api/map-config').flush({ apiKey: FAKE_KEY });
    await Promise.resolve();

    fake.authFailure?.();
    finish();
    await done;
    expect(loader.state()).toBe('unavailable');
  });
});
