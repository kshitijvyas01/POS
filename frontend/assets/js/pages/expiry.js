/* =================================================================
   MEDIPOINT EXPIRY & BATCH MANAGEMENT MODULE (PHASE 3 - MODULE 11)
   Features: 30/60/90 Day Expiry Alerts, Expired Stock Prevention,
             FEFO (First Expiry, First Out) Batch View, Expired Stock Records
   ================================================================= */

import { api } from '../api.js';
import { auth } from '../auth.js';
import { toast } from '../components/toast.js';

let state = {
  summary: null,
  activeTab: 'exp30', // 'exp30', 'exp60', 'exp90', 'expired', 'fefo', 'records'
  items: [],
  records: [],
  searchQuery: '',
  page: 0,
  totalPages: 1,
  totalElements: 0
};

export async function renderExpiryPage() {
  const isOwner = auth.isOwner();

  return `
    <div class="expiry-container animate-fade-in">
      <div class="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-3">
        <div>
          <h2 class="fw-bold mb-1" style="color: var(--slate-900);">Expiry & Batch Management (FEFO)</h2>
          <p class="text-muted small mb-0">Monitor 30/60/90-day expiries, enforce First Expiry First Out (FEFO) stock priority, and track expired stock disposal.</p>
        </div>
        ${isOwner ? `
          <button class="btn btn-outline shadow-sm" id="btn-sync-expired">
            <i data-lucide="refresh-cw"></i>
            <span>Sync Expired Records</span>
          </button>
        ` : ''}
      </div>

      <!-- Expiry KPI Cards -->
      <div class="kpi-grid">
        <div class="kpi-card" style="border-left: 4px solid #b91c1c;">
          <div>
            <div class="kpi-label">Expired Batches</div>
            <div class="kpi-value text-danger" id="exp-kpi-expired">—</div>
            <div class="small text-muted">Blocked from POS sale</div>
          </div>
          <div class="kpi-icon" style="background: #fee2e2; color: #b91c1c;"><i data-lucide="calendar-x"></i></div>
        </div>

        <div class="kpi-card" style="border-left: 4px solid #ea580c;">
          <div>
            <div class="kpi-label">Expiring ≤ 30 Days</div>
            <div class="kpi-value" style="color: #ea580c;" id="exp-kpi-30">—</div>
            <div class="small text-muted">Immediate Priority</div>
          </div>
          <div class="kpi-icon" style="background: #ffedd5; color: #ea580c;"><i data-lucide="alert-triangle"></i></div>
        </div>

        <div class="kpi-card" style="border-left: 4px solid var(--warning-500);">
          <div>
            <div class="kpi-label">Expiring ≤ 60 Days</div>
            <div class="kpi-value text-warning" id="exp-kpi-60">—</div>
            <div class="small text-muted">2-Month Window</div>
          </div>
          <div class="kpi-icon" style="background: var(--warning-50); color: var(--warning-500);"><i data-lucide="clock"></i></div>
        </div>

        <div class="kpi-card" style="border-left: 4px solid #8b5cf6;">
          <div>
            <div class="kpi-label">Expiring ≤ 90 Days</div>
            <div class="kpi-value" style="color: #8b5cf6;" id="exp-kpi-90">—</div>
            <div class="small text-muted">Quarter Forecast</div>
          </div>
          <div class="kpi-icon" style="background: #f5f3ff; color: #8b5cf6;"><i data-lucide="calendar"></i></div>
        </div>

        <div class="kpi-card">
          <div>
            <div class="kpi-label">Pending Disposal</div>
            <div class="kpi-value text-dark" id="exp-kpi-pending">—</div>
            <div class="small text-muted" id="exp-kpi-loss">Expired stock records</div>
          </div>
          <div class="kpi-icon"><i data-lucide="archive"></i></div>
        </div>
      </div>

      <!-- Navigation Tabs -->
      <div class="nav-tabs-custom mb-3">
        <button class="nav-tab-btn ${state.activeTab === 'exp30' ? 'active' : ''}" data-tab="exp30">Expiring ≤ 30 Days</button>
        <button class="nav-tab-btn ${state.activeTab === 'exp60' ? 'active' : ''}" data-tab="exp60">Expiring ≤ 60 Days</button>
        <button class="nav-tab-btn ${state.activeTab === 'exp90' ? 'active' : ''}" data-tab="exp90">Expiring ≤ 90 Days</button>
        <button class="nav-tab-btn ${state.activeTab === 'expired' ? 'active' : ''}" data-tab="expired">Expired Medicines</button>
        <button class="nav-tab-btn ${state.activeTab === 'fefo' ? 'active' : ''}" data-tab="fefo">FEFO Batch Queue</button>
        <button class="nav-tab-btn ${state.activeTab === 'records' ? 'active' : ''}" data-tab="records">Expired Stock Records</button>
      </div>

      <div class="med-card" id="expiry-content-container">
        <div class="p-5 text-center">
          <div class="spinner-border text-success" role="status"></div>
          <p class="mt-2 text-muted small">Loading expiry & batch telemetry...</p>
        </div>
      </div>

      <div id="expiry-modal-placeholder"></div>
    </div>
  `;
}

export function attachExpiryEvents() {
  document.querySelectorAll('.expiry-container .nav-tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.expiry-container .nav-tab-btn').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      state.activeTab = btn.getAttribute('data-tab');
      state.page = 0;
      loadExpiryTab();
    });
  });

  const syncBtn = document.getElementById('btn-sync-expired');
  if (syncBtn) {
    syncBtn.addEventListener('click', async () => {
      try {
        const res = await api.syncExpiredRecords();
        toast.success('Sync Complete', `Synchronized ${res.data?.syncedCount || 0} expired stock record(s).`);
        loadExpirySummary();
        if (state.activeTab === 'records') loadExpiryTab();
      } catch (err) {
        toast.error('Sync Failed', err.message);
      }
    });
  }

  loadExpirySummary();
  loadExpiryTab();
}

async function loadExpirySummary() {
  const isOwner = auth.isOwner();
  try {
    const res = await api.getExpirySummary();
    const s = res.data;
    state.summary = s;

    const setEl = (id, val) => { const el = document.getElementById(id); if (el) el.textContent = val; };
    setEl('exp-kpi-expired', s.expiredCount);
    setEl('exp-kpi-30', s.expiring30Count);
    setEl('exp-kpi-60', s.expiring60Count);
    setEl('exp-kpi-90', s.expiring90Count);
    setEl('exp-kpi-pending', s.pendingDisposalCount);
    if (isOwner && s.expiredLossValue != null) {
      setEl('exp-kpi-loss', `Loss Value: ₹${Number(s.expiredLossValue).toFixed(2)}`);
    }
  } catch (err) {
    console.warn('Could not load expiry summary:', err.message);
  }
}

async function loadExpiryTab() {
  const container = document.getElementById('expiry-content-container');
  if (!container) return;

  container.innerHTML = `
    <div class="p-5 text-center">
      <div class="spinner-border text-success" role="status"></div>
      <p class="mt-2 text-muted small">Loading data...</p>
    </div>
  `;

  try {
    if (state.activeTab === 'records') {
      const res = await api.getExpiredRecords({ page: state.page, size: 20 });
      const pageData = res.data;
      state.records = pageData.content || [];
      state.totalPages = pageData.totalPages || 1;
      state.totalElements = pageData.totalElements || 0;
      renderExpiredRecordsTable(container);
      return;
    }

    let res;
    if (state.activeTab === 'exp30') res = await api.getExpiryExpiring(30, state.page, 20);
    else if (state.activeTab === 'exp60') res = await api.getExpiryExpiring(60, state.page, 20);
    else if (state.activeTab === 'exp90') res = await api.getExpiryExpiring(90, state.page, 20);
    else if (state.activeTab === 'expired') res = await api.getExpiryExpired(state.page, 20);
    else res = await api.getExpiryBatches({ query: state.searchQuery, page: state.page, size: 25 });

    const pageData = res.data;
    state.items = pageData.content || [];
    state.totalPages = pageData.totalPages || 1;
    state.totalElements = pageData.totalElements || 0;

    renderBatchesTable(container);
  } catch (err) {
    container.innerHTML = `<div class="p-4 text-center text-danger">${escapeHtml(err.message)}</div>`;
  }
}

function renderBatchesTable(container) {
  const isFefoTab = state.activeTab === 'fefo';
  const toolbarHtml = isFefoTab ? `
    <div class="p-3 border-bottom d-flex justify-content-between align-items-center flex-wrap gap-2">
      <div class="header-search" style="min-width: 260px;">
        <i data-lucide="search"></i>
        <input type="text" id="fefo-search-input" placeholder="Filter batches by medicine or batch #..." value="${escapeHtml(state.searchQuery)}">
      </div>
      <div class="small text-muted">Sorted by Medicine Name & Earliest Expiry Date (FEFO Order)</div>
    </div>
  ` : '';

  if (state.items.length === 0) {
    container.innerHTML = `
      ${toolbarHtml}
      <div class="empty-state">
        <div class="empty-state-icon"><i data-lucide="check-circle"></i></div>
        <h5 class="fw-bold text-dark">No batches in this category</h5>
        <p class="text-muted small mb-0">All inventory batches in this filter are clear.</p>
      </div>
    `;
    bindFefoSearch();
    if (window.lucide) window.lucide.createIcons();
    return;
  }

  // Track first non-expired in-stock batch per medicine name for FEFO indicator
  const fefoFirstMap = new Map();
  state.items.forEach(m => {
    const key = (m.name || '').toLowerCase();
    if (!fefoFirstMap.has(key) && !m.expired && m.currentStock > 0 && m.status === 'ACTIVE') {
      fefoFirstMap.set(key, m.id);
    }
  });

  const rows = state.items.map(m => {
    const isFefoNext = isFefoTab && fefoFirstMap.get((m.name || '').toLowerCase()) === m.id;
    const daysLeft = getDaysUntil(m.expiryDate);
    const expBadge = m.expired
      ? `<span class="badge-status badge-expired">EXPIRED (${Math.abs(daysLeft)}d ago)</span>`
      : (daysLeft <= 30
        ? `<span class="badge-status badge-outofstock">${daysLeft}d left</span>`
        : (daysLeft <= 60
          ? `<span class="badge-status badge-lowstock">${daysLeft}d left</span>`
          : `<span class="badge-status badge-instock">${daysLeft}d left</span>`));

    return `
      <tr>
        <td>
          <div class="fw-bold text-dark">${escapeHtml(m.name)}</div>
          <div class="small text-muted">${escapeHtml(m.genericName || '—')}</div>
        </td>
        <td>
          <span class="font-monospace fw-semibold">${escapeHtml(m.batchNumber)}</span>
          ${isFefoNext ? '<div><span class="badge bg-success text-white mt-1" style="font-size: 0.65rem;">FEFO NEXT OUT</span></div>' : ''}
        </td>
        <td class="small text-muted">${m.manufacturingDate || '—'}</td>
        <td class="fw-semibold ${m.expired ? 'text-danger' : 'text-dark'}">${m.expiryDate || '—'}</td>
        <td>${expBadge}</td>
        <td class="fw-bold">${m.currentStock} ${escapeHtml(m.unit || '')}</td>
        <td>
          <span class="badge-status ${m.expired ? 'badge-expired' : (m.currentStock > 0 ? 'badge-instock' : 'badge-outofstock')}">
            ${m.expired ? 'BLOCKED FROM SALE' : m.stockStatus}
          </span>
        </td>
      </tr>
    `;
  }).join('');

  container.innerHTML = `
    ${toolbarHtml}
    <div class="med-table-wrapper">
      <table class="med-table">
        <thead>
          <tr>
            <th>Medicine</th>
            <th>Batch Number</th>
            <th>MFG Date</th>
            <th>Expiry Date</th>
            <th>Time Remaining</th>
            <th>Stock</th>
            <th>Sale Status</th>
          </tr>
        </thead>
        <tbody>${rows}</tbody>
      </table>
    </div>
    ${renderPagination()}
  `;

  bindFefoSearch();
  attachPaginationEvents();
  if (window.lucide) window.lucide.createIcons();
}

function renderExpiredRecordsTable(container) {
  const isOwner = auth.isOwner();

  if (state.records.length === 0) {
    container.innerHTML = `
      <div class="empty-state">
        <div class="empty-state-icon"><i data-lucide="archive"></i></div>
        <h5 class="fw-bold text-dark">No expired stock records</h5>
        <p class="text-muted small mb-0">Expired medicine batches with stock will automatically be logged here.</p>
      </div>
    `;
    if (window.lucide) window.lucide.createIcons();
    return;
  }

  const rows = state.records.map(r => {
    const statusBadge = r.disposalStatus === 'PENDING_DISPOSAL'
      ? '<span class="badge-status badge-outofstock">PENDING DISPOSAL</span>'
      : (r.disposalStatus === 'RETURNED_TO_VENDOR'
        ? '<span class="badge-status badge-active">RETURNED TO VENDOR</span>'
        : '<span class="badge-status badge-inactive">DISPOSED</span>');

    return `
      <tr>
        <td>
          <div class="fw-bold text-dark">${escapeHtml(r.medicineName)}</div>
          <div class="small text-muted font-monospace">Batch: ${escapeHtml(r.batchNumber)}</div>
        </td>
        <td class="text-danger fw-semibold">${r.expiryDate}</td>
        <td class="fw-bold">${r.expiredQuantity} units</td>
        ${isOwner ? `<td class="fw-bold text-danger">₹${Number(r.lossValue || 0).toFixed(2)}</td>` : ''}
        <td>${statusBadge}</td>
        <td class="small text-muted">${formatDate(r.recordedAt)}</td>
        <td class="small text-muted">${escapeHtml(r.notes || '—')}</td>
        ${isOwner ? `
          <td>
            ${r.disposalStatus === 'PENDING_DISPOSAL' ? `
              <div class="d-flex gap-1">
                <button class="btn btn-outline btn-sm btn-dispose-rec" data-id="${r.id}" data-status="DISPOSED">Dispose</button>
                <button class="btn btn-outline btn-sm btn-dispose-rec" data-id="${r.id}" data-status="RETURNED_TO_VENDOR">Return</button>
              </div>
            ` : `<span class="small text-muted">By ${escapeHtml(r.disposedBy || 'Owner')}</span>`}
          </td>
        ` : ''}
      </tr>
    `;
  }).join('');

  container.innerHTML = `
    <div class="med-table-wrapper">
      <table class="med-table">
        <thead>
          <tr>
            <th>Medicine & Batch</th>
            <th>Expiry Date</th>
            <th>Expired Qty</th>
            ${isOwner ? '<th>Loss Value</th>' : ''}
            <th>Disposal Status</th>
            <th>Recorded At</th>
            <th>Notes</th>
            ${isOwner ? '<th>Action</th>' : ''}
          </tr>
        </thead>
        <tbody>${rows}</tbody>
      </table>
    </div>
    ${renderPagination()}
  `;

  container.querySelectorAll('.btn-dispose-rec').forEach(btn => {
    btn.addEventListener('click', async () => {
      const id = btn.getAttribute('data-id');
      const disposalStatus = btn.getAttribute('data-status');
      if (!confirm(`Mark this expired batch as ${disposalStatus} and write off remaining expired units to 0?`)) return;
      try {
        await api.disposeExpiredRecord(id, { disposalStatus, notes: `Marked ${disposalStatus} from Expiry Control` });
        toast.success('Expired Stock Updated', `Batch marked as ${disposalStatus}.`);
        loadExpirySummary();
        loadExpiryTab();
      } catch (err) {
        toast.error('Action Failed', err.message);
      }
    });
  });

  attachPaginationEvents();
  if (window.lucide) window.lucide.createIcons();
}

function bindFefoSearch() {
  const input = document.getElementById('fefo-search-input');
  if (!input) return;
  let timer = null;
  input.addEventListener('input', (e) => {
    clearTimeout(timer);
    timer = setTimeout(() => {
      state.searchQuery = e.target.value.trim();
      state.page = 0;
      loadExpiryTab();
    }, 280);
  });
}

function renderPagination() {
  if (state.totalPages <= 1) return '';
  return `
    <div class="p-3 border-top d-flex justify-content-between align-items-center">
      <div class="small text-muted">Page ${state.page + 1} of ${state.totalPages}</div>
      <div class="d-flex gap-2">
        <button class="btn btn-outline btn-sm" id="exp-prev-page" ${state.page === 0 ? 'disabled' : ''}>Previous</button>
        <button class="btn btn-outline btn-sm" id="exp-next-page" ${state.page + 1 >= state.totalPages ? 'disabled' : ''}>Next</button>
      </div>
    </div>
  `;
}

function attachPaginationEvents() {
  const prev = document.getElementById('exp-prev-page');
  const next = document.getElementById('exp-next-page');
  if (prev) prev.addEventListener('click', () => { state.page = Math.max(0, state.page - 1); loadExpiryTab(); });
  if (next) next.addEventListener('click', () => { state.page = Math.min(state.totalPages - 1, state.page + 1); loadExpiryTab(); });
}

function getDaysUntil(dateStr) {
  if (!dateStr) return 999;
  const target = new Date(dateStr + 'T00:00:00');
  const now = new Date();
  now.setHours(0, 0, 0, 0);
  return Math.round((target - now) / (1000 * 60 * 60 * 24));
}

function formatDate(iso) {
  if (!iso) return '—';
  try {
    return new Date(iso).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
  } catch { return iso; }
}

function escapeHtml(str) {
  if (!str) return '';
  return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#039;');
}
