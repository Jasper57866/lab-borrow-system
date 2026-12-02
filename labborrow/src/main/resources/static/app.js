/* =========================================================
   LabBorrow 前端逻辑（原生 JS，无构建步骤）
   - 所有请求走同源 /api/**，自动带上 Bearer token
   - 后端统一返回 { code, message, data, traceId }，code !== 'OK' 视为业务失败
   ========================================================= */
(() => {
  'use strict';

  /* ------------------------------ 常量 ------------------------------ */

  const TOKEN_KEY = 'labb.token';
  const USER_KEY = 'labb.user';

  const EQUIP_STATUS = {
    AVAILABLE: { label: '可借用', cls: 'ok' },
    MAINTENANCE: { label: '维修中', cls: 'warn' },
    SCRAPPED: { label: '已报废', cls: 'off' },
  };

  const REQUEST_STATE = {
    PENDING: { label: '待审批', cls: 'warn' },
    APPROVED: { label: '已通过', cls: 'info' },
    BORROWED: { label: '借用中', cls: 'accent' },
    RETURNED: { label: '已归还', cls: 'ok' },
    REJECTED: { label: '已驳回', cls: 'danger' },
    CANCELLED: { label: '已取消', cls: 'off' },
  };

  const VIEW_META = {
    equipment: { title: '设备库', sub: '浏览实验室可借用设备，按状态筛选并提交借用申请' },
    mine: { title: '我的借用', sub: '查看申请进度，取件、归还或取消' },
    admin: { title: '审批中心', sub: '处理待审批的借用申请' },
  };

  const ICON_SEARCH = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>';
  const ICON_EMPTY = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"><path d="M3 7.5 12 3l9 4.5v9L12 21l-9-4.5z"/><path d="M3 7.5 12 12l9-4.5M12 12v9"/></svg>';

  /* ------------------------------ 工具 ------------------------------ */

  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const pad = (n) => String(n).padStart(2, '0');

  const debounce = (fn, ms = 320) => {
    let timer;
    return (...args) => { clearTimeout(timer); timer = setTimeout(() => fn(...args), ms); };
  };

  function fmtDateTime(value) {
    if (!value) return '—';
    const d = new Date(String(value).replace(' ', 'T'));
    if (Number.isNaN(d.getTime())) return String(value);
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
  }

  function toInputValue(date) {
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
  }

  const hoursFromNowInput = (h) => toInputValue(new Date(Date.now() + h * 3600 * 1000));

  /* ------------------------------ 会话 ------------------------------ */

  const session = {
    get token() { return localStorage.getItem(TOKEN_KEY) || ''; },
    set token(v) { v ? localStorage.setItem(TOKEN_KEY, v) : localStorage.removeItem(TOKEN_KEY); },
    get user() {
      try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null'); } catch { return null; }
    },
    set user(v) { v ? localStorage.setItem(USER_KEY, JSON.stringify(v)) : localStorage.removeItem(USER_KEY); },
    clear() { localStorage.removeItem(TOKEN_KEY); localStorage.removeItem(USER_KEY); },
  };

  /** 从 JWT 里读 payload 用于展示（只解码、不校验签名） */
  function decodeJwt(token) {
    try {
      const part = String(token).split('.')[1] || '';
      const b64 = part.replace(/-/g, '+').replace(/_/g, '/');
      const bin = atob(b64);
      const json = decodeURIComponent(Array.from(bin).map((c) => '%' + c.charCodeAt(0).toString(16).padStart(2, '0')).join(''));
      return JSON.parse(json);
    } catch { return null; }
  }

  /* ------------------------------ 请求层 ------------------------------ */

  class ApiError extends Error {
    constructor(message, code) { super(message); this.name = 'ApiError'; this.code = code; }
  }

  async function api(path, { method = 'GET', body } = {}) {
    const headers = {};
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (session.token) headers['Authorization'] = 'Bearer ' + session.token;

    let res;
    try {
      res = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch {
      throw new ApiError('网络异常，请确认后端服务已启动', 'NETWORK');
    }

    let payload = null;
    try { payload = await res.json(); } catch { /* 非 JSON 响应 */ }

    if (!res.ok) {
      throw new ApiError((payload && payload.message) || `请求失败（HTTP ${res.status}）`, (payload && payload.code) || `HTTP_${res.status}`);
    }
    if (payload && payload.code && payload.code !== 'OK') {
      throw new ApiError(payload.message || '操作失败', payload.code);
    }
    return payload ? payload.data : null;
  }

  /* ------------------------------ 提示 ------------------------------ */

  function toast(message, type = 'ok') {
    const root = $('#toast-root');
    const el = document.createElement('div');
    el.className = `toast toast--${type === 'err' ? 'err' : 'ok'}`;
    el.innerHTML = `<span>${type === 'err' ? '⚠️' : '✅'}</span><span>${esc(message)}</span>`;
    root.appendChild(el);
    setTimeout(() => {
      el.classList.add('toast--out');
      setTimeout(() => el.remove(), 220);
    }, 3200);
  }

  /* ------------------------------ 弹窗 ------------------------------ */

  function openModal(html, setup) {
    const root = $('#modal-root');
    root.innerHTML = `
      <div class="modal" role="dialog" aria-modal="true">
        <div class="modal__backdrop" data-close></div>
        <div class="modal__card">${html}</div>
      </div>`;

    const onKey = (e) => { if (e.key === 'Escape') close(); };
    function close() {
      root.innerHTML = '';
      document.removeEventListener('keydown', onKey);
    }
    document.addEventListener('keydown', onKey);
    $$('[data-close]', root).forEach((el) => el.addEventListener('click', close));
    if (setup) setup(close, root);

    const first = $('input, textarea, select', root);
    if (first) setTimeout(() => first.focus(), 40);
    return close;
  }

  function confirmDialog({ title, desc, okText = '确定', danger = false }) {
    return new Promise((resolve) => {
      openModal(`
        <header class="modal__head">
          <h3>${esc(title)}</h3>
          <button class="icon-btn" type="button" data-close aria-label="关闭">✕</button>
        </header>
        <div class="modal__body"><p style="margin:0;color:var(--muted)">${esc(desc)}</p></div>
        <footer class="modal__foot">
          <button class="btn btn--ghost" type="button" data-close>取消</button>
          <button class="btn ${danger ? 'btn--danger' : 'btn--primary'}" type="button" id="cf-ok">${esc(okText)}</button>
        </footer>`, (close, root) => {
        $('#cf-ok', root).addEventListener('click', () => { close(); resolve(true); });
        root.addEventListener('click', (e) => { if (e.target.closest('[data-close]')) resolve(false); });
        document.addEventListener('keydown', (e) => { if (e.key === 'Escape') resolve(false); }, { once: true });
      });
    });
  }

  /* ------------------------------ 界面状态 ------------------------------ */

  const state = {
    view: 'equipment',
    equip: { keyword: '', status: '', page: 1, size: 9, items: [] },
    mine: { filter: '', items: [] },
    admin: { state: 'PENDING', page: 1, size: 10, total: 0, items: [] },
  };

  /* ------------------------------ 登录 ------------------------------ */

  function paintUser() {
    const user = session.user || { username: 'stu_a', role: 'STUDENT' };
    $('#user-name').textContent = user.username || 'stu_a';
    $('#user-role').textContent = user.role || 'STUDENT';
    $('#user-avatar').textContent = (user.username || 'S').slice(0, 1).toUpperCase();
  }

  function showLogin() {
    $('#app').classList.add('hidden');
    $('#login').classList.remove('hidden');
    $('#lg-error').hidden = true;
  }

  function showApp() {
    $('#login').classList.add('hidden');
    $('#app').classList.remove('hidden');
    paintUser();
  }

  function saveSession(loginData) {
    session.token = loginData.accessToken;
    const payload = decodeJwt(loginData.accessToken) || {};
    session.user = { username: payload.username || 'stu_a', role: payload.role || 'STUDENT' };
    paintUser();
  }

  function logout(message) {
    session.clear();
    state.mine.items = [];
    state.admin.items = [];
    $('#nav-badge').classList.add('hidden');
    showLogin();
    if (message) toast(message, 'err');
  }

  function loginError(message) {
    const box = $('#lg-error');
    box.textContent = message;
    box.hidden = false;
  }

  let codeCooldown = 0;

  async function sendCode() {
    const email = $('#lg-email').value.trim();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return loginError('请先填写正确的邮箱地址');

    const btn = $('#lg-send');
    btn.disabled = true;
    btn.textContent = '发送中…';
    try {
      await api(`/api/auth/send-code?email=${encodeURIComponent(email)}`);
      toast('验证码已发送，请查收邮箱');
      codeCooldown = 60;
      const tick = setInterval(() => {
        codeCooldown -= 1;
        if (codeCooldown <= 0) {
          clearInterval(tick);
          btn.disabled = false;
          btn.textContent = '发送验证码';
        } else {
          btn.textContent = `${codeCooldown}s 后重发`;
        }
      }, 1000);
    } catch (e) {
      btn.disabled = false;
      btn.textContent = '发送验证码';
      loginError(e.message);
    }
  }

  async function submitLogin(event) {
    event.preventDefault();
    $('#lg-error').hidden = true;

    const username = $('#lg-user').value.trim();
    const password = $('#lg-pass').value;
    const email = $('#lg-email').value.trim();
    const code = $('#lg-code').value.trim();

    if (!username || !password) return loginError('请填写账号和密码');
    if (!email) return loginError('请填写接收验证码的邮箱');
    if (!code) return loginError('请填写邮箱收到的验证码');

    const btn = $('#lg-submit');
    btn.disabled = true;
    btn.textContent = '登录中…';
    try {
      const data = await api('/api/auth/login', { method: 'POST', body: { username, password, email, code } });
      saveSession(data);
      showApp();
      toast('登录成功');
      await refreshBadge();
      await switchView('equipment');
    } catch (e) {
      loginError(e.message);
    } finally {
      btn.disabled = false;
      btn.textContent = '进入系统';
    }
  }

  /* ------------------------------ 视图切换 ------------------------------ */

  async function switchView(name) {
    if (!VIEW_META[name]) name = 'equipment';
    state.view = name;
    $$('.nav__item').forEach((btn) => btn.classList.toggle('is-active', btn.dataset.view === name));
    $('#page-title').textContent = VIEW_META[name].title;
    $('#page-sub').textContent = VIEW_META[name].sub;
    if (name === 'equipment') return renderEquipment();
    if (name === 'mine') return renderMine();
    return renderAdmin();
  }

  /* ------------------------------ 通用片段 ------------------------------ */

  const skeletonCards = (n) => Array.from({ length: n }, () => '<div class="skeleton"></div>').join('');

  const emptyBox = (title, desc) => `
    <div class="empty">
      ${ICON_EMPTY}
      <strong>${esc(title)}</strong>
      <span>${esc(desc)}</span>
    </div>`;

  const errorBox = (error, retryId = '') => `
    <div class="empty">
      <strong>加载失败</strong>
      <span>${esc(error.message || '未知错误')}</span>
      ${retryId ? `<button class="btn btn--sm" type="button" id="${retryId}">重试</button>` : ''}
    </div>`;

  const pill = (meta) => `<span class="pill pill--${meta.cls}">${meta.label}</span>`;

  /* ------------------------------ 设备库 ------------------------------ */

  async function renderEquipment() {
    const view = $('#view');
    view.innerHTML = `
      <div class="stats" id="eq-stats">
        ${['设备总数', '可借用', '维修中', '我的进行中'].map((label, i) => `
          <div class="stat" style="--i:${i}"><span>${label}</span><strong>—</strong></div>`).join('')}
      </div>

      <div class="toolbar">
        <div class="search">
          ${ICON_SEARCH}
          <input class="input" id="eq-search" type="search" placeholder="搜索设备名称或型号" value="${esc(state.equip.keyword)}" />
        </div>
        <div class="chips" id="eq-status">
          ${[['', '全部'], ['AVAILABLE', '可借用'], ['MAINTENANCE', '维修中'], ['SCRAPPED', '已报废']]
            .map(([v, label]) => `<button class="chip ${state.equip.status === v ? 'is-active' : ''}" type="button" data-status="${v}">${label}</button>`).join('')}
        </div>
        <div class="toolbar__grow"></div>
        <button class="btn btn--primary btn--sm" type="button" id="eq-add">+ 新增设备</button>
      </div>

      <div id="eq-list"></div>`;

    $('#eq-search').addEventListener('input', debounce((e) => {
      state.equip.keyword = e.target.value.trim();
      state.equip.page = 1;
      loadEquipmentList();
    }));

    $('#eq-status').addEventListener('click', (e) => {
      const btn = e.target.closest('[data-status]');
      if (!btn) return;
      state.equip.status = btn.dataset.status;
      state.equip.page = 1;
      $$('#eq-status .chip').forEach((c) => c.classList.toggle('is-active', c === btn));
      loadEquipmentList();
    });

    $('#eq-add').addEventListener('click', openCreateEquipment);

    await Promise.all([loadEquipmentList(), loadStats()]);
  }

  async function loadStats() {
    try {
      const meData = await api('/api/borrow-requests/me?page=1&size=200');
      const mineOngoing = (meData.list || []).filter((r) => ['PENDING', 'APPROVED', 'BORROWED'].includes(r.state)).length;
      setBadge((meData.list || []).filter((r) => r.state === 'PENDING').length);

      const all = await api('/api/equipments?page=1&size=200');
      const list = all.list || [];
      const values = [
        `${all.total ?? list.length}`,
        `${list.filter((e) => e.status === 'AVAILABLE').length}`,
        `${list.filter((e) => e.status === 'MAINTENANCE').length}`,
        `${mineOngoing}`,
      ];
      $$('#eq-stats .stat strong').forEach((el, i) => { el.textContent = values[i] ?? '—'; });
    } catch { /* 统计失败不影响主列表 */ }
  }

  async function loadEquipmentList() {
    const box = $('#eq-list');
    if (!box) return;
    box.innerHTML = `<div class="grid">${skeletonCards(6)}</div>`;

    try {
      const { keyword, status, page, size } = state.equip;
      const data = await api(`/api/equipments?keyword=${encodeURIComponent(keyword)}&status=${encodeURIComponent(status)}&page=${page}&size=${size}`);
      const list = data.list || [];
      const total = data.total || 0;
      const pages = Math.max(1, Math.ceil(total / size));
      state.equip.items = list;

      if (!list.length) {
        box.innerHTML = emptyBox('没有找到设备', keyword || status ? '换个关键词或筛选条件试试' : '点击右上角「新增设备」添加第一台');
        return;
      }

      box.innerHTML = `
        <div class="grid">
          ${list.map((e, i) => {
            const meta = EQUIP_STATUS[e.status] || { label: e.status || '未知', cls: 'off' };
            const disabled = e.status !== 'AVAILABLE';
            return `
              <article class="equip" style="--i:${i}">
                <div class="equip__top">
                  <span class="tag">${esc(e.category || '未分类')}</span>
                  ${pill(meta)}
                </div>
                <h3 class="equip__name">${esc(e.name)}</h3>
                <p class="equip__model">${esc(e.model)}</p>
                <div class="equip__meta">
                  <span>总数 <b>${esc(e.totalQuantity)}</b></span>
                  <span>备注 <b>${esc(e.remark || '—')}</b></span>
                </div>
                <button class="btn btn--primary btn--sm" type="button" data-borrow="${esc(e.id)}" ${disabled ? 'disabled' : ''}>
                  ${disabled ? '暂不可借' : '申请借用'}
                </button>
              </article>`;
          }).join('')}
        </div>
        <div class="pager">
          <button class="btn btn--sm" type="button" data-page="prev" ${page <= 1 ? 'disabled' : ''}>上一页</button>
          <span>第 ${page} / ${pages} 页 · 共 ${total} 件</span>
          <button class="btn btn--sm" type="button" data-page="next" ${page >= pages ? 'disabled' : ''}>下一页</button>
        </div>`;

      box.querySelectorAll('[data-borrow]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const item = state.equip.items.find((e) => String(e.id) === btn.dataset.borrow);
          if (item) openBorrowModal(item);
        });
      });

      box.querySelectorAll('[data-page]').forEach((btn) => {
        btn.addEventListener('click', () => {
          state.equip.page += btn.dataset.page === 'next' ? 1 : -1;
          loadEquipmentList();
          window.scrollTo({ top: 0, behavior: 'smooth' });
        });
      });
    } catch (e) {
      if (e.code === 'UNAUTHORIZED') return logout('登录已过期，请重新登录');
      box.innerHTML = errorBox(e, 'eq-retry');
      const retry = $('#eq-retry');
      if (retry) retry.addEventListener('click', loadEquipmentList);
    }
  }

  /* ------------------------------ 借用 / 新增设备 弹窗 ------------------------------ */

  function openBorrowModal(equip) {
    openModal(`
      <header class="modal__head">
        <h3>申请借用 · ${esc(equip.name)}</h3>
        <button class="icon-btn" type="button" data-close aria-label="关闭">✕</button>
      </header>
      <div class="modal__body form">
        <div class="field-grid">
          <label class="field">
            <span class="field__label">数量（最多 ${esc(equip.totalQuantity)}）</span>
            <input class="input" id="bq" type="number" min="1" max="${esc(equip.totalQuantity)}" value="1" />
          </label>
          <label class="field">
            <span class="field__label">设备型号</span>
            <input class="input" value="${esc(equip.model)}" disabled />
          </label>
        </div>
        <div class="field-grid">
          <label class="field">
            <span class="field__label">开始时间</span>
            <input class="input" id="bs" type="datetime-local" value="${hoursFromNowInput(1)}" min="${toInputValue(new Date())}" />
          </label>
          <label class="field">
            <span class="field__label">结束时间</span>
            <input class="input" id="be" type="datetime-local" value="${hoursFromNowInput(25)}" />
          </label>
        </div>
        <label class="field">
          <span class="field__label">借用用途</span>
          <textarea class="input" id="bp" rows="3" maxlength="200" placeholder="例如：数字电路课程实验，需观察波形并记录"></textarea>
          <span class="field__hint">单次借用不能超过 7 天，时间冲突时系统会提示可用数量不足。</span>
        </label>
        <p class="form__err" id="b-err" hidden></p>
      </div>
      <footer class="modal__foot">
        <button class="btn btn--ghost" type="button" data-close>取消</button>
        <button class="btn btn--primary" type="button" id="b-ok">提交申请</button>
      </footer>`, (close, root) => {
      const errBox = $('#b-err', root);
      const fail = (msg) => { errBox.textContent = msg; errBox.hidden = false; };

      $('#b-ok', root).addEventListener('click', async () => {
        errBox.hidden = true;
        const quantity = Number($('#bq', root).value);
        const startTime = $('#bs', root).value;
        const endTime = $('#be', root).value;
        const purpose = $('#bp', root).value.trim();

        if (!startTime || !endTime) return fail('请选择借用时间');
        const start = new Date(startTime);
        const end = new Date(endTime);
        if (end <= start) return fail('结束时间必须晚于开始时间');
        if ((end - start) / 86400000 > 7) return fail('单次借用时间跨度不能超过 7 天');
        if (start < new Date(Date.now() - 5 * 60 * 1000)) return fail('开始时间不能早于当前时间');
        if (!Number.isFinite(quantity) || quantity < 1) return fail('数量至少为 1');
        if (quantity > equip.totalQuantity) return fail(`该设备最多可借 ${equip.totalQuantity} 台`);

        try {
          await api('/api/borrow-requests', {
            method: 'POST',
            body: { equipmentId: equip.id, quantity, startTime, endTime, purpose: purpose || '未填写' },
          });
          close();
          toast('申请已提交，等待审批');
          await refreshBadge();
          if (state.view === 'mine') loadMine();
          else switchView('mine');
        } catch (e) {
          fail(e.message);
        }
      });
    });
  }

  function openCreateEquipment() {
    openModal(`
      <header class="modal__head">
        <h3>新增设备</h3>
        <button class="icon-btn" type="button" data-close aria-label="关闭">✕</button>
      </header>
      <div class="modal__body form">
        <div class="field-grid">
          <label class="field">
            <span class="field__label">名称</span>
            <input class="input" id="en" placeholder="例如：示波器" />
          </label>
          <label class="field">
            <span class="field__label">型号</span>
            <input class="input" id="em" placeholder="例如：DS1102Z-E" />
          </label>
        </div>
        <div class="field-grid">
          <label class="field">
            <span class="field__label">分类</span>
            <input class="input" id="ec" placeholder="仪器 / 设备 / 耗材" />
          </label>
          <label class="field">
            <span class="field__label">总数量</span>
            <input class="input" id="eq" type="number" min="1" value="1" />
          </label>
        </div>
        <label class="field">
          <span class="field__label">备注</span>
          <input class="input" id="er" placeholder="存放位置、注意事项等（选填）" />
        </label>
        <p class="form__err" id="e-err" hidden></p>
      </div>
      <footer class="modal__foot">
        <button class="btn btn--ghost" type="button" data-close>取消</button>
        <button class="btn btn--primary" type="button" id="e-ok">创建</button>
      </footer>`, (close, root) => {
      const fail = (msg) => { const box = $('#e-err', root); box.textContent = msg; box.hidden = false; };

      $('#e-ok', root).addEventListener('click', async () => {
        const name = $('#en', root).value.trim();
        const model = $('#em', root).value.trim();
        const category = $('#ec', root).value.trim();
        const totalQuantity = Number($('#eq', root).value);
        const remark = $('#er', root).value.trim();

        if (!name || !model) return fail('设备名称和型号不能为空');
        if (!Number.isFinite(totalQuantity) || totalQuantity < 1) return fail('总数量至少为 1');

        try {
          await api('/api/equipments', { method: 'POST', body: { name, model, category, totalQuantity, remark, status: 'AVAILABLE' } });
          close();
          toast('设备已创建');
          state.equip.page = 1;
          await renderEquipment();
        } catch (e) {
          fail(e.message);
        }
      });
    });
  }

  /* ------------------------------ 我的借用 ------------------------------ */

  async function renderMine() {
    const view = $('#view');
    view.innerHTML = `
      <div class="toolbar">
        <div class="chips" id="mine-filter">
          ${[['', '全部'], ['PENDING', '待审批'], ['APPROVED', '已通过'], ['BORROWED', '借用中'], ['RETURNED', '已归还'], ['REJECTED', '已驳回'], ['CANCELLED', '已取消']]
            .map(([v, label]) => `<button class="chip ${state.mine.filter === v ? 'is-active' : ''}" type="button" data-filter="${v}">${label}</button>`).join('')}
        </div>
      </div>
      <div class="list" id="mine-list"></div>`;

    $('#mine-filter').addEventListener('click', (e) => {
      const btn = e.target.closest('[data-filter]');
      if (!btn) return;
      state.mine.filter = btn.dataset.filter;
      $$('#mine-filter .chip').forEach((c) => c.classList.toggle('is-active', c === btn));
      paintMineList();
    });

    await loadMine();
  }

  async function loadMine() {
    const box = $('#mine-list');
    if (!box) return;
    box.innerHTML = skeletonCards(3);

    try {
      const data = await api('/api/borrow-requests/me?page=1&size=100');
      state.mine.items = data.list || [];
      setBadge(state.mine.items.filter((r) => r.state === 'PENDING').length);
      paintMineList();
    } catch (e) {
      if (e.code === 'UNAUTHORIZED') return logout('登录已过期，请重新登录');
      box.innerHTML = errorBox(e, 'mine-retry');
      const retry = $('#mine-retry');
      if (retry) retry.addEventListener('click', loadMine);
    }
  }

  function paintMineList() {
    const box = $('#mine-list');
    if (!box) return;
    const items = state.mine.items.filter((r) => !state.mine.filter || r.state === state.mine.filter);

    if (!items.length) {
      box.innerHTML = emptyBox('还没有借用记录', state.mine.filter ? '当前筛选下没有申请' : '去「设备库」挑一台设备开始吧');
      return;
    }

    box.innerHTML = items.map((r, i) => {
      const meta = REQUEST_STATE[r.state] || { label: r.state, cls: 'off' };
      const actions = [];

      if (r.state === 'PENDING') actions.push(`<button class="btn btn--sm btn--ghost" type="button" data-act="cancel" data-id="${esc(r.id)}">取消申请</button>`);
      if (r.state === 'APPROVED') {
        actions.push(`<button class="btn btn--sm btn--primary" type="button" data-act="pickup" data-id="${esc(r.id)}">确认取件</button>`);
        actions.push(`<button class="btn btn--sm btn--ghost" type="button" data-act="cancel" data-id="${esc(r.id)}">取消</button>`);
      }
      if (r.state === 'BORROWED') actions.push(`<button class="btn btn--sm btn--primary" type="button" data-act="return" data-id="${esc(r.id)}">归还设备</button>`);

      return `
        <article class="req" style="--i:${i}">
          <div>
            <div class="req__head">
              <span class="req__name">${esc(r.equipmentName)}</span>
              <span class="tag">${esc(r.equipmentModel || '—')}</span>
              ${pill(meta)}
              ${r.overdue ? `<span class="pill pill--danger">超期 ${esc(r.overdueDays)} 天</span>` : ''}
            </div>
            <div class="req__meta">
              <span>数量 <b>${esc(r.quantity)}</b></span>
              <span>${fmtDateTime(r.startTime)} → ${fmtDateTime(r.endTime)}</span>
              <span>申请于 ${fmtDateTime(r.createdAt)}</span>
            </div>
            ${r.purpose ? `<p class="req__note">用途：${esc(r.purpose)}</p>` : ''}
            ${r.rejectReason ? `<p class="req__note req__note--danger">驳回理由：${esc(r.rejectReason)}</p>` : ''}
          </div>
          <div class="req__actions">${actions.join('')}</div>
        </article>`;
    }).join('');

    box.querySelectorAll('[data-act]').forEach((btn) => {
      btn.addEventListener('click', () => handleMineAction(btn.dataset.act, btn.dataset.id));
    });
  }

  async function handleMineAction(action, id) {
    const map = {
      cancel: { url: `/api/borrow-requests/${id}/cancel`, title: '取消这条申请？', desc: '取消后需要重新提交申请，确定吗？', ok: '确定取消', danger: true, done: '申请已取消' },
      pickup: { url: `/api/borrow-requests/${id}/pickup`, title: '确认已取件？', desc: '确认后申请进入「借用中」，请按期归还。', ok: '确认取件', done: '已标记为借用中' },
      return: { url: `/api/borrow-requests/${id}/return`, title: '确认归还？', desc: '归还后本次借用结束，系统会记录归还时间。', ok: '确认归还', done: '归还成功' },
    }[action];
    if (!map) return;

    const ok = await confirmDialog({ title: map.title, desc: map.desc, okText: map.ok, danger: map.danger });
    if (!ok) return;

    try {
      await api(map.url, { method: 'POST' });
      toast(map.done);
      await loadMine();
    } catch (e) {
      toast(e.message, 'err');
    }
  }

  /* ------------------------------ 审批中心 ------------------------------ */

  async function renderAdmin() {
    const view = $('#view');
    view.innerHTML = `
      <div class="toolbar">
        <div class="chips" id="admin-filter">
          ${[['PENDING', '待审批'], ['', '全部'], ['APPROVED', '已通过'], ['REJECTED', '已驳回'], ['BORROWED', '借用中'], ['RETURNED', '已归还']]
            .map(([v, label]) => `<button class="chip ${state.admin.state === v ? 'is-active' : ''}" type="button" data-state="${v}">${label}</button>`).join('')}
        </div>
      </div>
      <div class="list" id="admin-list"></div>
      <div class="pager" id="admin-pager"></div>`;

    $('#admin-filter').addEventListener('click', (e) => {
      const btn = e.target.closest('[data-state]');
      if (!btn) return;
      state.admin.state = btn.dataset.state;
      state.admin.page = 1;
      $$('#admin-filter .chip').forEach((c) => c.classList.toggle('is-active', c === btn));
      loadAdmin();
    });

    await loadAdmin();
  }

  async function loadAdmin() {
    const box = $('#admin-list');
    if (!box) return;
    box.innerHTML = skeletonCards(3);

    try {
      const { state: filter, page, size } = state.admin;
      const data = await api(`/api/borrow-requests?state=${encodeURIComponent(filter)}&page=${page}&size=${size}`);
      const items = data.list || [];
      const total = data.total || 0;
      const pages = Math.max(1, Math.ceil(total / size));
      state.admin.items = items;

      if (!items.length) {
        box.innerHTML = emptyBox('没有待处理的申请', '切换筛选条件看看其他状态');
        $('#admin-pager').innerHTML = '';
        return;
      }

      box.innerHTML = items.map((r, i) => {
        const meta = REQUEST_STATE[r.state] || { label: r.state, cls: 'off' };
        const actions = r.state === 'PENDING'
          ? `<button class="btn btn--sm btn--primary" type="button" data-review="approve" data-id="${esc(r.id)}">通过</button>
             <button class="btn btn--sm btn--danger" type="button" data-review="reject" data-id="${esc(r.id)}">驳回</button>`
          : '';
        return `
          <article class="req" style="--i:${i}">
            <div>
              <div class="req__head">
                <span class="req__name">${esc(r.equipmentName)}</span>
                <span class="tag">${esc(r.equipmentModel || '—')}</span>
                ${pill(meta)}
              </div>
              <div class="req__meta">
                <span>申请人 <b>${esc(r.username)}</b></span>
                <span>数量 <b>${esc(r.quantity)}</b></span>
                <span>${fmtDateTime(r.startTime)} → ${fmtDateTime(r.endTime)}</span>
              </div>
              ${r.purpose ? `<p class="req__note">用途：${esc(r.purpose)}</p>` : ''}
              ${r.reviewerName ? `<p class="req__note">审批人：${esc(r.reviewerName)} · ${fmtDateTime(r.reviewTime)}</p>` : ''}
              ${r.rejectReason ? `<p class="req__note req__note--danger">驳回理由：${esc(r.rejectReason)}</p>` : ''}
            </div>
            <div class="req__actions">${actions}</div>
          </article>`;
      }).join('');

      box.querySelectorAll('[data-review]').forEach((btn) => {
        btn.addEventListener('click', () => (btn.dataset.review === 'approve'
          ? reviewRequest(btn.dataset.id, 'APPROVED')
          : rejectRequest(btn.dataset.id)));
      });

      $('#admin-pager').innerHTML = `
        <button class="btn btn--sm" type="button" data-page="prev" ${page <= 1 ? 'disabled' : ''}>上一页</button>
        <span>第 ${page} / ${pages} 页 · 共 ${total} 条</span>
        <button class="btn btn--sm" type="button" data-page="next" ${page >= pages ? 'disabled' : ''}>下一页</button>`;

      $$('#admin-pager [data-page]').forEach((btn) => {
        btn.addEventListener('click', () => {
          state.admin.page += btn.dataset.page === 'next' ? 1 : -1;
          loadAdmin();
        });
      });
    } catch (e) {
      if (e.code === 'UNAUTHORIZED') return logout('登录已过期，请重新登录');
      box.innerHTML = errorBox(e, 'admin-retry');
      const retry = $('#admin-retry');
      if (retry) retry.addEventListener('click', loadAdmin);
    }
  }

  async function reviewRequest(id, decision, reason) {
    try {
      await api(`/api/borrow-requests/${id}/review`, { method: 'POST', body: { decision, reason } });
      toast(decision === 'APPROVED' ? '已通过该申请' : '已驳回该申请');
      await loadAdmin();
    } catch (e) {
      toast(e.message, 'err');
    }
  }

  function rejectRequest(id) {
    openModal(`
      <header class="modal__head">
        <h3>驳回申请</h3>
        <button class="icon-btn" type="button" data-close aria-label="关闭">✕</button>
      </header>
      <div class="modal__body form">
        <label class="field">
          <span class="field__label">驳回理由（必填）</span>
          <textarea class="input" id="rj" rows="3" maxlength="200" placeholder="例如：该时段设备已被课程占用"></textarea>
        </label>
        <p class="form__err" id="rj-err" hidden></p>
      </div>
      <footer class="modal__foot">
        <button class="btn btn--ghost" type="button" data-close>取消</button>
        <button class="btn btn--danger" type="button" id="rj-ok">确认驳回</button>
      </footer>`, (close, root) => {
      $('#rj-ok', root).addEventListener('click', async () => {
        const reason = $('#rj', root).value.trim();
        if (!reason) {
          const box = $('#rj-err', root);
          box.textContent = '驳回必须填写理由';
          box.hidden = false;
          return;
        }
        close();
        await reviewRequest(id, 'REJECTED', reason);
      });
    });
  }

  /* ------------------------------ 角标 ------------------------------ */

  function setBadge(count) {
    const badge = $('#nav-badge');
    if (!badge) return;
    if (count > 0) {
      badge.textContent = String(count);
      badge.classList.remove('hidden');
    } else {
      badge.classList.add('hidden');
    }
  }

  async function refreshBadge() {
    try {
      const data = await api('/api/borrow-requests/me?page=1&size=100');
      setBadge((data.list || []).filter((r) => r.state === 'PENDING').length);
    } catch { /* 忽略 */ }
  }

  /* ------------------------------ 启动 ------------------------------ */

  function bindShell() {
    $$('.nav__item').forEach((btn) => btn.addEventListener('click', () => switchView(btn.dataset.view)));
    $('#logout').addEventListener('click', async () => {
      const ok = await confirmDialog({ title: '退出登录？', desc: '退出后需要重新获取邮箱验证码才能登录。', okText: '退出' });
      if (ok) logout();
    });
    $('#refresh').addEventListener('click', () => {
      toast('已刷新');
      switchView(state.view);
    });
  }

  function boot() {
    bindShell();
    $('#login-form').addEventListener('submit', submitLogin);
    $('#lg-send').addEventListener('click', sendCode);

    if (session.token) {
      showApp();
      switchView('equipment');
      refreshBadge();
    } else {
      showLogin();
    }
  }

  document.addEventListener('DOMContentLoaded', boot);
})();
