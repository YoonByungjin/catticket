import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormGroup } from '@angular/forms';
import { LanguageService } from '../../../core/i18n/language.service';
import { BROWSER_STORAGE } from '../../../core/storage/safe-storage';
import { ko } from '../testing/fixtures';
import { EMPTY_CONDITION, SearchCondition } from './search-condition';
import { SearchForm } from './search-form';

/** テストからフォームの値を入れる（画面の部品の操作の代わり） */
interface FormAccess {
  form: FormGroup;
}

interface View {
  fixture: ComponentFixture<SearchForm>;
  el: HTMLElement;
  form: FormGroup;
  emitted: SearchCondition[];
}

describe('SearchForm (02 SC-01 search conditions)', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: BROWSER_STORAGE, useValue: null },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    document.documentElement.lang = '';
  });

  async function create(
    inputs: { condition?: SearchCondition; boundsAvailable?: boolean } = {},
  ): Promise<View> {
    const fixture = TestBed.createComponent(SearchForm);
    if (inputs.condition) {
      fixture.componentRef.setInput('condition', inputs.condition);
    }
    if (inputs.boundsAvailable !== undefined) {
      fixture.componentRef.setInput('boundsAvailable', inputs.boundsAvailable);
    }
    const emitted: SearchCondition[] = [];
    fixture.componentInstance.submitted.subscribe((c) => emitted.push(c));
    await fixture.whenStable();
    const form = (fixture.componentInstance as unknown as FormAccess).form;
    return { fixture, el: fixture.nativeElement as HTMLElement, form, emitted };
  }

  function submit(el: HTMLElement): void {
    (el.querySelector('.ct-search__submit') as HTMLButtonElement).click();
  }

  it('has labelled fields and buttons (ko)', async () => {
    const { el } = await create();
    const labels = Array.from(el.querySelectorAll('mat-label')).map((l) => l.textContent?.trim());
    expect(labels).toEqual(['기간', '구', '장르', '키워드(공연명)']);
    expect(
      Array.from(el.querySelectorAll('.ct-search__place-option')).map((b) =>
        b.textContent?.trim(),
      ),
    ).toEqual(['구', '지도 범위', '공연장']);
    expect(el.querySelector('.ct-search__group[role="group"]')?.getAttribute('aria-labelledby')).toBe(
      'ct-search-status',
    );
    expect(el.querySelector('.ct-search__submit')?.textContent?.trim()).toBe('검색');
    expect(el.querySelector('.ct-search__clear')?.textContent?.trim()).toBe('조건 지우기');
    expect(el.querySelector('input[type="search"]')?.getAttribute('maxlength')).toBe('100');
  });

  it('shows the labels in Japanese', async () => {
    TestBed.inject(LanguageService).switchTo('ja');
    const { el } = await create();
    expect(el.querySelector('.ct-search__submit')?.textContent?.trim()).toBe('検索');
    expect(el.querySelector('.ct-search__clear')?.textContent?.trim()).toBe('条件をクリア');
  });

  it('emits the conditions only when 「검색」 is pressed', async () => {
    const { fixture, el, form, emitted } = await create();
    form.patchValue({
      range: { start: new Date(2026, 10, 6), end: new Date(2026, 10, 30) },
      districts: ['종로구', '마포구'],
      genres: ['GGGA'],
      upcoming: true,
      keyword: '  유령  ',
    });
    await fixture.whenStable();
    expect(emitted).toHaveLength(0);
    submit(el);
    expect(emitted).toEqual([
      {
        from: '2026-11-06',
        to: '2026-11-30',
        placeMode: 'district',
        districts: ['종로구', '마포구'],
        venue: null,
        genres: ['GGGA'],
        statuses: ['upcoming'],
        keyword: '유령',
      },
    ]);
  });

  describe('district names (02 3.4, M-21)', () => {
    /** 区の選択肢を開いて、選択肢の要素を返す（選択肢はオーバーレイに出る） */
    async function openDistricts(view: View): Promise<HTMLElement[]> {
      (
        view.el.querySelector(
          'mat-select[formcontrolname="districts"] .mat-mdc-select-trigger',
        ) as HTMLElement
      ).click();
      await view.fixture.whenStable();
      return Array.from(document.querySelectorAll('mat-option')) as HTMLElement[];
    }

    it('shows the Japanese names and sends the Korean name to the API', async () => {
      TestBed.inject(LanguageService).switchTo('ja');
      const view = await create();
      const options = await openDistricts(view);
      expect(options).toHaveLength(25);
      expect(options[0].textContent?.trim()).toBe('鍾路区');
      expect(options[13].textContent?.trim()).toBe('麻浦区');
      // 日本語の名前なので韓国語の lang は付けない
      expect(options.some((o) => o.querySelector('[lang="ko"]'))).toBe(false);

      options[0].click();
      options[13].click();
      await view.fixture.whenStable();
      submit(view.el);
      expect(view.emitted[0].districts).toEqual(['종로구', '마포구']);
    });

    it('shows the Korean names as is in Korean', async () => {
      const view = await create();
      const options = await openDistricts(view);
      expect(options[0].textContent?.trim()).toBe('종로구');
      expect(options[24].textContent?.trim()).toBe('강동구');
    });
  });

  it('clears the previous place value when another place mode is chosen (P-04)', async () => {
    const { fixture, el, form, emitted } = await create();
    form.patchValue({ districts: ['종로구'] });
    form.get('placeMode')?.setValue('bounds');
    await fixture.whenStable();
    expect(el.querySelector('mat-select[formcontrolname="districts"]')).toBeNull();
    submit(el);
    expect(emitted[0].placeMode).toBe('bounds');
    expect(emitted[0].districts).toEqual([]);
  });

  it('cannot choose the map range when the map is unavailable (02 6.1)', async () => {
    const { el, emitted } = await create({
      condition: { ...EMPTY_CONDITION, placeMode: 'bounds' },
      boundsAvailable: false,
    });
    const buttons = Array.from(
      el.querySelectorAll('.ct-search__place-option button'),
    ) as HTMLButtonElement[];
    expect(buttons.map((b) => b.disabled)).toEqual([false, true, false]);
    // 地図の範囲の条件は区の方法に戻る
    expect(el.querySelector('mat-select[formcontrolname="districts"]')).not.toBeNull();
    submit(el);
    expect(emitted[0].placeMode).toBe('district');
  });

  it('「조건 지우기」 resets the fields without searching', async () => {
    const { fixture, el, emitted } = await create({
      condition: { ...EMPTY_CONDITION, keyword: '고양이', genres: ['GGGA'] },
    });
    const keyword = el.querySelector('input[type="search"]') as HTMLInputElement;
    expect(keyword.value).toBe('고양이');
    (el.querySelector('.ct-search__clear') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(keyword.value).toBe('');
    expect(emitted).toHaveLength(0);
    submit(el);
    expect(emitted[0]).toEqual(EMPTY_CONDITION);
  });

  it('looks up venues with API-06 and uses the chosen one as venueId', async () => {
    const { fixture, el, form, emitted } = await create();
    vi.useFakeTimers();
    try {
      form.get('placeMode')?.setValue('venue');
      form.get('venue')?.setValue('  샤롯데 ');
      vi.advanceTimersByTime(300);
      const req = http.expectOne((r) => r.url === '/api/venues');
      expect(req.request.params.get('keyword')).toBe('샤롯데');
      expect(req.request.params.get('lang')).toBe('ko');
      req.flush({ items: [{ venueId: 'FC001247', name: ko('샤롯데씨어터') }] });

      form
        .get('venue')
        ?.setValue({ venueId: 'FC001247', name: ko('샤롯데씨어터') }, { emitEvent: false });
      fixture.detectChanges();
      submit(el);
      expect(emitted[0].venue?.venueId).toBe('FC001247');
      expect(emitted[0].placeMode).toBe('venue');
    } finally {
      vi.useRealTimers();
    }
  });

  describe('input errors (02 SC-01, M-23)', () => {
    function errors(el: HTMLElement): string[] {
      return Array.from(el.querySelectorAll('mat-error')).map((e) => e.textContent?.trim() ?? '');
    }

    /** 期間の入力欄に文字を打って欄から離れる */
    async function typeDate(
      fixture: ComponentFixture<SearchForm>,
      selector: string,
      text: string,
    ): Promise<void> {
      const input = (fixture.nativeElement as HTMLElement).querySelector(
        selector,
      ) as HTMLInputElement;
      input.value = text;
      input.dispatchEvent(new Event('input'));
      input.dispatchEvent(new Event('blur'));
      await fixture.whenStable();
    }

    it('shows the date format error after leaving the field and does not search', async () => {
      const { fixture, el, emitted } = await create();
      await typeDate(fixture, 'input[matStartDate]', '2026/11/06');
      expect(errors(el)).toEqual(['날짜 형식이 올바르지 않습니다']);

      submit(el);
      await fixture.whenStable();
      expect(emitted).toHaveLength(0);

      // 直すと文言は消え、検索できる
      await typeDate(fixture, 'input[matStartDate]', '2026-11-06');
      expect(errors(el)).toEqual([]);
      submit(el);
      expect(emitted[0].from).toBe('2026-11-06');
    });

    it('shows only the format error when one date cannot be read (no order check)', async () => {
      const { fixture, el, emitted } = await create();
      await typeDate(fixture, 'input[matStartDate]', '2026-11-30');
      await typeDate(fixture, 'input[matEndDate]', '2026-13-01');
      expect(errors(el)).toEqual(['날짜 형식이 올바르지 않습니다']);
      submit(el);
      expect(emitted).toHaveLength(0);
    });

    it('shows the order error when the start is after the end, in Japanese too', async () => {
      TestBed.inject(LanguageService).switchTo('ja');
      const { fixture, el, emitted } = await create();
      await typeDate(fixture, 'input[matStartDate]', '2026-11-30');
      await typeDate(fixture, 'input[matEndDate]', '2026-11-06');
      expect(errors(el)).toEqual(['開始日は終了日と同じ日か、それより前にしてください']);
      submit(el);
      expect(emitted).toHaveLength(0);
    });

    it('shows the order error on 「검색」 without leaving the field (ko)', async () => {
      const { fixture, el, form, emitted } = await create();
      form.patchValue({ range: { start: new Date(2026, 10, 30), end: new Date(2026, 10, 6) } });
      await fixture.whenStable();
      // 欄から離れる・「検索」を押すまでは出さない（mat-error の既定）
      expect(errors(el)).toEqual([]);
      submit(el);
      await fixture.whenStable();
      expect(errors(el)).toEqual(['시작일은 종료일과 같은 날이거나 그보다 앞이어야 합니다']);
      expect(emitted).toHaveLength(0);
    });

    it('allows the same start and end date (one day)', async () => {
      const { fixture, el, form, emitted } = await create();
      form.patchValue({ range: { start: new Date(2026, 10, 6), end: new Date(2026, 10, 6) } });
      await fixture.whenStable();
      submit(el);
      await fixture.whenStable();
      expect(errors(el)).toEqual([]);
      expect([emitted[0].from, emitted[0].to]).toEqual(['2026-11-06', '2026-11-06']);
    });

    it('「조건 지우기」 removes the error text', async () => {
      const { fixture, el, emitted } = await create();
      await typeDate(fixture, 'input[matStartDate]', 'abc');
      expect(errors(el)).toHaveLength(1);
      (el.querySelector('.ct-search__clear') as HTMLButtonElement).click();
      await fixture.whenStable();
      expect(errors(el)).toEqual([]);
      expect(emitted).toHaveLength(0);
    });

    it('does not drop the venue silently: text without a candidate is an error (ko / ja)', async () => {
      const { fixture, el, form, emitted } = await create();
      form.get('placeMode')?.setValue('venue');
      await fixture.whenStable();
      vi.useFakeTimers();
      try {
        /** 会場名の欄に打ち、候補（API-06）の要求に答えてから「検索」を押す */
        const typeAndSubmit = (text: string) => {
          const input = el.querySelector('input[formcontrolname="venue"]') as HTMLInputElement;
          input.value = text;
          input.dispatchEvent(new Event('input'));
          vi.advanceTimersByTime(300);
          http.expectOne((r) => r.url === '/api/venues').flush({ items: [] });
          submit(el);
          fixture.detectChanges();
        };

        typeAndSubmit('샤롯데');
        expect(emitted).toHaveLength(0);
        expect(errors(el)).toEqual(['목록에서 공연장을 골라 주세요']);

        TestBed.inject(LanguageService).switchTo('ja');
        fixture.detectChanges();
        expect(errors(el)).toEqual(['一覧から会場を選んでください']);

        // 候補を選ぶと誤りではなくなる
        form
          .get('venue')
          ?.setValue({ venueId: 'FC001247', name: ko('샤롯데씨어터') }, { emitEvent: false });
        fixture.detectChanges();
        expect(errors(el)).toEqual([]);

        // 選んだ後に欄の文字を書き換えると、選んでいない状態に戻る
        typeAndSubmit('샤롯데씨어');
        expect(emitted).toHaveLength(0);
        expect(errors(el)).toEqual(['一覧から会場を選んでください']);
      } finally {
        vi.useRealTimers();
      }
    });

    it('searches without the venue condition when the venue field is empty', async () => {
      const { fixture, el, form, emitted } = await create();
      form.get('placeMode')?.setValue('venue');
      await fixture.whenStable();
      submit(el);
      await fixture.whenStable();
      expect(errors(el)).toEqual([]);
      expect(emitted[0].placeMode).toBe('venue');
      expect(emitted[0].venue).toBeNull();
    });
  });
});
