/**
 * 単体テスト用の google.maps の最小の偽物（印の大きさ・位置に使う Point・Size だけ）。
 * 本物の API は読み込まない（ADR 0018 決定4）。
 */
interface FakeGlobal {
  google?: unknown;
}

class FakeSize {
  constructor(
    readonly width: number,
    readonly height: number,
  ) {}
}

class FakePoint {
  constructor(
    readonly x: number,
    readonly y: number,
  ) {}
}

export function installFakeGoogleMaps(): void {
  (globalThis as FakeGlobal).google = { maps: { Size: FakeSize, Point: FakePoint } };
}

export function removeFakeGoogleMaps(): void {
  delete (globalThis as FakeGlobal).google;
}
