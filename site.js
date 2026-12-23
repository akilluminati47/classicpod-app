(() => {
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  document.documentElement.classList.add('js');
  document.addEventListener('dragstart', ev => { if (ev.target.nodeName === 'IMG') ev.preventDefault(); });

  // ---------- the three players at the top: a click on any of them gives all three another color.
  // The new color spreads from the middle of each wheel, first on the clicked player.
  const pods = $$('.pod');
  const calm = matchMedia('(prefers-reduced-motion: reduce)');
  const ready = pod => { // choose the next color already now, so its picture is there when the click comes
    const names = pod.dataset.colors.split(',');
    let i = Math.floor(Math.random() * (names.length - 1));
    if (i >= Number(pod.dataset.at)) i++;
    const img = new Image();
    img.src = pod.dataset.src.replace('{}', i);
    img.alt = pod.dataset.alt.replace('{}', names[i]);
    pod.next = { i, img };
  };
  const recolor = async from => {
    const turns = pods.map(pod => {
      const { i, img } = pod.next;
      pod.dataset.at = i;
      ready(pod);
      return { pod, img };
    });
    await Promise.all(turns.map(t => t.img.decode().catch(() => {})));
    turns.forEach(({ pod, img }, n) => {
      const wheel = `50% ${pod.style.getPropertyValue('--wheel')}`;
      const delay = Math.abs(n - from) * 110;
      $$('img', pod).forEach(old => { old.alt = ''; });
      pod.append(img);
      const spread = calm.matches
        ? img.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 200 })
        : img.animate([{ clipPath: `circle(0% at ${wheel})` }, { clipPath: `circle(112% at ${wheel})` }],
          { duration: 720, delay, easing: 'cubic-bezier(.45, 0, .3, 1)', fill: 'backwards' });
      spread.finished.then(() => { while (img.previousElementSibling) img.previousElementSibling.remove(); }, () => {});
      if (calm.matches) return;
      if (pod.hop) pod.hop.cancel();
      pod.hop = pod.animate([
        { transform: 'none', easing: 'ease-out' },
        { transform: 'scale(1.02, .965)', offset: 0.2, easing: 'cubic-bezier(.2, .7, .4, 1)' },
        { transform: 'translateY(-3.5%) scale(.995, 1.012)', offset: 0.52, easing: 'cubic-bezier(.6, 0, .8, .4)' },
        { transform: 'scale(1.012, .985)', offset: 0.82, easing: 'ease-out' },
        { transform: 'none' },
      ], { duration: 620, delay });
    });
  };
  pods.forEach((pod, n) => {
    ready(pod);
    pod.addEventListener('click', () => recolor(n));
  });

  const cards = $$('.player');
  if (!cards.length) return;

  // ---------- pictures: each tile has a color (0, 1, ...) and a screen (now or menu)
  const view = card => 'single' in card.dataset ? 'now' : card.dataset.view;
  const src = (card, finish = card.dataset.finish) => `shots/${card.dataset.id}-${finish}-${view(card)}.webp${card.dataset.v}`;
  const paint = card => {
    const img = card.querySelector('img');
    const color = card.querySelector('.dot[aria-pressed="true"]').getAttribute('aria-label');
    img.src = src(card);
    img.alt = `${card.dataset.name} in ${color.toLowerCase()}` + ('single' in card.dataset ? '' : card.dataset.view === 'now' ? ', Now Playing' : ', main menu');
    card.querySelector('.finish').textContent = color;
  };
  const views = $$('[data-set-view]');
  const markViews = () => views.forEach(b =>
    b.setAttribute('aria-pressed', String(cards.every(c => 'single' in c.dataset || c.dataset.view === b.dataset.setView))));

  for (const card of cards) {
    const dots = $$('.dot', card);
    const pick = i => {
      card.dataset.finish = i;
      dots.forEach((d, n) => d.setAttribute('aria-pressed', String(n === i)));
      paint(card);
    };
    dots.forEach((dot, i) => {
      dot.addEventListener('click', () => pick(i));
      // fetch it as the pointer gets there, so the change is instant
      dot.addEventListener('pointerenter', () => { new Image().src = src(card, i); }, { once: true });
    });
    card.querySelector('.stage').addEventListener('click', () => {
      if ('single' in card.dataset) {
        pick((Number(card.dataset.finish) + 1) % dots.length);
        return;
      }
      card.dataset.view = card.dataset.view === 'now' ? 'menu' : 'now';
      paint(card);
      markViews();
    });
  }
  views.forEach(b => b.addEventListener('click', () => {
    cards.forEach(card => { card.dataset.view = b.dataset.setView; paint(card); });
    markViews();
  }));

  // ---------- search and filters (modern look only)
  const q = document.getElementById('q');
  if (!q) return;
  const count = document.getElementById('count');
  const empty = document.getElementById('empty');
  let kind = 'all';
  const apply = () => {
    const words = q.value.trim().toLowerCase().split(/\s+/).filter(Boolean);
    let shown = 0;
    for (const card of cards) {
      const ok = (kind === 'all' || card.dataset.kind === kind) && words.every(w => card.dataset.search.includes(w));
      card.hidden = !ok;
      if (ok) shown++;
    }
    count.textContent = shown === 1 ? '1 generation' : `${shown} generations`;
    empty.hidden = shown !== 0;
  };
  const filters = $$('[data-filter]');
  filters.forEach(b => b.addEventListener('click', () => {
    kind = b.dataset.filter;
    filters.forEach(x => x.setAttribute('aria-pressed', String(x === b)));
    apply();
  }));
  q.addEventListener('input', apply);
  document.addEventListener('keydown', ev => {
    if (ev.key === '/' && document.activeElement !== q && !ev.ctrlKey && !ev.metaKey) {
      ev.preventDefault();
      q.focus();
    } else if (ev.key === 'Escape' && document.activeElement === q) {
      q.value = '';
      apply();
    }
  });
  apply();
})();
