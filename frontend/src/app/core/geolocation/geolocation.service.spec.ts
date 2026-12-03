import { TestBed } from '@angular/core/testing';
import { BROWSER_GEOLOCATION, GeolocationService } from './geolocation.service';

describe('GeolocationService (F-07)', () => {
  function setup(geolocation: Partial<Geolocation> | null): GeolocationService {
    TestBed.configureTestingModule({
      providers: [{ provide: BROWSER_GEOLOCATION, useValue: geolocation }],
    });
    return TestBed.inject(GeolocationService);
  }

  it('resolves the current position', async () => {
    const getCurrentPosition = vi.fn<Geolocation['getCurrentPosition']>((ok) =>
      ok({ coords: { latitude: 37.58, longitude: 127.0 } } as GeolocationPosition),
    );
    const service = setup({ getCurrentPosition });
    await expect(service.current()).resolves.toEqual({ lat: 37.58, lng: 127.0 });
    expect(getCurrentPosition.mock.calls[0][2]).toEqual({ timeout: 10000, maximumAge: 60000 });
  });

  it('rejects when the user does not allow it', async () => {
    const service = setup({
      getCurrentPosition: (_ok: PositionCallback, ng?: PositionErrorCallback | null) =>
        ng?.({ code: 1 } as GeolocationPositionError),
    });
    await expect(service.current()).rejects.toEqual({ code: 1 });
  });

  it('rejects when the browser has no geolocation', async () => {
    await expect(setup(null).current()).rejects.toThrow();
  });
});
