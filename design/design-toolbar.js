/* Absence Record — Design Inspector Toolbar, I18n & State Switcher */

const DEVICE_SPECS = {
  phone: {
    diagonal: '6.5"',
    dpi: 407,
    densityText: '2.54x',
    widthPx: 1080,
    heightPx: 2400,
    widthDp: 425,
    heightDp: 943
  },
  tablet: {
    diagonal: '10.5"',
    dpi: 320,
    densityText: '2.0x',
    widthPx: 1600,
    heightPx: 2560,
    widthDp: 800,
    heightDp: 1280
  }
};

const ZOOM_MIN = 40;
const ZOOM_MAX = 150;
const ZOOM_STEP = 5;
const ZOOM_DEFAULT = 100;

const SVG_ICONS = {
  add: `<svg viewBox="0 0 960 960"><path d="M440,520L200,520L200,440L440,440L440,200L520,200L520,440L760,440L760,520L520,520L520,760L440,760L440,520Z"/></svg>`,
  arrow_drop_down: `<svg viewBox="0 0 24 24"><path d="M7,10l5,5 5,-5z"/></svg>`,
  check: `<svg viewBox="0 0 960 960"><path d="M382,720L154,492L211,435L382,606L749,239L806,296L382,720Z"/></svg>`,
  chevron_left: `<svg viewBox="0 0 960 960"><path d="M560,720L320,480L560,240L616,296L432,480L616,664L560,720Z"/></svg>`,
  chevron_right: `<svg viewBox="0 0 960 960"><path d="M504,480L320,296L376,240L616,480L376,720L320,664L504,480Z"/></svg>`,
  close: `<svg viewBox="0 0 960 960"><path d="M256,760L200,704L424,480L200,256L256,200L480,424L704,200L760,256L536,480L760,704L704,760L480,536L256,760Z"/></svg>`,
  delete: `<svg viewBox="0 0 960 960"><path d="M280,840Q247,840 223.5,816.5Q200,793 200,760L200,240L160,240L160,160L360,160L360,120L600,120L600,160L800,160L800,240L760,240L760,760Q760,793 736.5,816.5Q713,840 680,840L280,840ZM680,240L280,240L280,760L680,760L680,240ZM360,680L440,680L440,320L360,320L360,680ZM520,680L600,680L600,320L520,320L520,680Z"/></svg>`,
  edit: `<svg viewBox="0 0 24 24"><path d="M17,3a2.828,2.828 0,1 1,4 4L7.5,20.5 2,22l1.5,-5.5L17,3z" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M15,5l4,4" stroke-width="1.5" stroke-opacity="0.5" stroke-linecap="round" stroke-linejoin="round"/></svg>`,
  expand_more: `<svg viewBox="0 0 960 960"><path d="M480,640L240,400l56,-56l184,184l184,-184l56,56l-240,240Z"/></svg>`,
  file_upload: `<svg viewBox="0 0 24 24"><path d="M18,15v3H6v-3H4v3c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2v-3h-2zM7,9l1.41,1.41L11,7.83V16h2V7.83l2.59,2.58L17,9l-5,-5l-5,5z"/></svg>`,
  filter: `<svg viewBox="0 0 24 24"><path d="M10,18h4v-2h-4v2zM3,6v2h18V6H3zm3,7h12v-2H6v2z"/></svg>`,
  keyboard: `<svg viewBox="0 0 24 24"><path d="M20,5H4C2.9,5,2.01,5.9,2.01,7L2,17c0,1.1,0.9,2,2,2h16c1.1,0,2-0.9,2-2V7C22,5.9,21.1,5,20,5z M11,8h2v2h-2V8z M11,11h2v2h-2V11z M8,8h2v2H8V8z M8,11h2v2H8V11z M7,13H5v-2h2V13z M7,10H5V8h2V10z M16,17H8v-2h8V17z M16,13h-2v-2h2V13z M16,10h-2V8h2V10z M19,13h-2v-2h2V13z M19,10h-2V8h2V10z"/></svg>`,
  more_vert: `<svg viewBox="0 0 24 24"><path d="M12,8c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zm0,2c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zm0,6c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z"/></svg>`,
  person: `<svg viewBox="0 0 960 960"><path d="M480,-480q-66,0 -113,-47t-47,-113q0,-66 47,-113t113,-47q66,0 113,47t47,113q0,66 -47,113t-113,47ZM160,-160v-112q0,-34 17.5,-62.5T224,-378q62,-31 126,-46.5T480,-440q66,0 130,15.5T736,-378q29,15 46.5,43.5T800,-272v112H160Z"/></svg>`,
  person_remove: `<svg viewBox="0 0 24 24"><path d="M15,12a4,4 0,1 0,-4 -4a4,4 0,0 0,4 4zM15,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M20,14v6" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>`,
  schedule: `<svg viewBox="0 0 960 960"><path d="M614,670l56,-56 -150,-150V280h-80v216l174,174ZM480,880q-83,0 -156,-31.5T197,763q-54,-54 -85.5,-127T80,480q0,-83 31.5,-156T197,197q54,-54 127,-85.5T480,80q83,0 156,31.5T763,197q54,54 85.5,127T880,480q0,83 -31.5,156T763,763q-54,54 -127,85.5T480,880Zm0,-80q134,0 227,-93t93,-227q0,-134 -93,-227t-227,-93q-134,0 -227,93t-93,227q0,134 93,227t227,93Z"/></svg>`,
  search: `<svg viewBox="0 0 24 24"><path d="M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z"/></svg>`,
  select_all: `<svg viewBox="0 0 24 24"><path d="M3,5h2L5,3c-1.1,0 -2,0.9 -2,2zM3,13h2v-2L3,11v2zM7,21h2v-2L7,19v2zM3,9h2L5,7L3,7v2zM13,3h-2v2h2L13,3zM19,3v2h2c0,-1.1 -0.9,-2 -2,-2zM5,21v-2L3,19c0,1.1 0.9,2 2,2zM3,17h2v-2L3,15v2zM9,3L7,3v2h2L9,3zM11,21h2v-2h-2v2zM19,13h2v-2h-2v2zM19,21c1.1,0 2,-0.9 2,-2h-2v2zM19,9h2L21,7h-2v2zM15,21h2v-2h-2v2zM15,3h-2v2h2L15,3zM7,17h10L17,7L7,7v10zM9,9h6v6L9,15L9,9z"/></svg>`,
  share: `<svg viewBox="0 0 960 960"><path d="M680,880Q630,880 595,845Q560,810 560,760Q560,754 563,732L282,568Q266,583 245,591.5Q224,600 200,600Q150,600 115,565Q80,530 80,480Q80,430 115,395Q150,360 200,360Q224,360 245,368.5Q266,377 282,392L563,228Q561,221 560.5,214.5Q560,208 560,200Q560,150 595,115Q630,80 680,80Q730,80 765,115Q800,150 800,200Q800,250 765,285Q730,320 680,320Q656,320 635,311.5Q614,303 598,288L317,452Q319,459 319.5,465.5Q320,472 320,480Q320,488 319.5,494.5Q319,501 317,508L598,672Q614,657 635,648.5Q656,640 680,640Q730,640 765,675Q800,710 800,760Q800,810 765,845Q730,880 680,880ZM680,800Q697,800 708.5,788.5Q720,777 720,760Q720,743 708.5,731.5Q697,720 680,720Q663,720 651.5,731.5Q640,743 640,760Q640,777 651.5,788.5Q663,800 680,800ZM200,520Q217,520 228.5,508.5Q240,497 240,480Q240,463 228.5,451.5Q217,440 200,440Q183,440 171.5,451.5Q160,463 160,480Q160,497 171.5,508.5Q183,520 200,520ZM680,240Q697,240 708.5,228.5Q720,217 720,200Q720,183 708.5,171.5Q697,160 680,160Q663,160 651.5,171.5Q640,183 640,200Q640,217 651.5,228.5Q663,240 680,240Z"/></svg>`,
  sort: `<svg viewBox="0 0 24 24"><path d="M3,18h6v-2H3v2zM3,6v2h18V6H3zM3,13h12v-2H3v2z"/></svg>`,
  swap_horiz: `<svg viewBox="0 0 24 24"><path d="M6.99,11L3,15l3.99,4v-3H14v-2H6.99v-3zM21,9l-3.99,-4v3H10v2h7.01v3L21,9z"/></svg>`,
  warning: `<svg viewBox="0 0 960 960"><path d="M40,840L480,80L920,840L40,840ZM178,760L782,760L480,240L178,760ZM480,720Q497,720 508.5,708.5Q520,697 520,680Q520,663 508.5,651.5Q497,640 480,640Q463,640 451.5,651.5Q440,663 440,680Q440,697 451.5,708.5Q463,720 480,720ZM440,600L520,600L520,400L440,400L440,600Z"/></svg>`
};

function injectIcons() {
  document.querySelectorAll('[data-icon]').forEach(el => {
    const name = el.dataset.icon;
    if (SVG_ICONS[name]) {
      el.innerHTML = SVG_ICONS[name];
      if (name === 'edit' || name === 'person_remove') el.classList.add('is-stroke');
      if (['chevron_left', 'chevron_right', 'expand_more'].includes(name)) {
        el.classList.add('auto-mirror');
      }
      el.setAttribute('aria-hidden', 'true');
    }
  });
}

function getPref(key, fallback) {
  const urlVal = new URLSearchParams(window.location.search).get(key);
  if (urlVal) return urlVal;
  return localStorage.getItem(`ar_design_${key}`) || fallback;
}

function setPref(key, value) {
  localStorage.setItem(`ar_design_${key}`, value);
}

function normalizeZoom(raw) {
  const n = Number(raw);
  if (!Number.isFinite(n)) return ZOOM_DEFAULT;
  return Math.round(Math.min(ZOOM_MAX, Math.max(ZOOM_MIN, n)));
}

function ensureZoomWrap(frame) {
  if (frame.parentElement && frame.parentElement.classList.contains('device-zoom-wrap')) {
    return frame.parentElement;
  }
  const wrap = document.createElement('div');
  wrap.className = 'device-zoom-wrap';
  frame.parentElement.insertBefore(wrap, frame);
  wrap.appendChild(frame);
  return wrap;
}

function initZoomControl() {
  if (!document.querySelector('.device-frame')) return;
  const controls = document.querySelector('.inspector-controls');
  if (!controls || controls.querySelector('.ctrl-zoom')) return;

  const group = document.createElement('div');
  group.className = 'ctrl-group ctrl-zoom';
  group.setAttribute('role', 'group');
  group.setAttribute('aria-label', 'Device zoom');

  const label = document.createElement('span');
  label.className = 'ctrl-zoom-label';
  label.dataset.en = 'Zoom';
  label.dataset.ar = 'تكبير';
  label.textContent = 'Zoom';

  const slider = document.createElement('input');
  slider.type = 'range';
  slider.className = 'ctrl-zoom-slider';
  slider.min = String(ZOOM_MIN);
  slider.max = String(ZOOM_MAX);
  slider.step = String(ZOOM_STEP);
  slider.value = String(ZOOM_DEFAULT);
  slider.setAttribute('aria-label', 'Zoom level');
  slider.setAttribute('data-zoom-slider', '');

  const resetBtn = document.createElement('button');
  resetBtn.type = 'button';
  resetBtn.className = 'ctrl-btn ctrl-zoom-value';
  resetBtn.title = 'Reset zoom to 100%';
  resetBtn.setAttribute('aria-label', 'Reset zoom to 100%');
  resetBtn.setAttribute('data-zoom-reset', '');
  resetBtn.textContent = `${ZOOM_DEFAULT}%`;

  slider.addEventListener('input', () => {
    setPref('zoom', slider.value);
    applyEnvironment();
  });
  slider.addEventListener('dblclick', () => {
    setPref('zoom', String(ZOOM_DEFAULT));
    applyEnvironment();
  });
  resetBtn.addEventListener('click', () => {
    setPref('zoom', String(ZOOM_DEFAULT));
    applyEnvironment();
  });

  group.append(label, slider, resetBtn);
  controls.appendChild(group);
}

function applyEnvironment() {
  const theme = getPref('theme', 'light');
  const lang = getPref('lang', 'en');
  const rawDevice = getPref('device', 'phone');
  const device = rawDevice === 'tablet' ? 'tablet' : 'phone';
  const rawOrient = getPref('orient', 'portrait');
  const orient = rawOrient === 'landscape' ? 'landscape' : 'portrait';
  const scale = getPref('scale', '1');
  const zoomPct = normalizeZoom(getPref('zoom', String(ZOOM_DEFAULT)));

  document.documentElement.setAttribute('data-theme', theme);
  document.documentElement.setAttribute('lang', lang);
  document.documentElement.setAttribute('dir', lang === 'ar' ? 'rtl' : 'ltr');
  document.documentElement.style.setProperty('--font-scale', scale);

  // Swap bilingual strings
  document.querySelectorAll('[data-en]').forEach(el => {
    const text = el.dataset[lang] ?? el.dataset.en;
    if (el.tagName === 'INPUT') {
      el.placeholder = text;
    } else {
      el.textContent = text;
    }
  });

  // Update frame device, orientation & zoom
  const frame = document.querySelector('.device-frame');
  if (frame) {
    frame.setAttribute('data-device', device);
    frame.setAttribute('data-orient', orient);

    const wrap = ensureZoomWrap(frame);
    const zoomScale = zoomPct / 100;
    frame.style.setProperty('--device-zoom', String(zoomScale));
    wrap.style.inlineSize = `${Math.round(frame.offsetWidth * zoomScale)}px`;
    wrap.style.blockSize = `${Math.round(frame.offsetHeight * zoomScale)}px`;

    const zoomSlider = document.querySelector('[data-zoom-slider]');
    if (zoomSlider) zoomSlider.value = String(zoomPct);
    const zoomReset = document.querySelector('[data-zoom-reset]');
    if (zoomReset) {
      zoomReset.textContent = `${zoomPct}%`;
      zoomReset.classList.toggle('is-modified', zoomPct !== ZOOM_DEFAULT);
    }

    const spec = DEVICE_SPECS[device];
    const controls = document.querySelector('.inspector-controls');
    if (controls) {
      let badge = controls.querySelector('[data-device-spec]');
      if (!badge) {
        badge = document.createElement('span');
        badge.className = 'device-spec-badge';
        badge.setAttribute('data-device-spec', '');
        controls.appendChild(badge);
      }
      if (orient === 'landscape') {
        badge.textContent = `${spec.diagonal} · ${spec.dpi} dpi · ${spec.heightDp}×${spec.widthDp} dp`;
        badge.title = `${spec.heightPx}×${spec.widthPx} px @ ${spec.dpi} dpi (${spec.densityText} density) — exact inner viewport`;
      } else {
        badge.textContent = `${spec.diagonal} · ${spec.dpi} dpi · ${spec.widthDp}×${spec.heightDp} dp`;
        badge.title = `${spec.widthPx}×${spec.heightPx} px @ ${spec.dpi} dpi (${spec.densityText} density) — exact inner viewport`;
      }
    }
  }

  // Update toolbar pressed states
  document.querySelectorAll('[data-ctrl]').forEach(btn => {
    const [k, v] = btn.dataset.ctrl.split('=');
    const current = { theme, lang, device, orient, scale }[k];
    btn.setAttribute('aria-pressed', String(current === v));
  });
}

function initStateSwitcher() {
  const stateButtons = document.querySelectorAll('[data-switch-state]');
  const panels = document.querySelectorAll('[data-state-panel]');
  if (!stateButtons.length || !panels.length) return;

  function selectState(target) {
    stateButtons.forEach(btn => {
      btn.classList.toggle('is-active', btn.dataset.switchState === target);
    });
    panels.forEach(panel => {
      panel.classList.toggle('is-visible', panel.dataset.statePanel === target);
    });
  }

  stateButtons.forEach(btn => {
    btn.addEventListener('click', () => selectState(btn.dataset.switchState));
  });

  const requestedState = new URLSearchParams(window.location.search).get('state');
  if (requestedState && document.querySelector(`[data-state-panel="${requestedState}"]`)) {
    selectState(requestedState);
  }
}

function openModalClean(dlg) {
  if (!dlg || typeof dlg.showModal !== 'function') return;
  dlg.showModal();
  if (document.activeElement && dlg.contains(document.activeElement)) {
    document.activeElement.blur();
  }
}

function initDialogTriggers() {
  document.querySelectorAll('[data-open-dialog]').forEach(btn => {
    btn.addEventListener('click', () => {
      openModalClean(document.getElementById(btn.dataset.openDialog));
    });
  });

  const requestedDialog = new URLSearchParams(window.location.search).get('dialog');
  if (requestedDialog) {
    openModalClean(document.getElementById(requestedDialog));
  }

  document.querySelectorAll('[data-switch-dialog]').forEach(btn => {
    btn.addEventListener('click', () => {
      const current = btn.closest('dialog');
      const target = document.getElementById(btn.dataset.switchDialog);
      if (current && current.open) current.close();
      openModalClean(target);
    });
  });

  // Light-dismiss fallback for browsers without closedby="any"
  if (!('closedBy' in HTMLDialogElement.prototype)) {
    document.querySelectorAll('dialog[closedby="any"]').forEach(dialog => {
      dialog.addEventListener('click', (e) => {
        if (e.target !== dialog) return;
        const r = dialog.getBoundingClientRect();
        const inside = r.top <= e.clientY && e.clientY <= r.bottom && r.left <= e.clientX && e.clientX <= r.right;
        if (!inside) dialog.close();
      });
    });
  }
}

document.addEventListener('DOMContentLoaded', () => {
  injectIcons();
  initZoomControl();
  applyEnvironment();
  initStateSwitcher();
  initDialogTriggers();

  document.querySelectorAll('[data-ctrl]').forEach(btn => {
    btn.addEventListener('click', () => {
      const [k, v] = btn.dataset.ctrl.split('=');
      setPref(k, v);
      applyEnvironment();
    });
  });
});
