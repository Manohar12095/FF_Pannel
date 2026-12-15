'use strict';

/* DRIP CLIENT admin dashboard. No frameworks, no external requests (CSP default-src 'self'). */

const API = '/api/v1/admin';

const state = {
  page: 1,
  pageSize: 25,
  status: '',
  q: '',
  auditPage: 1,
  keysTotal: 0,
  auditTotal: 0,
};

function el(id) {
  const node = document.getElementById(id);
  if (!node) throw new Error(`missing element #${id}`);
  return node;
}

function show(node, visible) {
  node.classList.toggle('hidden', !visible);
}

function text(value) {
  return value === null || value === undefined || value === '' ? '—' : String(value);
}

function dateTime(epochSeconds) {
  if (!epochSeconds) return 'Never';
  return new Date(epochSeconds * 1000).toLocaleString();
}

function dateOnly(epochSeconds) {
  if (!epochSeconds) return '—';
  return new Date(epochSeconds * 1000).toISOString().slice(0, 10);
}

async function api(path, options) {
  const opts = options || {};
  const hasBody = opts.body !== undefined;
  const res = await fetch(API + path, {
    method: opts.method || (hasBody ? 'POST' : 'GET'),
    credentials: 'same-origin',
    headers: {
      'X-Requested-With': 'drip-admin',
      ...(hasBody ? { 'Content-Type': 'application/json' } : {}),
    },
    body: hasBody ? JSON.stringify(opts.body) : undefined,
  });
  const raw = await res.text();
  let data = {};
  if (raw) {
    try {
      data = JSON.parse(raw);
    } catch {
      data = {};
    }
  }
  if (!res.ok) {
    const error = new Error((data && data.error && data.error.message) || `Request failed (${res.status})`);
    error.status = res.status;
    throw error;
  }
  return data;
}

let toastTimer = null;
function toast(message, isError) {
  const node = el('toast');
  node.textContent = message;
  node.classList.toggle('error', Boolean(isError));
  show(node, true);
  if (toastTimer) clearTimeout(toastTimer);
  toastTimer = setTimeout(() => show(node, false), 3600);
}

function badge(status) {
  const span = document.createElement('span');
  span.className = `badge ${status}`;
  span.textContent = status;
  return span;
}

function cell(content) {
  const td = document.createElement('td');
  if (content instanceof Node) td.appendChild(content);
  else td.textContent = text(content);
  return td;
}

function button(label, className, onClick) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = className || 'ghost';
  btn.textContent = label;
  btn.addEventListener('click', onClick);
  return btn;
}

/* ------------------------------------------------------------------ session */

async function boot() {
  try {
    const me = await api('/me');
    enterApp(me.admin);
  } catch {
    show(el('login-view'), true);
    show(el('app-view'), false);
    show(el('who'), false);
    show(el('logout'), false);
  }
}

function enterApp(admin) {
  show(el('login-view'), false);
  show(el('app-view'), true);
  show(el('who'), true);
  show(el('logout'), true);
  el('who').textContent = `Signed in as ${admin.username}`;
  refreshStats();
  loadKeys();
  loadUsers();
}

el('login-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const submit = el('login-submit');
  submit.disabled = true;
  try {
    const body = {
      username: el('login-username').value.trim(),
      password: el('login-password').value,
    };
    const result = await api('/login', { body });
    el('login-password').value = '';
    enterApp(result.admin);
  } catch (error) {
    toast(error.message, true);
  } finally {
    submit.disabled = false;
  }
});

el('logout').addEventListener('click', async () => {
  try {
    await api('/logout', { body: {} });
  } catch {
    /* ignore: the cookie is short-lived anyway */
  }
  show(el('app-view'), false);
  show(el('login-view'), true);
  show(el('who'), false);
  show(el('logout'), false);
});

/* -------------------------------------------------------------------- stats */

async function refreshStats() {
  try {
    const stats = await api('/stats');
    const container = el('stats');
    container.replaceChildren();
    const cards = [
      ['Keys', stats.keys.total],
      ['Active', stats.keys.active],
      ['Unused', stats.keys.unused],
      ['Expired', stats.keys.expired],
      ['Disabled', stats.keys.disabled],
      ['Activations (7d)', stats.activationsLast7Days],
      ['Users', stats.users],
    ];
    for (const [label, value] of cards) {
      const card = document.createElement('div');
      card.className = 'stat';
      const v = document.createElement('div');
      v.className = 'value';
      v.textContent = String(value);
      const l = document.createElement('div');
      l.className = 'label';
      l.textContent = label;
      card.append(v, l);
      container.appendChild(card);
    }
  } catch (error) {
    if (error.status === 401) return boot();
    toast(error.message, true);
  }
}

/* --------------------------------------------------------------------- keys */

async function loadKeys() {
  const params = new URLSearchParams();
  if (state.status) params.set('status', state.status);
  if (state.q) params.set('q', state.q);
  params.set('page', String(state.page));
  params.set('pageSize', String(state.pageSize));

  try {
    const data = await api(`/keys?${params.toString()}`);
    state.keysTotal = data.total;
    const body = el('keys-body');
    body.replaceChildren();
    if (!data.keys.length) {
      const tr = document.createElement('tr');
      const td = cell('No keys yet. Use “Generate keys”.');
      td.colSpan = 7;
      td.className = 'muted';
      tr.appendChild(td);
      body.appendChild(tr);
    }
    for (const key of data.keys) {
      const tr = document.createElement('tr');
      tr.append(
        cell(key.keyPrefix),
        cell(badge(key.status)),
        cell(`${key.devicesUsed}/${key.maxDevices}`),
        cell(key.userDisplayName || key.userId || '—'),
        cell(dateTime(key.expiresAt)),
        cell(dateOnly(key.createdAt)),
      );
      const actions = document.createElement('td');
      const open = button('Manage', 'ghost', () => openDetail(key.id));
      actions.appendChild(open);
      tr.appendChild(actions);
      body.appendChild(tr);
    }
    const pages = Math.max(1, Math.ceil(state.keysTotal / state.pageSize));
    el('keys-page-info').textContent = `Page ${state.page} of ${pages} · ${state.keysTotal} keys`;
    el('keys-prev').disabled = state.page <= 1;
    el('keys-next').disabled = state.page >= pages;
  } catch (error) {
    if (error.status === 401) return boot();
    toast(error.message, true);
  }
}

el('filter-apply').addEventListener('click', () => {
  state.status = el('filter-status').value;
  state.q = el('filter-q').value.trim();
  state.page = 1;
  loadKeys();
});

el('keys-prev').addEventListener('click', () => {
  if (state.page > 1) {
    state.page -= 1;
    loadKeys();
  }
});

el('keys-next').addEventListener('click', () => {
  state.page += 1;
  loadKeys();
});

/* ----------------------------------------------------------------- generate */

el('open-generate').addEventListener('click', () => {
  el('generate-dialog').showModal();
});

el('gen-expiry-mode').addEventListener('change', () => {
  const mode = el('gen-expiry-mode').value;
  show(el('gen-duration-field'), mode === 'duration');
  show(el('gen-date-field'), mode === 'date');
});

el('generate-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const mode = el('gen-expiry-mode').value;
  const body = {
    count: Number(el('gen-count').value),
    maxDevices: Number(el('gen-max-devices').value),
    note: el('gen-note').value.trim() || null,
  };
  const userId = el('gen-user').value.trim();
  if (userId) body.userId = Number(userId);
  if (mode === 'duration') body.durationDays = Number(el('gen-duration').value);
  if (mode === 'date') {
    const when = el('gen-date').value;
    if (!when) {
      toast('Pick a date or choose another expiry mode.', true);
      return;
    }
    body.expiresAt = Math.floor(new Date(when).getTime() / 1000);
  }
  try {
    const result = await api('/keys', { body });
    el('generate-dialog').close();
    el('result-keys').textContent = result.keys.map((key) => key.key).join('\n');
    el('result-dialog').showModal();
    refreshStats();
    loadKeys();
  } catch (error) {
    toast(error.message, true);
  }
});

el('copy-keys').addEventListener('click', async () => {
  const value = el('result-keys').textContent || '';
  try {
    await navigator.clipboard.writeText(value);
    toast('Copied to clipboard.');
  } catch {
    toast('Copy failed — select the text and copy manually.', true);
  }
});

/* ------------------------------------------------------------------- detail */

async function openDetail(id) {
  try {
    const data = await api(`/keys/${id}`);
    const key = data.key;
    const body = el('detail-body');
    body.replaceChildren();

    const head = document.createElement('p');
    head.className = 'mono';
    head.textContent = `${key.keyPrefix} · ${key.status} · ${key.devicesUsed}/${key.maxDevices} devices · expires ${dateTime(key.expiresAt)}`;
    body.appendChild(head);

    const table = document.createElement('table');
    const thead = document.createElement('thead');
    const headRow = document.createElement('tr');
    for (const label of ['Device', 'First seen', 'Last seen', '']) {
      const th = document.createElement('th');
      th.textContent = label;
      headRow.appendChild(th);
    }
    thead.appendChild(headRow);
    table.appendChild(thead);

    const tbody = document.createElement('tbody');
    if (!data.devices.length) {
      const tr = document.createElement('tr');
      const td = cell('No devices bound yet.');
      td.colSpan = 4;
      td.className = 'muted';
      tr.appendChild(td);
      tbody.appendChild(tr);
    }
    for (const device of data.devices) {
      const tr = document.createElement('tr');
      tr.append(
        cell(device.deviceLabel || 'Unknown device'),
        cell(dateOnly(device.firstSeenAt)),
        cell(dateTime(device.lastSeenAt)),
      );
      const actions = document.createElement('td');
      actions.appendChild(
        button('Remove', 'danger', async () => {
          try {
            await api(`/keys/${id}/devices/${device.id}`, { method: 'DELETE' });
            toast('Device removed.');
            openDetail(id);
            loadKeys();
          } catch (error) {
            toast(error.message, true);
          }
        }),
      );
      tr.appendChild(actions);
      tbody.appendChild(tr);
    }
    table.appendChild(tbody);
    body.appendChild(table);

    const controls = document.createElement('div');
    controls.className = 'row';
    controls.style.marginTop = '14px';

    const toggleField = document.createElement('div');
    toggleField.className = 'field';
    toggleField.appendChild(
      button(key.enabled ? 'Disable key' : 'Enable key', 'ghost', async () => {
        try {
          await api(`/keys/${id}`, { body: { enabled: !key.enabled } });
          toast(key.enabled ? 'Key disabled.' : 'Key enabled.');
          openDetail(id);
          loadKeys();
          refreshStats();
        } catch (error) {
          toast(error.message, true);
        }
      }),
    );
    controls.appendChild(toggleField);

    const resetField = document.createElement('div');
    resetField.className = 'field';
    resetField.appendChild(
      button('Reset all devices', 'ghost', async () => {
        try {
          await api(`/keys/${id}/devices/reset`, { body: {} });
          toast('All devices unbound.');
          openDetail(id);
          loadKeys();
        } catch (error) {
          toast(error.message, true);
        }
      }),
    );
    controls.appendChild(resetField);

    const extendField = document.createElement('div');
    extendField.className = 'field';
    const extendLabel = document.createElement('label');
    extendLabel.textContent = 'Set expiry (days from now)';
    const extendInput = document.createElement('input');
    extendInput.type = 'number';
    extendInput.min = '1';
    extendInput.max = '3650';
    extendInput.placeholder = '30';
    extendField.append(extendLabel, extendInput);
    const extendButton = button('Apply', 'ghost', async () => {
      const days = Number(extendInput.value);
      if (!days) {
        toast('Enter a number of days.', true);
        return;
      }
      try {
        await api(`/keys/${id}`, { body: { durationDays: days } });
        toast(`Expiry set to ${days} days.`);
        openDetail(id);
        loadKeys();
      } catch (error) {
        toast(error.message, true);
      }
    });
    extendField.appendChild(extendButton);
    controls.appendChild(extendField);

    const assignField = document.createElement('div');
    assignField.className = 'field';
    const assignLabel = document.createElement('label');
    assignLabel.textContent = 'Assign user id';
    const assignInput = document.createElement('input');
    assignInput.type = 'number';
    assignInput.min = '1';
    assignInput.placeholder = key.userId || 'e.g. 3';
    assignField.append(assignLabel, assignInput);
    assignField.appendChild(
      button('Assign', 'ghost', async () => {
        const userId = assignInput.value.trim();
        try {
          await api(`/keys/${id}`, { body: { userId: userId ? Number(userId) : null } });
          toast('User updated.');
          openDetail(id);
          loadKeys();
        } catch (error) {
          toast(error.message, true);
        }
      }),
    );
    controls.appendChild(assignField);
    body.appendChild(controls);

    el('detail-dialog').showModal();
  } catch (error) {
    toast(error.message, true);
  }
}

/* -------------------------------------------------------------------- users */

async function loadUsers() {
  try {
    const data = await api('/users');
    const body = el('users-body');
    body.replaceChildren();
    if (!data.users.length) {
      const tr = document.createElement('tr');
      const td = cell('No users yet.');
      td.colSpan = 5;
      td.className = 'muted';
      tr.appendChild(td);
      body.appendChild(tr);
    }
    for (const user of data.users) {
      const tr = document.createElement('tr');
      tr.append(
        cell(user.id),
        cell(user.displayName),
        cell(user.contact),
        cell(user.notes),
        cell(dateOnly(user.createdAt)),
      );
      body.appendChild(tr);
    }
  } catch (error) {
    toast(error.message, true);
  }
}

el('user-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  try {
    await api('/users', {
      body: {
        displayName: el('user-name').value.trim(),
        contact: el('user-contact').value.trim() || null,
        notes: el('user-notes').value.trim() || null,
      },
    });
    el('user-name').value = '';
    el('user-contact').value = '';
    el('user-notes').value = '';
    toast('User added.');
    loadUsers();
    refreshStats();
  } catch (error) {
    toast(error.message, true);
  }
});

/* -------------------------------------------------------------------- audit */

async function loadAudit() {
  try {
    const data = await api(`/audit?page=${state.auditPage}`);
    state.auditTotal = data.total;
    const body = el('audit-body');
    body.replaceChildren();
    if (!data.entries.length) {
      const tr = document.createElement('tr');
      const td = cell('No audit entries yet.');
      td.colSpan = 6;
      td.className = 'muted';
      tr.appendChild(td);
      body.appendChild(tr);
    }
    for (const entry of data.entries) {
      const tr = document.createElement('tr');
      tr.append(
        cell(dateTime(entry.createdAt)),
        cell(entry.adminId),
        cell(entry.action),
        cell(`${text(entry.targetType)} ${text(entry.targetId)}`),
        cell(entry.ip),
        cell(entry.detail),
      );
      body.appendChild(tr);
    }
    const pages = Math.max(1, Math.ceil(state.auditTotal / 50));
    el('audit-page-info').textContent = `Page ${state.auditPage} of ${pages} · ${state.auditTotal} entries`;
    el('audit-prev').disabled = state.auditPage <= 1;
    el('audit-next').disabled = state.auditPage >= pages;
  } catch (error) {
    toast(error.message, true);
  }
}

el('audit-prev').addEventListener('click', () => {
  if (state.auditPage > 1) {
    state.auditPage -= 1;
    loadAudit();
  }
});

el('audit-next').addEventListener('click', () => {
  state.auditPage += 1;
  loadAudit();
});

/* --------------------------------------------------------------------- tabs */

document.querySelectorAll('.tab').forEach((tab) => {
  tab.addEventListener('click', () => {
    document.querySelectorAll('.tab').forEach((other) => other.classList.remove('active'));
    tab.classList.add('active');
    const name = tab.dataset.tab;
    show(el('tab-keys'), name === 'keys');
    show(el('tab-users'), name === 'users');
    show(el('tab-audit'), name === 'audit');
    if (name === 'audit') loadAudit();
    if (name === 'users') loadUsers();
    if (name === 'keys') loadKeys();
  });
});

document.querySelectorAll('[data-close]').forEach((btn) => {
  btn.addEventListener('click', () => {
    const dialog = el(btn.dataset.close);
    if (dialog) dialog.close();
  });
});

boot();
