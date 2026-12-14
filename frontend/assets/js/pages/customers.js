/* =================================================================
   MEDIPOINT CUSTOMER MANAGEMENT MODULE (PHASE 3 - MODULE 7)
   Features: Add, Edit, Delete, Search (Name/Phone/ID), Purchase History
   ================================================================= */

import { api } from '../api.js';
import { auth } from '../auth.js';
import { toast } from '../components/toast.js';

let state = {
  customers: [],
  page: 0,
  totalPages: 1,
  totalElements: 0,
  searchQuery: '',
  statusFilter: '',
  loading: false
};

export async function renderCustomersPage() {
  return `
    <div class="customers-container animate-fade-in">
      <div class="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-3">
        <div>
          <h2 class="fw-bold mb-1" style="color: var(--slate-900);">Customer Management</h2>
          <p class="text-muted small mb-0">Manage customer profiles, search by name, phone, or ID, and view purchase history & spending.</p>
        </div>
        <button class="btn btn-primary shadow-sm" id="btn-add-customer">
          <i data-lucide="user-plus"></i>
          <span>Add Customer</span>
        </button>
      </div>

      <!-- Search & Filter Toolbar -->
      <div class="med-card mb-4 p-3">
        <div class="d-flex flex-wrap gap-3 align-items-center justify-content-between">
          <div class="d-flex flex-wrap gap-2 flex-grow-1 align-items-center" style="max-width: 620px;">
            <div class="header-search flex-grow-1" style="width: auto; min-width: 260px;">
              <i data-lucide="search"></i>
              <input type="text" id="customer-search-input" placeholder="Search by name, phone number, email, or ID..." value="${escapeHtml(state.searchQuery)}">
            </div>
            <select class="form-select w-auto" id="customer-status-filter" style="min-width: 130px; font-size: 0.875rem;">
              <option value="">All Statuses</option>
              <option value="ACTIVE" ${state.statusFilter === 'ACTIVE' ? 'selected' : ''}>Active</option>
              <option value="INACTIVE" ${state.statusFilter === 'INACTIVE' ? 'selected' : ''}>Inactive</option>
            </select>
          </div>
          <div class="text-muted small" id="customer-count-badge">Loading customers...</div>
        </div>
      </div>

      <!-- Customers Table -->
      <div class="med-card" id="customer-table-container">
        <div class="p-5 text-center">
          <div class="spinner-border text-success" role="status"></div>
          <p class="mt-2 text-muted small">Loading customer directory from MySQL...</p>
        </div>
      </div>

      <div id="customer-modal-placeholder"></div>
    </div>
  `;
}

export function attachCustomersEvents() {
  const searchInput = document.getElementById('customer-search-input');
  const statusFilter = document.getElementById('customer-status-filter');
  const btnAdd = document.getElementById('btn-add-customer');

  let timer = null;
  if (searchInput) {
    searchInput.addEventListener('input', (e) => {
      clearTimeout(timer);
      timer = setTimeout(() => {
        state.searchQuery = e.target.value.trim();
        state.page = 0;
        loadCustomers();
      }, 280);
    });
  }

  if (statusFilter) {
    statusFilter.addEventListener('change', (e) => {
      state.statusFilter = e.target.value;
      state.page = 0;
      loadCustomers();
    });
  }

  if (btnAdd) {
    btnAdd.addEventListener('click', () => openCustomerFormModal());
  }

  loadCustomers();
}

async function loadCustomers() {
  const container = document.getElementById('customer-table-container');
  const badge = document.getElementById('customer-count-badge');
  if (!container) return;

  try {
    state.loading = true;
    const res = await api.getCustomers({
      query: state.searchQuery,
      status: state.statusFilter,
      page: state.page,
      size: 15
    });

    const pageData = res.data;
    state.customers = pageData.content || [];
    state.totalPages = pageData.totalPages || 1;
    state.totalElements = pageData.totalElements || 0;

    if (badge) {
      badge.textContent = `Showing ${state.customers.length} of ${state.totalElements} customers`;
    }

    renderCustomersTable(container);
  } catch (err) {
    console.error('Failed to load customers:', err);
    container.innerHTML = `
      <div class="p-5 text-center text-danger">
        <i data-lucide="alert-circle" style="width: 44px; height: 44px;" class="mb-2"></i>
        <div class="fw-bold">Unable to load customers</div>
        <div class="small text-muted mt-1">${escapeHtml(err.message)}</div>
      </div>
    `;
    if (window.lucide) window.lucide.createIcons();
  } finally {
    state.loading = false;
  }
}

function renderCustomersTable(container) {
  const isOwner = auth.isOwner();

  if (state.customers.length === 0) {
    container.innerHTML = `
      <div class="empty-state">
        <div class="empty-state-icon"><i data-lucide="users"></i></div>
        <h4 class="fw-bold text-dark">No customers found</h4>
        <p class="text-muted small mb-3">
          ${state.searchQuery ? `No customers matched "${escapeHtml(state.searchQuery)}".` : 'Add your first pharmacy customer to track purchase history.'}
        </p>
        <button class="btn btn-primary" id="btn-empty-add-customer">
          <i data-lucide="user-plus"></i> Add Customer
        </button>
      </div>
    `;
    const emptyBtn = document.getElementById('btn-empty-add-customer');
    if (emptyBtn) emptyBtn.addEventListener('click', () => openCustomerFormModal());
    if (window.lucide) window.lucide.createIcons();
    return;
  }

  const rows = state.customers.map(c => `
    <tr>
      <td><span class="font-monospace fw-semibold text-muted small">CUST-${c.id}</span></td>
      <td>
        <div class="fw-bold text-dark">${escapeHtml(c.name)}</div>
        <div class="small text-muted">${escapeHtml(c.email || 'No email')}</div>
      </td>
      <td class="fw-semibold">${escapeHtml(c.phone)}</td>
      <td class="small text-muted" style="max-width: 200px;">${escapeHtml(c.address || '—')}</td>
      <td class="text-center"><span class="badge bg-light text-dark fw-bold">${c.totalPurchases || 0}</span></td>
      <td class="fw-bold text-success">₹${Number(c.totalSpending || 0).toFixed(2)}</td>
      <td class="small text-muted">${formatDate(c.lastPurchaseDate)}</td>
      <td>
        <span class="badge-status ${c.status === 'ACTIVE' ? 'badge-instock' : 'badge-inactive'}">${c.status}</span>
      </td>
      <td>
        <div class="d-flex gap-1">
          <button class="btn btn-outline btn-sm btn-view-cust" data-id="${c.id}" title="View Details & History">
            <i data-lucide="eye" style="width: 14px; height: 14px;"></i>
          </button>
          <button class="btn btn-outline btn-sm btn-edit-cust" data-id="${c.id}" title="Edit Customer">
            <i data-lucide="edit-2" style="width: 14px; height: 14px;"></i>
          </button>
          ${isOwner ? `
            <button class="btn btn-danger-outline btn-sm btn-del-cust" data-id="${c.id}" data-name="${escapeHtml(c.name)}" title="Delete Customer">
              <i data-lucide="trash-2" style="width: 14px; height: 14px;"></i>
            </button>
          ` : ''}
        </div>
      </td>
    </tr>
  `).join('');

  container.innerHTML = `
    <div class="med-table-wrapper">
      <table class="med-table">
        <thead>
          <tr>
            <th>ID</th>
            <th>Customer</th>
            <th>Phone</th>
            <th>Address</th>
            <th class="text-center">Purchases</th>
            <th>Total Spending</th>
            <th>Last Purchase</th>
            <th>Status</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>${rows}</tbody>
      </table>
    </div>
    ${renderPagination()}
  `;

  container.querySelectorAll('.btn-view-cust').forEach(btn => {
    btn.addEventListener('click', () => openCustomerDetailsModal(btn.getAttribute('data-id')));
  });
  container.querySelectorAll('.btn-edit-cust').forEach(btn => {
    btn.addEventListener('click', () => {
      const cust = state.customers.find(c => String(c.id) === btn.getAttribute('data-id'));
      if (cust) openCustomerFormModal(cust);
    });
  });
  container.querySelectorAll('.btn-del-cust').forEach(btn => {
    btn.addEventListener('click', () => handleDeleteCustomer(btn.getAttribute('data-id'), btn.getAttribute('data-name')));
  });

  attachPaginationEvents();
  if (window.lucide) window.lucide.createIcons();
}

function openCustomerFormModal(customer = null) {
  const isEdit = !!customer;
  const placeholder = document.getElementById('customer-modal-placeholder');

  placeholder.innerHTML = `
    <div class="med-modal-overlay">
      <div class="med-modal">
        <div class="med-modal-header">
          <div class="med-modal-title">
            <i data-lucide="${isEdit ? 'user-cog' : 'user-plus'}" class="text-success"></i>
            <span>${isEdit ? `Edit Customer (CUST-${customer.id})` : 'Add New Customer'}</span>
          </div>
          <button class="btn btn-sm btn-outline" id="btn-close-cust-modal">✕</button>
        </div>
        <form id="customer-form">
          <div class="med-modal-body">
            <div class="form-grid">
              <div class="form-group">
                <label class="form-label">Customer Name *</label>
                <input type="text" class="form-input" id="cust-name" required value="${escapeHtml(customer?.name || '')}" placeholder="e.g. Rajesh Kumar">
              </div>
              <div class="form-group">
                <label class="form-label">Phone Number *</label>
                <input type="tel" class="form-input" id="cust-phone" required value="${escapeHtml(customer?.phone || '')}" placeholder="e.g. +91 98201 12345">
              </div>
              <div class="form-group">
                <label class="form-label">Email Address</label>
                <input type="email" class="form-input" id="cust-email" value="${escapeHtml(customer?.email || '')}" placeholder="customer@example.com">
              </div>
              <div class="form-group">
                <label class="form-label">Status</label>
                <select class="form-select" id="cust-status">
                  <option value="ACTIVE" ${(!customer || customer.status === 'ACTIVE') ? 'selected' : ''}>ACTIVE</option>
                  <option value="INACTIVE" ${customer?.status === 'INACTIVE' ? 'selected' : ''}>INACTIVE</option>
                </select>
              </div>
              <div class="form-group col-span-2">
                <label class="form-label">Address</label>
                <input type="text" class="form-input" id="cust-address" value="${escapeHtml(customer?.address || '')}" placeholder="Street, Area, City">
              </div>
              <div class="form-group col-span-2">
                <label class="form-label">Notes / Medical Preferences</label>
                <textarea class="form-textarea" id="cust-notes" rows="2" placeholder="Optional allergies, chronic prescriptions, or remarks...">${escapeHtml(customer?.notes || '')}</textarea>
              </div>
            </div>
          </div>
          <div class="med-modal-footer">
            <button type="button" class="btn btn-outline" id="btn-cancel-cust-modal">Cancel</button>
            <button type="submit" class="btn btn-primary" id="btn-save-cust">
              <i data-lucide="save"></i> ${isEdit ? 'Save Changes' : 'Create Customer'}
            </button>
          </div>
        </form>
      </div>
    </div>
  `;

  const closeModal = () => { placeholder.innerHTML = ''; };
  document.getElementById('btn-close-cust-modal').addEventListener('click', closeModal);
  document.getElementById('btn-cancel-cust-modal').addEventListener('click', closeModal);

  document.getElementById('customer-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const saveBtn = document.getElementById('btn-save-cust');
    const payload = {
      name: document.getElementById('cust-name').value.trim(),
      phone: document.getElementById('cust-phone').value.trim(),
      email: document.getElementById('cust-email').value.trim() || null,
      status: document.getElementById('cust-status').value,
      address: document.getElementById('cust-address').value.trim() || null,
      notes: document.getElementById('cust-notes').value.trim() || null
    };

    if (!payload.name || !payload.phone) {
      toast.error('Validation Error', 'Customer name and phone number are required.');
      return;
    }

    try {
      saveBtn.disabled = true;
      saveBtn.innerHTML = `<span class="spinner-border spinner-border-sm"></span> Saving...`;
      if (isEdit) {
        await api.updateCustomer(customer.id, payload);
        toast.success('Customer Updated', `${payload.name} updated successfully.`);
      } else {
        await api.createCustomer(payload);
        toast.success('Customer Created', `${payload.name} added to directory.`);
      }
      closeModal();
      loadCustomers();
    } catch (err) {
      toast.error('Save Failed', err.message);
      saveBtn.disabled = false;
      saveBtn.innerHTML = `<i data-lucide="save"></i> ${isEdit ? 'Save Changes' : 'Create Customer'}`;
      if (window.lucide) window.lucide.createIcons();
    }
  });

  if (window.lucide) window.lucide.createIcons();
}

async function openCustomerDetailsModal(id) {
  const placeholder = document.getElementById('customer-modal-placeholder');
  placeholder.innerHTML = `
    <div class="med-modal-overlay">
      <div class="med-modal med-modal-lg">
        <div class="med-modal-body p-5 text-center">
          <div class="spinner-border text-success"></div>
          <p class="mt-2 text-muted small">Loading customer profile and purchase history...</p>
        </div>
      </div>
    </div>
  `;

  try {
    const res = await api.getCustomer(id);
    const c = res.data;
    const history = c.purchaseHistory || [];

    const historyRows = history.length > 0 ? history.map(s => `
      <tr>
        <td>
          <div class="fw-bold font-monospace text-dark">${escapeHtml(s.invoiceNumber)}</div>
          <div class="small text-muted">${formatDate(s.saleDate)}</div>
        </td>
        <td class="text-center">${s.itemsCount}</td>
        <td class="fw-bold text-success">₹${Number(s.totalAmount).toFixed(2)}</td>
        <td><span class="badge bg-light text-dark">${s.paymentMethod}</span></td>
        <td><span class="badge-status ${s.paymentStatus === 'PAID' ? 'badge-instock' : 'badge-lowstock'}">${s.paymentStatus}</span></td>
        <td class="small text-muted">${escapeHtml(s.workerName || 'Staff')}</td>
      </tr>
    `).join('') : `
      <tr><td colspan="6" class="text-center text-muted py-4">No purchase invoices linked to this customer yet.</td></tr>
    `;

    placeholder.innerHTML = `
      <div class="med-modal-overlay">
        <div class="med-modal med-modal-lg">
          <div class="med-modal-header">
            <div class="med-modal-title">
              <i data-lucide="user" class="text-success"></i>
              <span>${escapeHtml(c.name)} <span class="text-muted fw-normal small">(CUST-${c.id})</span></span>
            </div>
            <button class="btn btn-sm btn-outline" id="btn-close-cust-detail">✕</button>
          </div>
          <div class="med-modal-body">
            <div class="row g-3 mb-4">
              <div class="col-md-6">
                <div class="p-3 bg-light rounded border h-100">
                  <div class="small fw-bold text-uppercase text-muted mb-2">Contact Details</div>
                  <div class="small mb-1"><strong>Phone:</strong> ${escapeHtml(c.phone)}</div>
                  <div class="small mb-1"><strong>Email:</strong> ${escapeHtml(c.email || '—')}</div>
                  <div class="small mb-1"><strong>Address:</strong> ${escapeHtml(c.address || '—')}</div>
                  ${c.notes ? `<div class="small text-muted mt-2"><strong>Notes:</strong> ${escapeHtml(c.notes)}</div>` : ''}
                </div>
              </div>
              <div class="col-md-6">
                <div class="row g-2 h-100">
                  <div class="col-6">
                    <div class="p-3 bg-light rounded border h-100 text-center d-flex flex-column justify-content-center">
                      <div class="small text-muted fw-semibold">TOTAL PURCHASES</div>
                      <div class="fs-2 fw-bold text-dark">${c.totalPurchases || 0}</div>
                      <div class="small text-muted">Invoices Linked</div>
                    </div>
                  </div>
                  <div class="col-6">
                    <div class="p-3 rounded border h-100 text-center d-flex flex-column justify-content-center" style="background: var(--primary-50);">
                      <div class="small text-success fw-semibold">TOTAL SPENDING</div>
                      <div class="fs-3 fw-bold text-success">₹${Number(c.totalSpending || 0).toFixed(2)}</div>
                      <div class="small text-muted">Lifetime Value</div>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <h6 class="fw-bold mb-2">Purchase & Invoice History</h6>
            <div class="med-table-wrapper border rounded">
              <table class="med-table">
                <thead>
                  <tr>
                    <th>Invoice</th>
                    <th class="text-center">Items</th>
                    <th>Amount</th>
                    <th>Method</th>
                    <th>Status</th>
                    <th>Billed By</th>
                  </tr>
                </thead>
                <tbody>${historyRows}</tbody>
              </table>
            </div>
          </div>
          <div class="med-modal-footer">
            <button class="btn btn-outline" id="btn-close-cust-detail-2">Close</button>
          </div>
        </div>
      </div>
    `;

    const closeFn = () => { placeholder.innerHTML = ''; };
    document.getElementById('btn-close-cust-detail').addEventListener('click', closeFn);
    document.getElementById('btn-close-cust-detail-2').addEventListener('click', closeFn);
    if (window.lucide) window.lucide.createIcons();
  } catch (err) {
    placeholder.innerHTML = '';
    toast.error('Load Failed', err.message);
  }
}

async function handleDeleteCustomer(id, name) {
  if (!confirm(`Delete customer "${name}"? Historical sales invoices will be preserved.`)) return;
  try {
    await api.deleteCustomer(id);
    toast.success('Customer Deleted', `${name} removed from customer directory.`);
    loadCustomers();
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
        <button class="btn btn-outline btn-sm" id="cust-prev-page" ${state.page === 0 ? 'disabled' : ''}>Previous</button>
        <button class="btn btn-outline btn-sm" id="cust-next-page" ${state.page + 1 >= state.totalPages ? 'disabled' : ''}>Next</button>
      </div>
    </div>
  `;
}

function attachPaginationEvents() {
  const prev = document.getElementById('cust-prev-page');
  const next = document.getElementById('cust-next-page');
  if (prev) prev.addEventListener('click', () => { state.page = Math.max(0, state.page - 1); loadCustomers(); });
  if (next) next.addEventListener('click', () => { state.page = Math.min(state.totalPages - 1, state.page + 1); loadCustomers(); });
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
