/* Auth Notes — 상단 진행 바, 현재 섹션 바, 목차 표시, 스크롤 등장, 다이어그램, 코드 복사, 차트 툴팁, 한 장 요약 시트 */
(() => {
  const root = document.documentElement;
  const topbar = document.getElementById('topbar');
  const progress = document.getElementById('progress');
  const secbar = document.getElementById('secbar');
  const secN = document.getElementById('secN');
  const secT = document.getElementById('secT');
  const hero = document.querySelector('.hero');
  const sections = [...document.querySelectorAll('main section[id]')];
  const links = [...document.querySelectorAll('nav.toc a[href^="#"]:not([data-open-sheet])')];

  /* ---------- 스크롤: 진행 바 · 현재 섹션 바 · 목차 ---------- */
  function onScroll() {
    const y = window.scrollY;
    const max = document.documentElement.scrollHeight - innerHeight;
    progress.style.width = (max > 0 ? (y / max) * 100 : 0) + '%';
    topbar.classList.toggle('scrolled', y > 10);
    secbar.classList.toggle('show', y > hero.offsetTop + hero.offsetHeight - 80);

    let current = 0;
    sections.forEach((s, i) => { if (s.getBoundingClientRect().top < 160) current = i; });
    const s = sections[current];
    const n = s.querySelector('.sec-num')?.textContent || String(current + 1).padStart(2, '0');
    const title = s.querySelector('h2').textContent;
    if (secT.textContent !== title) {
      secT.style.opacity = 0;
      setTimeout(() => { secN.textContent = n; secT.textContent = title; secT.style.opacity = 1; }, 150);
    }
    links.forEach((a, i) => a.classList.toggle('active', i === current));
  }
  addEventListener('scroll', onScroll, { passive: true });
  onScroll();

  /* ---------- 스크롤 등장 + 다이어그램 화살표 ---------- */
  const targets = document.querySelectorAll('main section > *:not(figure), main figure.fig');
  targets.forEach((el) => el.classList.add('reveal'));
  document.querySelectorAll('figure.fig').forEach((fig) => {
    fig.querySelectorAll('.draw').forEach((el, i) => { el.style.animationDelay = (0.25 + i * 0.18) + 's'; });
  });
  const io = new IntersectionObserver((entries) => {
    entries.forEach((e) => {
      if (!e.isIntersecting) return;
      e.target.classList.add('in');
      io.unobserve(e.target);
    });
  }, { rootMargin: '0px 0px -8% 0px', threshold: 0.05 });
  targets.forEach((el) => io.observe(el));

  /* ---------- 코드 하이라이트 (highlight.js가 있을 때만) ---------- */
  if (window.hljs) {
    document.querySelectorAll('pre code[class*="language-"]').forEach((el) => window.hljs.highlightElement(el));
  }

  /* ---------- 코드 복사 ---------- */
  document.querySelectorAll('.code').forEach((block) => {
    const btn = block.querySelector('.copy');
    const code = block.querySelector('pre code');
    if (!btn || !code) return;
    btn.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(code.innerText.replace(/\n$/, ''));
        btn.textContent = '복사됨';
        btn.classList.add('done');
      } catch {
        btn.textContent = '복사 실패';
      }
      setTimeout(() => { btn.textContent = '복사'; btn.classList.remove('done'); }, 1600);
    });
  });

  /* ---------- 차트 툴팁 ---------- */
  document.querySelectorAll('.chart').forEach((chart) => {
    const tip = chart.querySelector('.tooltip');
    if (!tip) return;
    const rows = chart.querySelectorAll('.row');
    const show = (row, evt) => {
      rows.forEach((r) => r.classList.toggle('hover', r === row));
      tip.innerHTML = row.dataset.tip;
      tip.classList.add('show');
      const box = chart.getBoundingClientRect();
      const x = evt.clientX - box.left;
      const y = evt.clientY - box.top;
      const w = tip.offsetWidth;
      const h = tip.offsetHeight;
      tip.style.left = Math.min(Math.max(8, x + 14), box.width - w - 8) + 'px';
      tip.style.top = (y + 16 + h > box.height ? y - h - 12 : y + 16) + 'px';
    };
    const hide = () => { tip.classList.remove('show'); rows.forEach((r) => r.classList.remove('hover')); };
    rows.forEach((row) => {
      row.addEventListener('pointermove', (e) => show(row, e));
      row.addEventListener('pointerleave', hide);
      row.addEventListener('focus', () => {
        const r = row.getBoundingClientRect();
        show(row, { clientX: r.left + r.width * 0.55, clientY: r.top + r.height / 2 });
      });
      row.addEventListener('blur', hide);
    });
  });

  /* ---------- 한 장 요약: 위에서 내려와 화면을 덮는 시트 ---------- */
  const sheet = document.querySelector('dialog.sheet');
  if (sheet && typeof sheet.showModal === 'function') {
    const panel = sheet.querySelector('.sheet-panel');
    const scroller = sheet.querySelector('.sheet-scroll');
    const reduce = matchMedia('(prefers-reduced-motion: reduce)');
    let opener = null;
    let busy = false;

    const after = (ms, done) => {
      let called = false;
      const end = () => { if (called) return; called = true; panel.removeEventListener('animationend', onEnd); done(); };
      const onEnd = (e) => { if (e.target === panel) end(); };
      panel.addEventListener('animationend', onEnd);
      setTimeout(end, ms); // 애니메이션이 꺼져 있어도 끝나도록
    };

    function open(trigger) {
      if (sheet.open || busy) return;
      busy = true;
      opener = trigger || document.activeElement;
      scroller.scrollTop = 0;
      sheet.showModal();
      root.classList.add('sheet-open', 'sheet-opening');
      after(reduce.matches ? 260 : 780, () => { root.classList.remove('sheet-opening'); busy = false; });
      history.replaceState(null, '', '#summary');
    }

    function close() {
      if (!sheet.open || busy) return;
      busy = true;
      root.classList.remove('sheet-opening');
      root.classList.add('sheet-closing');
      after(reduce.matches ? 260 : 580, () => {
        sheet.close();
        root.classList.remove('sheet-open', 'sheet-closing');
        busy = false;
        history.replaceState(null, '', location.pathname + location.search);
        opener?.focus?.({ preventScroll: true });
      });
    }

    document.querySelectorAll('[data-open-sheet]').forEach((btn) => {
      btn.addEventListener('click', (e) => { e.preventDefault(); open(btn); });
    });
    sheet.querySelectorAll('[data-close-sheet]').forEach((btn) => btn.addEventListener('click', close));
    sheet.addEventListener('cancel', (e) => { e.preventDefault(); close(); }); // Esc
    // 시트 안에서 본문 섹션으로 가는 링크는 시트를 닫고 이동
    sheet.querySelectorAll('a[href^="#"]').forEach((a) => {
      a.addEventListener('click', (e) => {
        e.preventDefault();
        const id = a.getAttribute('href');
        close();
        setTimeout(() => document.querySelector(id)?.scrollIntoView({ behavior: 'smooth' }), 600);
      });
    });
    if (location.hash === '#summary') requestAnimationFrame(() => open(null));
  }
})();
