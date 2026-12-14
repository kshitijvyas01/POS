/* =================================================================
   MEDIPOINT VENDOR MANAGEMENT MODULE (PHASE 3 - MODULE 8)
   Features: Add, Edit, Delete, Search Vendors, Purchase History & Pending Payments
   Owner Access Only
   ================================================================= */

import { api } from '../api.js';
import { toast } from '../components/toast.js';

let state = {
  vendors: [],
  page: 0,
  totalPages: 1,
  totalElements: 0,
  searchQuery: '',
  statusFilter: '',
  loading: false
};

export async function renderVendorsPage() {
  return `
    <div class="vendors-container animate-fade-in">
      <div class="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-3">
        <div>
          <h2 class="fw-bold mb-1" style="color: var(--slate-900);">Vendor & Supplier Management</h2>
          <p class="text-muted small mb-0">Manage pharmaceutical suppliers, view purchase order history, and track pending vendor payments.</p>
        </div>
        <button class="btn btn-primary shadow-sm" id="btn-add-vendor">
          <i data-lucide="plus-circle"></i>
          <span>Add Vendor</span>
        </button>
      </div>

      <!-- Search & Filter Toolbar -->
      <div class="med-card mb-4 p-3">
        <div class="d-flex flex-wrap gap-3 align-items-center justify-content-between">
          <div class="d-flex flex-wrap gap-2 flex-grow-1 align-items-center" style="max-width: 620px;">
            <div class="header-search flex-grow-1" style="width: auto; min-width: 260px;">
              <i data-lucide="search"></i>
              <input type="text" id="vendor-search-input" placeholder="Search by vendor name, contact, phone, email, or ID..." value="${escapeHtml(state.searchQuery)}">
            </div>
            <select class="form-select w-auto" id="vendor-status-filter" style="min-width: 130px; font-size: 0.875rem;">
              <option value="">All Statuses</option>
              <option value="ACTIVE" ${state.statusFilter === 'ACTIVE' ? 'selected' : ''}>Active</option>
              <option value="INACTIVE" ${state.statusFilter === 'INACTIVE' ? 'selected' : ''}>Inactive</option>
            </select>
          </div>
          <div class="text-muted small" id="vendor-count-badge">Loading vendors...</div>
        </div>
      </div>

      <!-- Vendors Table -->
      <div class="med-card" id="vendor-table-container">
        <div class="p-5 text-center">
          <div class="spinner-border text-success" role="status"></div>
          <p class="mt-2 text-muted small">Loading vendor directory from MySQL...</p>
        </div>
      </div>

      <div id="vendor-modal-placeholder"></div>
    </div>
  `;
}

export function attachVendorsEvents() {
  const searchInput = document.getElementById('vendor-search-input');
  const statusFilter = document.getElementById('vendor-status-filter');
  const btnAdd = document.getElementById('btn-add-vendor');

  let timer = null;
  if (searchInput) {
    searchInput.addEventListener('input', (e) => {
      clearTimeout(timer);
      timer = setTimeout(() => {
        state.searchQuery = e.target.value.trim();
        state.page = 0;
        loadVendors();
      }, 280);
    });
  }

  if (statusFilter) {
    statusFilter.addEventListener('change', (e) => {
      state.statusFilter = e.target.value;
      state.page = 0;
      loadVendors();
    });
  }

  if (btnAdd) {
    btnAdd.addEventListener('click', () => openVendorFormModal());
  }

  loadVendors();
}

async function loadVendors() {
  const container = document.getElementById('vendor-table-container');
  const badge = document.getElementById('vendor-count-badge');
  if (!container) return;

  try {
    state.loading = true;
    const res = await api.getVendors({
      query: state.searchQuery,
      status: state.statusFilter,
      page: state.page,
      size: 15
    });

    const pageData = res.data;
    state.vendors = pageData.content || [];
    state.totalPages = pageData.totalPages || 1;
    state.totalElements = pageData.totalElements || 0;

    if (badge) {
      badge.textContent = `Showing ${state.vendors.length} of ${state.totalElements} vendors`;
    }

    renderVendorsTable(container);
  } catch (err) {
    console.error('Failed to load vendors:', err);
    container.innerHTML = `
      <div class="p-5 text-center text-danger">
        <i data-lucide="alert-circle" style="width: 44px; height: 44px;" class="mb-2"></i>
        <div class="fw-bold">Unable to load vendors</div>
        <div class="small text-muted mt-1">${escapeHtml(err.message)}</div>
      </div>
    `;
    if (window.lucide) window.lucide.createIcons();
  } finally {
    state.loading = false;
  }
}

function renderVendorsTable(container) {
  if (state.vendors.length === 0) {
    container.innerHTML = `
      <div class="empty-state">
        <div class="empty-state-icon"><i data-lucide="truck"></i></div>
        <h4 class="fw-bold text-dark">No vendors found</h4>
        <p class="text-muted small mb-3">
          ${state.searchQuery ? `No vendors matched "${escapeHtml(state.searchQuery)}".` : 'Add your pharmaceutical distributors to manage purchase orders.'}
        </p>
        <button class="btn btn-primary" id="btn-empty-add-vendor">
          <i data-lucide="plus-circle"></i> Add Vendor
        </button>
      </div>
    `;
    const emptyBtn = document.getElementById('btn-empty-add-vendor');
    if (emptyBtn) emptyBtn.addEventListener('click', () => openVendorFormModal());
    if (window.lucide) window.lucide.createIcons();
    return;
  }

  const rows = state.vendors.map(v => {
    const pending = Number(v.pendingPayment || 0);
    return `
      <tr>
        <td><span class="font-monospace fw-semibold text-muted small">VEND-${v.id}</span></td>
        <td>
          <div class="fw-bold text-dark">${escapeHtml(v.name)}</div>
          <div class="small text-muted">${escapeHtml(v.contactPerson || '—')} ${v.gstNumber ? `· GST: ${escapeHtml(v.gstNumber)}` : ''}</div>
        </td>
        <td>
          <div class="small fw-semibold">${escapeHtml(v.phone)}</div>
          <div class="small text-muted">${escapeHtml(v.email || '—')}</div>
        </td>
        <td class="small text-muted" style="max-width: 200px;">${escapeHtml(v.address || '—')}</td>
        <td class="text-center"><span class="badge bg-light text-dark fw-bold">${v.totalOrders || 0}</span></td>
        <td class="fw-semibold text-dark">₹${Number(v.totalPurchasedAmount || 0).toFixed(2)}</td>
        <td>
          <span class="fw-bold ${pending > 0 ? 'text-danger' : 'text-success'}">₹${pending.toFixed(2)}</span>
        </td>
        <td>
          <span class="badge-status ${v.status === 'ACTIVE' ? 'badge-instock' : 'badge-inactive'}">${v.status}</span>
        </td>
        <td>
          <div class="d-flex gap-1">
            <button class="btn btn-outline btn-sm btn-view-vend" data-id="${v.id}" title="View Purchase History">
              <i data-lucide="eye" style="width: 14px; height: 14px;"></i>
            </button>
            <button class="btn btn-outline btn-sm btn-edit-vend" data-id="${v.id}" title="Edit Vendor">
              <i data-lucide="edit-2" style="width: 14px; height: 14px;"></i>
            </button>
            <button class="btn btn-danger-outline btn-sm btn-del-vend" data-id="${v.id}" data-name="${escapeHtml(v.name)}" title="Delete Vendor">
              <i data-lucide="trash-2" style="width: 14px; height: 14px;"></i>
            </button>
          </div>
        </td>
      </tr>
    `;
  }).join('');

  container.innerHTML = `
    <div class="med-table-wrapper">
      <table class="med-table">
        <thead>
          <tr>
            <th>ID</th>
            <th>Vendor Name</th>
            <th>Contact</th>
            <th>Address</th>
            <th class="text-center">Orders</th>
            <th>Total Purchased</th>
            <th>Pending Payment</th>
            <th>Status</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>${rows}</tbody>
      </table>
    </div>
    ${renderPagination()}
  `;

  container.querySelectorAll('.btn-view-vend').forEach(btn => {
    btn.addEventListener('click', () => openVendorDetailsModal(btn.getAttribute('data-id')));
  });
  container.querySelectorAll('.btn-edit-vend').forEach(btn => {
    btn.addEventListener('click', () => {
      const vendor = state.vendors.find(v => String(v.id) === btn.getAttribute('data-id'));
      if (vendor) openVendorFormModal(vendor);
    });
  });
  container.querySelectorAll('.btn-del-vend').forEach(btn => {
    btn.addEventListener('click', () => handleDeleteVendor(btn.getAttribute('data-id'), btn.getAttribute('data-name')));
  });

  attachPaginationEvents();
  if (window.lucide) window.lucide.createIcons();
}

function openVendorFormModal(vendor = null) {
  const isEdit = !!vendor;
  const placeholder = document.getElementById('vendor-modal-placeholder');

  placeholder.innerHTML = `
    <div class="med-modal-overlay">
      <div class="med-modal">
        <div class="med-modal-header">
          <div class="med-modal-title">
            <i data-lucide="truck" class="text-success"></i>
            <span>${isEdit ? `Edit Vendor (VEND-${vendor.id})` : 'Add New Vendor'}</span>
          </div>
          <button class="btn btn-sm btn-outline" id="btn-close-vend-modal">✕</button>
        </div>
        <form id="vendor-form">
          <div class="med-modal-body">
            <div class="form-grid">
              <div class="form-group">
                <label class="form-label">Vendor / Company Name *</label>
                <input type="text" class="form-input" id="vend-name" required value="${escapeHtml(vendor?.name || '')}" placeholder="e.g. Apollo Med Logistics">
              </div>
              <div class="form-group">
                <label class="form-label">Contact Person</label>
                <input type="text" class="form-input" id="vend-contact" value="${escapeHtml(vendor?.contactPerson || '')}" placeholder="e.g. Raghav Menon">
              </div>
              <div class="form-group">
                <label class="form-label">Phone Number *</label>
                <input type="tel" class="form-input" id="vend-phone" required value="${escapeHtml(vendor?.phone || '')}" placeholder="+91 98101 11223">
              </div>
              <div class="form-group">
                <label class="form-label">Email Address</label>
                <input type="email" class="form-input" id="vend-email" value="${escapeHtml(vendor?.email || '')}" placeholder="orders@vendor.com">
              </div>
              <div class="form-group">
                <label class="form-label">GST Number</label>
                <input type="text" class="form-input" id="vend-gst" value="${escapeHtml(vendor?.gstNumber || '')}" placeholder="e.g. 27AABCA1122D1Z8">
              </div>
              <div class="form-group">
                <label class="form-label">Pending Payment (₹)</label>
                <input type="number" min="0" step="0.01" class="form-input" id="vend-pending" value="${Number(vendor?.pendingPayment || 0)}">
              </div>
              <div class="form-group">
                <label class="form-label">Status</label>
                <select class="form-select" id="vend-status">
                  <option value="ACTIVE" ${(!vendor || vendor.status === 'ACTIVE') ? 'selected' : ''}>ACTIVE</option>
                  <option value="INACTIVE" ${vendor?.status === 'INACTIVE' ? 'selected' : ''}>INACTIVE</option>
                </select>
              </div>
              <div class="form-group col-span-2">
                <label class="form-label">Address</label>
                <input type="text" class="form-input" id="vend-address" value="${escapeHtml(vendor?.address || '')}" placeholder="Warehouse / Office address">
              </div>
              <div class="form-group col-span-2">
                <label class="form-label">Notes</label>
                <textarea class="form-textarea" id="vend-notes" rows="2" placeholder="Payment terms, delivery schedule...">${escapeHtml(vendor?.notes || '')}</textarea>
              </div>
            </div>
          </div>
          <div class="med-modal-footer">
            <button type="button" class="btn btn-outline" id="btn-cancel-vend-modal">Cancel</button>
            <button type="submit" class="btn btn-primary" id="btn-save-vend">
              <i data-lucide="save"></i> ${isEdit ? 'Save Changes' : 'Create Vendor'}
            </button>
          </div>
        </form>
      </div>
    </div>
  `;

  const closeModal = () => { placeholder.innerHTML = ''; };
  document.getElementById('btn-close-vend-modal').addEventListener('click', closeModal);
  document.getElementById('btn-cancel-vend-modal').addEventListener('click', closeModal);

  document.getElementById('vendor-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const saveBtn = document.getElementById('btn-save-vend');
    const pendingVal = parseFloat(document.getElementById('vend-pending').value || '0');
    if (isNaN(pendingVal) || pendingVal < 0) {
      toast.error('Validation Error', 'Pending payment must be non-negative.');
      return;
    }

    const payload = {
      name: document.getElementById('vend-name').value.trim(),
      contactPerson: document.getElementById('vend-contact').value.trim() || null,
      phone: document.getElementById('vend-phone').value.trim(),
      email: document.getElementById('vend-email').value.trim() || null,
      gstNumber: document.getElementById('vend-gst').value.trim() || null,
      pendingPayment: pendingVal,
      status: document.getElementById('vend-status').value,
      address: document.getElementById('vend-address').value.trim() || null,
      notes: document.getElementById('vend-notes').value.trim() || null
    };

    try {
      saveBtn.disabled = true;
      saveBtn.innerHTML = `<span class="spinner-border spinner-border-sm"></span> Saving...`;
      if (isEdit) {
        await api.updateVendor(vendor.id, payload);
        toast.success('Vendor Updated', `${payload.name} updated successfully.`);
      } else {
        await api.createVendor(payload);
        toast.success('Vendor Created', `${payload.name} added successfully.`);
      }
      closeModal();
      loadVendors();
    } catch (err) {
      toast.error('Save Failed', err.message);
      saveBtn.disabled = false;
      saveBtn.innerHTML = `<i data-lucide="save"></i> ${isEdit ? 'Save Changes' : 'Create Vendor'}`;
      if (window.lucide) window.lucide.createIcons();
    }
  });

  if (window.lucide) window.lucide.createIcons();
}

async function openVendorDetailsModal(id) {
  const placeholder = document.getElementById('vendor-modal-placeholder');
  placeholder.innerHTML = `
    <div class="med-modal-overlay">
      <div class="med-modal med-modal-lg">
        <div class="med-modal-body p-5 text-center">
          <div class="spinner-border text-success"></div>
          <p class="mt-2 text-muted small">Loading vendor purchase history...</p>
        </div>
      </div>
    </div>
  `;

  try {
    const res = await api.getVendor(id);
    const v = res.data;
    const history = v.purchaseHistory || [];

    const historyRows = history.length > 0 ? history.map(p => `
      <tr>
        <td>
          <div class="fw-bold font-monospace text-dark">${escapeHtml(p.purchaseNumber)}</div>
          <div class="small text-muted">Inv: ${escapeHtml(p.invoiceNumber)}</div>
        </td>
        <td class="small">${formatDate(p.orderDate)}</td>
        <td class="text-center">${p.itemsCount}</td>
        <td class="fw-bold">₹${Number(p.totalAmount).toFixed(2)}</td>
        <td class="fw-semibold ${Number(p.pendingAmount) > 0 ? 'text-danger' : 'text-success'}">₹${Number(p.pendingAmount).toFixed(2)}</td>
        <td><span class="badge-status ${p.status === 'RECEIVED' ? 'badge-instock' : (p.status === 'PENDING' ? 'badge-lowstock' : 'badge-inactive')}">${p.status}</span></td>
      </tr>
    `).join('') : `
      <tr><td colspan="6" class="text-center text-muted py-4">No purchase orders placed with this vendor yet.</td></tr>
    `;

    placeholder.innerHTML = `
      <div class="med-modal-overlay">
        <div class="med-modal med-modal-lg">
          <div class="med-modal-header">
            <div class="med-modal-title">
              <i data-lucide="truck" class="text-success"></i>
              <span>${escapeHtml(v.name)} <span class="text-muted fw-normal small">(VEND-${v.id})</span></span>
            </div>
            <button class="btn btn-sm btn-outline" id="btn-close-vend-detail">✕</button>
          </div>
          <div class="med-modal-body">
            <div class="row g-3 mb-4">
              <div class="col-md-6">
                <div class="p-3 bg-light rounded border h-100">
                  <div class="small fw-bold text-uppercase text-muted mb-2">Vendor Information</div>
                  <div class="small mb-1"><strong>Contact:</strong> ${escapeHtml(v.contactPerson || '—')}</div>
                  <div class="small mb-1"><strong>Phone:</strong> ${escapeHtml(v.phone)}</div>
                  <div class="small mb-1"><strong>Email:</strong> ${escapeHtml(v.email || '—')}</div>
                  <div class="small mb-1"><strong>GSTIN:</strong> ${escapeHtml(v.gstNumber || '—')}</div>
                  <div class="small"><strong>Address:</strong> ${escapeHtml(v.address || '—')}</div>
                </div>
              </div>
              <div class="col-md-6">
                <div class="row g-2 h-100">
                  <div class="col-6">
                    <div class="p-3 bg-light rounded border h-100 text-center d-flex flex-column justify-content-center">
                      <div class="small text-muted fw-semibold">RECEIVED PURCHASES</div>
                      <div class="fs-4 fw-bold text-dark">₹${Number(v.totalPurchasedAmount || 0).toFixed(2)}</div>
                      <div class="small text-muted">${v.totalOrders || 0} Total Orders</div>
                    </div>
                  </div>
                  <div class="col-6">
                    <div class="p-3 rounded border h-100 text-center d-flex flex-column justify-content-center" style="background: ${Number(v.pendingPayment) > 0 ? '#fef2f2' : 'var(--primary-50)'};">
                      <div class="small fw-semibold ${Number(v.pendingPayment) > 0 ? 'text-danger' : 'text-success'}">PENDING PAYMENT</div>
                      <div class="fs-4 fw-bold ${Number(v.pendingPayment) > 0 ? 'text-danger' : 'text-success'}">₹${Number(v.pendingPayment || 0).toFixed(2)}</div>
                      <div class="small text-muted">Outstanding Balance</div>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <h6 class="fw-bold mb-2">Vendor Purchase History</h6>
            <div class="med-table-wrapper border rounded">
              <table class="med-table">
                <thead>
                  <tr>
                    <th>PO / Invoice</th>
                    <th>Order Date</th>
                    <th class="text-center">Items</th>
                    <th>Total</th>
                    <th>Pending</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>${historyRows}</tbody>
              </table>
            </div>
          </div>
          <div class="med-modal-footer">
            <button class="btn btn-outline" id="btn-close-vend-detail-2">Close</button>
          </div>
        </div>
      </div>
    `;

    const closeFn = () => { placeholder.innerHTML = ''; };
    document.getElementById('btn-close-vend-detail').addEventListener('click', closeFn);
    document.getElementById('btn-close-vend-detail-2').addEventListener('click', closeFn);
    if (window.lucide) window.lucide.createIcons();
  } catch (err) {
    placeholder.innerHTML = '';
    toast.error('Load Failed', err.message);
  }
}

async function handleDeleteVendor(id, name) {
  if (!confirm(`Delete vendor "${name}"?`)) return;
  try {
    await api.deleteVendor(id);
    toast.success('Vendor Deleted', `${name} removed successfully.`);
    loadVendors();
  } catch (err) {
    toast.error('Delete Failed', err.message);
  }
}

function renderPagination() {
  if (state.totalPages <= 1) return '';
  return `
    <div class="p-3 border-top d-flex justify-content-between align-items-center">
      <div class="small text-muted">Page ${state.page + 1} of ${state.totalPages}</div>
      <div class="d-flex gap-2">
        <button class="btn btn-outline btn-sm" id="vend-prev-page" ${state.page === 0 ? 'disabled' : ''}>Previous</button>
        <button class="btn btn-outline btn-sm" id="vend-next-page" ${state.page + 1 >= state.totalPages ? 'disabled' : ''}>Next</button>
      </div>
    </div>
  `;
}

function attachPaginationEvents() {
  const prev = document.getElementById('vend-prev-page');
  const next = document.getElementById('vend-next-page');
  if (prev) prev.addEventListener('click', () => { state.page = Math.max(0, state.page - 1); loadVendors(); });
  if (next) next.addEventListener('click', () => { state.page = Math.min(state.totalPages - 1, state.page + 1); loadVendors(); });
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
