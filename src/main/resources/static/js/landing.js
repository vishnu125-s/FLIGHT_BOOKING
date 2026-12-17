(() => {
  const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const card = document.querySelector('[data-bp-tilt]');
  const clouds = document.querySelectorAll('[data-cloud-depth]');

  if (!reduced) {
    if (card) {
      card.addEventListener('pointermove', e => {
        const r = card.getBoundingClientRect();
        const rx = -((e.clientY - r.top) / r.height - 0.5) * 6;
        const ry = ((e.clientX - r.left) / r.width - 0.5) * 6;
        card.style.setProperty('--rx', `${rx.toFixed(2)}deg`);
        card.style.setProperty('--ry', `${ry.toFixed(2)}deg`);
      });
      card.addEventListener('pointerleave', () => {
        card.style.setProperty('--rx', '0deg');
        card.style.setProperty('--ry', '0deg');
      });
    }

    if (clouds.length) {
      window.addEventListener('pointermove', e => {
        const nx = e.clientX / window.innerWidth - 0.5;
        const ny = e.clientY / window.innerHeight - 0.5;
        clouds.forEach(c => {
          const d = parseFloat(c.dataset.cloudDepth) || 12;
          c.style.setProperty('--px', `${(nx * d).toFixed(1)}px`);
          c.style.setProperty('--py', `${(ny * d * 0.65).toFixed(1)}px`);
        });
      }, { passive: true });
    }
  }

  const enterBtn = document.querySelector('.enter-btn');
  if (enterBtn) {
    enterBtn.addEventListener('pointerdown', e => {
      if (reduced) return;
      const s = document.createElement('span');
      const r = enterBtn.getBoundingClientRect();
      const d = Math.max(r.width, r.height);
      s.className = 'btn-ripple';
      s.style.width = s.style.height = `${d}px`;
      s.style.left = `${e.clientX - r.left - d / 2}px`;
      s.style.top = `${e.clientY - r.top - d / 2}px`;
      enterBtn.appendChild(s);
      setTimeout(() => s.remove(), 460);
    });

    enterBtn.addEventListener('click', e => {
      if (reduced || e.metaKey || e.ctrlKey || e.shiftKey) return;
      e.preventDefault();
      document.body.classList.add('is-taking-off');
      setTimeout(() => { window.location.href = enterBtn.href; }, 600);
    });
  }
})();
