import { BootstrapWindow, installGoogleMapsBootstrap } from './bootstrap-loader';

// テスト用の偽のキー（本物のキーはどのファイルにも書かない。ADR 0018）
const FAKE_KEY = 'test-maps-key';

describe('installGoogleMapsBootstrap (ADR 0018 decision 3)', () => {
  let win: BootstrapWindow;
  let doc: Document;

  beforeEach(() => {
    win = {};
    // 別の文書に入れる（jsdom は外部のスクリプトを読み込まないので、Google へ通信しない）
    doc = document.implementation.createHTMLDocument('test');
  });

  function scripts(): HTMLScriptElement[] {
    return Array.from(doc.head.querySelectorAll('script'));
  }

  it('does not load the script until importLibrary is called', () => {
    expect(
      installGoogleMapsBootstrap(win, doc, { key: FAKE_KEY, v: 'weekly', language: 'ko' }),
    ).toBe(true);
    expect(typeof win.google?.maps?.importLibrary).toBe('function');
    expect(scripts()).toHaveLength(0);
  });

  it('loads the official URL with key, v, language, libraries and callback', () => {
    installGoogleMapsBootstrap(win, doc, { key: FAKE_KEY, v: 'weekly', language: 'ja' });
    void win.google!.maps!.importLibrary!('maps');

    expect(scripts()).toHaveLength(1);
    const url = new URL(scripts()[0].src);
    expect(url.origin + url.pathname).toBe('https://maps.googleapis.com/maps/api/js');
    expect(url.searchParams.get('key')).toBe(FAKE_KEY);
    expect(url.searchParams.get('v')).toBe('weekly');
    expect(url.searchParams.get('language')).toBe('ja');
    expect(url.searchParams.get('libraries')).toBe('maps');
    expect(url.searchParams.get('callback')).toBe('google.maps.__ib__');
  });

  it('runs only once (a second install is ignored and loads one script)', () => {
    installGoogleMapsBootstrap(win, doc, { key: FAKE_KEY, v: 'weekly', language: 'ko' });
    expect(
      installGoogleMapsBootstrap(win, doc, { key: 'other', v: 'weekly', language: 'ja' }),
    ).toBe(false);
    void win.google!.maps!.importLibrary!('maps');
    void win.google!.maps!.importLibrary!('core');
    expect(scripts()).toHaveLength(1);
    expect(new URL(scripts()[0].src).searchParams.get('key')).toBe(FAKE_KEY);
  });

  it('resolves through the real importLibrary that the API installs on callback', async () => {
    installGoogleMapsBootstrap(win, doc, { key: FAKE_KEY, v: 'weekly', language: 'ko' });
    const maps = win.google!.maps!;
    const pending = maps.importLibrary!('maps');

    // Google のスクリプトの代わり: 本物の importLibrary に置き換えてから callback を呼ぶ
    const realImport = vi.fn(async (name: string) => ({ name }));
    maps.importLibrary = realImport;
    maps.__ib__!();

    await expect(pending).resolves.toEqual({ name: 'maps' });
    expect(realImport).toHaveBeenCalledWith('maps');
  });

  it('rejects when the script fails to load and can try again', async () => {
    installGoogleMapsBootstrap(win, doc, { key: FAKE_KEY, v: 'weekly', language: 'ko' });
    const maps = win.google!.maps!;
    const first = maps.importLibrary!('maps');
    scripts()[0].onerror?.(new Event('error'));
    await expect(first).rejects.toThrow('could not load');

    void maps.importLibrary!('maps');
    expect(scripts()).toHaveLength(2);
  });
});
