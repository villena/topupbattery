document.addEventListener('DOMContentLoaded', () => {
  const topbar = document.querySelector('.topbar');
  const toggle = document.querySelector('.nav-toggle');
  const nav = document.querySelector('.topbar-nav');
  if (!topbar || !toggle || !nav) return;

  const STORAGE_KEY = 'topup-theme';
  const root = document.documentElement;
  const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');

  try {
    const urlTheme = new URLSearchParams(window.location.search).get('theme');
    if (urlTheme === 'light' || urlTheme === 'dark') {
      root.setAttribute('data-theme', urlTheme);
      localStorage.setItem(STORAGE_KEY, urlTheme);
    }
  } catch (_) {}

  const getEffectiveTheme = () => {
    const explicit = root.getAttribute('data-theme');
    if (explicit === 'light' || explicit === 'dark') return explicit;
    return mediaQuery.matches ? 'dark' : 'light';
  };

  const themeBtn = document.createElement('button');
  themeBtn.type = 'button';
  themeBtn.className = 'theme-toggle';

  const sunSvg = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41"/></svg>`;
  const moonSvg = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z"/></svg>`;

  const syncThemeButton = () => {
    const theme = getEffectiveTheme();
    const isDark = theme === 'dark';
    themeBtn.innerHTML = isDark ? sunSvg : moonSvg;
    const label = isDark ? 'Switch to light mode' : 'Switch to dark mode';
    themeBtn.setAttribute('aria-label', label);
    themeBtn.setAttribute('title', label);
  };

  themeBtn.addEventListener('click', () => {
    const next = getEffectiveTheme() === 'dark' ? 'light' : 'dark';
    const applyTheme = () => {
      root.setAttribute('data-theme', next);
      try {
        localStorage.setItem(STORAGE_KEY, next);
      } catch (_) {}
      try {
        const url = new URL(window.location.href);
        if (url.searchParams.has('theme')) {
          url.searchParams.set('theme', next);
          window.history.replaceState(null, '', url.toString());
        }
      } catch (_) {}
      syncThemeButton();
    };

    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (!reducedMotion) {
      root.classList.add('is-theme-transitioning');
      applyTheme();
      window.setTimeout(() => root.classList.remove('is-theme-transitioning'), 300);
    } else {
      applyTheme();
    }
  });

  mediaQuery.addEventListener('change', () => {
    if (!root.hasAttribute('data-theme')) {
      syncThemeButton();
    }
  });

  syncThemeButton();
  topbar.insertBefore(themeBtn, toggle);

  const setOpen = (open) => {
    nav.classList.toggle('is-open', open);
    toggle.setAttribute('aria-expanded', String(open));
  };

  const updateTopbarScroll = () => {
    topbar.classList.toggle('is-scrolled', window.scrollY > 8);
  };
  window.addEventListener('scroll', updateTopbarScroll, { passive: true });
  updateTopbarScroll();

  toggle.addEventListener('click', (e) => {
    e.stopPropagation();
    setOpen(!nav.classList.contains('is-open'));
  });

  nav.querySelectorAll('a').forEach((link) => {
    link.addEventListener('click', () => setOpen(false));
  });

  document.addEventListener('click', (e) => {
    if (!topbar.contains(e.target)) setOpen(false);
  });

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') setOpen(false);
  });
});
