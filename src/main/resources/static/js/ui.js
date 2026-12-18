(() => {
  const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  // Scroll reveal [data-reveal]
  const reveals = document.querySelectorAll('[data-reveal]');
  if (reduced || !('IntersectionObserver' in window)) {
    reveals.forEach(el => el.classList.add('is-visible'));
  } else {
    const io = new IntersectionObserver(entries => entries.forEach(e => {
      if (!e.isIntersecting) return;
      e.target.classList.add('is-visible');
      io.unobserve(e.target);
    }), { threshold: 0.12 });
    reveals.forEach(el => io.observe(el));
  }

  // Count-up stats once visible
  const counters = document.querySelectorAll('[data-countup]');
  if (counters.length && !reduced && 'IntersectionObserver' in window) {
    const cio = new IntersectionObserver(entries => entries.forEach(e => {
      if (!e.isIntersecting) return;
      const el = e.target, target = parseInt(el.textContent.trim(), 10) || 0;
      cio.unobserve(el);
      if (target <= 0) return;
      const t0 = performance.now();
      const step = now => {
        const p = Math.min(1, (now - t0) / 600);
        el.textContent = Math.round(target * p);
        if (p < 1) requestAnimationFrame(step);
      };
      requestAnimationFrame(step);
    }), { threshold: 0.4 });
    counters.forEach(c => cio.observe(c));
  }

  // Tilt (max 6deg), hero plane follow (max 12px), and floating info chips (max 10px)
  if (!reduced) {
    document.querySelectorAll('[data-tilt]').forEach(el => {
      el.addEventListener('pointermove', e => {
        const r = el.getBoundingClientRect();
        el.style.setProperty('--rx', `${(-((e.clientY - r.top) / r.height - 0.5) * 6).toFixed(2)}deg`);
        el.style.setProperty('--ry', `${(((e.clientX - r.left) / r.width - 0.5) * 6).toFixed(2)}deg`);
      });
      el.addEventListener('pointerleave', () => { el.style.setProperty('--rx', '0deg'); el.style.setProperty('--ry', '0deg'); });
    });
    const plane = document.querySelector('[data-plane]');
    const chips = document.querySelectorAll('[data-chip-shift]');
    if (plane || chips.length) {
      window.addEventListener('pointermove', e => {
        const nx = e.clientX / window.innerWidth - 0.5;
        const ny = e.clientY / window.innerHeight - 0.5;
        if (plane) {
          plane.style.setProperty('--px', `${(nx * 24).toFixed(1)}px`);
          plane.style.setProperty('--py', `${(ny * 16).toFixed(1)}px`);
        }
        chips.forEach(ch => {
          const k = parseFloat(ch.dataset.chipShift) || 14;
          ch.style.setProperty('--cx', `${(nx * k).toFixed(1)}px`);
          ch.style.setProperty('--cy', `${(ny * k).toFixed(1)}px`);
        });
      }, { passive: true });
    }
  }

  // Scroll progress, navbar blur, cloud parallax, timeline fill, back-to-top
  const bar = document.querySelector('.scroll-progress'), nav = document.querySelector('.glass-nav');
  const tFill = document.querySelector('.timeline-progress-fill'), topBtn = document.querySelector('.back-to-top');
  const clouds = document.querySelectorAll('[data-parallax]');
  const onScroll = () => {
    const y = window.scrollY, max = document.documentElement.scrollHeight - window.innerHeight;
    if (bar) {
      if (max > 16) {
        bar.style.display = 'block';
        bar.style.width = `${Math.min(100, (y / max) * 100)}%`;
      } else {
        bar.style.display = 'none';
      }
    }
    if (nav) nav.classList.toggle('is-scrolled', y > 24);
    if (topBtn) topBtn.classList.toggle('is-visible', y > 600);
    if (!reduced) clouds.forEach(c => c.style.setProperty('--parY', `${(y * parseFloat(c.dataset.parallax)).toFixed(1)}px`));
    if (tFill) tFill.style.width = `${Math.min(100, Math.max(25, (y / 900) * 100))}%`;
    document.querySelectorAll('.nav-menu a[href^="#"]').forEach(a => {
      const sec = document.querySelector(a.getAttribute('href'));
      if (!sec) return;
      const r = sec.getBoundingClientRect();
      a.classList.toggle('is-active', r.top <= 140 && r.bottom > 140);
    });
  };
  window.addEventListener('scroll', onScroll, { passive: true });
  onScroll();
  topBtn?.addEventListener('click', () => window.scrollTo({ top: 0, behavior: reduced ? 'auto' : 'smooth' }));

  // Button ripple & page transitions
  document.querySelectorAll('.btn').forEach(b => b.addEventListener('pointerdown', e => {
    if (reduced) return;
    const s = document.createElement('span'), r = b.getBoundingClientRect(), d = Math.max(r.width, r.height);
    s.className = 'btn-ripple'; s.style.width = s.style.height = `${d}px`;
    s.style.left = `${e.clientX - r.left - d / 2}px`; s.style.top = `${e.clientY - r.top - d / 2}px`;
    b.appendChild(s); setTimeout(() => s.remove(), 460);
  }));
  document.querySelectorAll('a[data-transition]').forEach(a => a.addEventListener('click', e => {
    if (reduced || e.metaKey || e.ctrlKey) return;
    e.preventDefault(); document.body.classList.add('page-leaving');
    setTimeout(() => { window.location.href = a.href; }, 240);
  }));

  // Seat map live summary & flight dropdown auto-submit
  const summary = document.getElementById('seat-summary');
  const updateSeat = () => {
    const c = document.querySelector('input[name="seat"]:checked');
    if (summary && c) summary.textContent = c.value === '0'
      ? `Selected: Auto (Lowest Free) - $${c.dataset.fare}`
      : `Selected: ${c.dataset.label} - ${c.dataset.pos} - $${c.dataset.fare}`;
  };
  document.querySelectorAll('input[name="seat"]').forEach(r => r.addEventListener('change', updateSeat));
  updateSeat();
  document.querySelectorAll('select[data-auto-submit]').forEach(s => s.addEventListener('change', () => s.form?.submit()));

  // Live countdown on dashboard Next Departure
  document.querySelectorAll('[data-depart]').forEach(el => {
    const target = Date.parse(el.dataset.depart);
    const tick = () => {
      const diff = Math.max(0, Math.floor((target - Date.now()) / 1000));
      if (!diff) { el.textContent = 'Departed / Boarding'; return; }
      const d = Math.floor(diff / 86400), h = Math.floor((diff % 86400) / 3600);
      const m = Math.floor((diff % 3600) / 60), s = diff % 60;
      el.textContent = `${d > 0 ? d + 'd ' : ''}${h}h ${m}m ${s}s`;
    };
    tick(); setInterval(tick, 1000);
  });

  // Toasts, password toggle, PNR copy
  const bindToast = t => {
    const hide = () => t.classList.add('toast-hide');
    t.querySelector('.toast-close')?.addEventListener('click', hide);
    setTimeout(hide, 4500);
  };
  document.querySelectorAll('.toast').forEach(bindToast);
  // Password reveal (shared .pw-field / .pw-toggle)
  const initPasswordToggles = () => {
    document.querySelectorAll('.pw-field').forEach(wrap => {
      const inp = wrap.querySelector('input');
      const btn = wrap.querySelector('.pw-toggle');
      if (!inp || !btn) return;
      btn.addEventListener('click', () => {
        const show = inp.type === 'password';
        inp.type = show ? 'text' : 'password';
        btn.setAttribute('aria-pressed', show ? 'true' : 'false');
        btn.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
      });
    });
  };
  initPasswordToggles();
  document.querySelectorAll('[data-copy]').forEach(btn => btn.addEventListener('click', async () => {
    try { await navigator.clipboard.writeText(btn.dataset.copy); } catch {}
    const orig = btn.textContent; btn.textContent = '✓';
    setTimeout(() => { btn.textContent = orig; }, 1400);
    const stack = document.querySelector('.toast-stack');
    if (stack) {
      const t = document.createElement('div');
      t.className = 'toast toast-success'; t.setAttribute('role', 'status');
      t.innerHTML = '<span class="toast-body">PNR copied</span><button type="button" class="toast-close" aria-label="Dismiss">&times;</button>';
      stack.appendChild(t); bindToast(t);
    }
  }));
  document.querySelectorAll('[data-print]').forEach(btn => btn.addEventListener('click', () => window.print()));

  // Camera QR scan with jsQR (2s debounce)
  const camBtn = document.getElementById('start-cam-btn');
  const video = document.getElementById('qr-video');
  const canvas = document.getElementById('qr-canvas');
  const tokenInp = document.getElementById('scanToken');
  const scanForm = document.getElementById('scan-verify-form');
  const camStatus = document.getElementById('cam-status');
  if (camBtn && video && canvas && tokenInp && scanForm) {
    let lastScan = 0;
    camBtn.addEventListener('click', async () => {
      if (!navigator.mediaDevices?.getUserMedia || typeof window.jsQR !== 'function') {
        if (camStatus) camStatus.textContent = 'Camera or jsQR unavailable; use manual token entry.';
        return;
      }
      try {
        const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
        video.srcObject = stream; video.style.display = 'block'; await video.play();
        if (camStatus) camStatus.textContent = 'Scanning...';
        const ctx = canvas.getContext('2d');
        const loop = () => {
          if (video.readyState === video.HAVE_ENOUGH_DATA) {
            canvas.width = video.videoWidth; canvas.height = video.videoHeight;
            ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
            const code = window.jsQR(ctx.getImageData(0, 0, canvas.width, canvas.height).data, canvas.width, canvas.height);
            if (code && Date.now() - lastScan > 2000) {
              lastScan = Date.now();
              tokenInp.value = code.data;
              scanForm.submit();
              return;
            }
          }
          requestAnimationFrame(loop);
        };
        requestAnimationFrame(loop);
      } catch {
        if (camStatus) camStatus.textContent = 'Camera permission denied; use manual token entry.';
      }
    });
  }
})();
