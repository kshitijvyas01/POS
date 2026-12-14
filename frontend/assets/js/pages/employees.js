/* =================================================================
   MEDIPOINT EMPLOYEE & STAFF MANAGEMENT MODULE (PHASE 3 - MODULE 12)
   Features: Add/Edit/Delete Employees, Owner/Worker Roles,
             Activity Tracking, Sales Performance Leaderboard
   Owner Access Only
   ================================================================= */

import { api } from '../api.js';
import { auth } from '../auth.js';
import { toast } from '../components/toast.js';

let state = {
  activeTab: 'directory', // 'directory', 'performance', 'activities'
  employees: [],
  activities: [],
  searchQuery: '',
  roleFilter: '',
  statusFilter: '',
  activityModuleFilter: '',
  activityPage: 0,
  activityTotalPages: 1
};

export async function renderEmployeesPage() {
  return `
    <div class="employees-container animate-fade-in">
      <div class="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-3">
        <div>
          <h2 class="fw-bold mb-1" style="color: var(--slate-900);">Employee & Staff Management</h2>
          <p class="text-muted small mb-0">Manage Owner and Worker accounts, track staff activity logs, and monitor counter sales performance.</p>
        </div>
        <button class="btn btn-primary shadow-sm" id="btn-add-employee">
          <i data-lucide="user-plus"></i>
          <span>Add Employee</span>
        </button>
      </div>

      <!-- Tabs -->
      <div class="nav-tabs-custom mb-3">
        <button class="nav-tab-btn ${state.activeTab === 'directory' ? 'active' : ''}" data-tab="directory">Staff Directory</button>
        <button class="nav-tab-btn ${state.activeTab === 'performance' ? 'active' : ''}" data-tab="performance">Sales Performance</button>
        <button class="nav-tab-btn ${state.activeTab === 'activities' ? 'active' : ''}" data-tab="activities">Activity Audit Log</button>
      </div>

      <div id="employees-tab-content">
        <div class="med-card p-5 text-center">
          <div class="spinner-border text-success"></div>
          <p class="mt-2 text-muted small">Loading staff records...</p>
        </div>
      </div>

      <div id="employee-modal-placeholder"></div>
    </div>
  `;
}

export function attachEmployeesEvents() {
  document.querySelectorAll('.employees-container .nav-tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.employees-container .nav-tab-btn').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      state.activeTab = btn.getAttribute('data-tab');
      loadTabContent();
    });
  });

  const btnAdd = document.getElementById('btn-add-employee');
  if (btnAdd) btnAdd.addEventListener('click', () => openEmployeeFormModal());

  loadTabContent();
}

async function loadTabContent() {
  const container = document.getElementById('employees-tab-content');
  if (!container) return;

  if (state.activeTab === 'directory') {
    await renderDirectoryTab(container);
  } else if (state.activeTab === 'performance') {
    await renderPerformanceTab(container);
  } else {
    await renderActivitiesTab(container);
  }
}

async function renderDirectoryTab(container) {
  container.innerHTML = `
    <div class="med-card mb-4 p-3">
      <div class="d-flex flex-wrap gap-2 align-items-center justify-content-between">
        <div class="d-flex flex-wrap gap-2 flex-grow-1" style="max-width: 680px;">
          <div class="header-search flex-grow-1" style="width: auto; min-width: 220px;">
            <i data-lucide="search"></i>
            <input type="text" id="emp-search-input" placeholder="Search by name, email, phone, or designation..." value="${escapeHtml(state.searchQuery)}">
          </div>
          <select class="form-select w-auto" id="emp-role-filter" style="font-size: 0.875rem;">
            <option value="">All Roles</option>
            <option value="OWNER" ${state.roleFilter === 'OWNER' ? 'selected' : ''}>OWNER</option>
            <option value="WORKER" ${state.roleFilter === 'WORKER' ? 'selected' : ''}>WORKER</option>
          </select>
          <select class="form-select w-auto" id="emp-status-filter" style="font-size: 0.875rem;">
            <option value="">All Statuses</option>
            <option value="ACTIVE" ${state.statusFilter === 'ACTIVE' ? 'selected' : ''}>ACTIVE</option>
            <option value="INACTIVE" ${state.statusFilter === 'INACTIVE' ? 'selected' : ''}>INACTIVE</option>
          </select>
        </div>
        <div class="small text-muted" id="emp-count-badge">Loading...</div>
      </div>
    </div>
    <div class="med-card" id="emp-table-wrap">
      <div class="p-5 text-center"><div class="spinner-border text-success"></div></div>
    </div>
  `;

  let timer = null;
  document.getElementById('emp-search-input')?.addEventListener('input', (e) => {
    clearTimeout(timer);
    timer = setTimeout(() => { state.searchQuery = e.target.value.trim(); loadEmployeesTable(); }, 250);
  });
  document.getElementById('emp-role-filter')?.addEventListener('change', (e) => { state.roleFilter = e.target.value; loadEmployeesTable(); });
  document.getElementById('emp-status-filter')?.addEventListener('change', (e) => { state.statusFilter = e.target.value; loadEmployeesTable(); });

  await loadEmployeesTable();
}

async function loadEmployeesTable() {
  const wrap = document.getElementById('emp-table-wrap');
  const badge = document.getElementById('emp-count-badge');
  if (!wrap) return;

  try {
    const params = {};
    if (state.searchQuery) params.query = state.searchQuery;
    if (state.roleFilter) params.role = state.roleFilter;
    if (state.statusFilter) params.status = state.statusFilter;

    const res = await api.getEmployees(params);
    state.employees = res.data || [];
    if (badge) badge.textContent = `${state.employees.length} employee(s)`;

    if (state.employees.length === 0) {
      wrap.innerHTML = `
        <div class="empty-state">
          <div class="empty-state-icon"><i data-lucide="user-check"></i></div>
          <h5 class="fw-bold text-dark">No employees found</h5>
          <p class="text-muted small mb-0">Try clearing search filters or add a new staff member.</p>
        </div>
      `;
      if (window.lucide) window.lucide.createIcons();
      return;
    }

    const currentId = auth.getUser()?.id;
    const rows = state.employees.map(emp => {
      const isSelf = currentId === emp.id;
      return `
        <tr>
          <td>
            <div class="fw-bold text-dark">${escapeHtml(emp.fullName)} ${isSelf ? '<span class="badge bg-light text-success small">You</span>' : ''}</div>
            <div class="small text-muted">${escapeHtml(emp.designation || (emp.role === 'OWNER' ? 'Store Owner' : 'Pharmacy Staff'))}</div>
          </td>
          <td>
            <div class="small fw-semibold">${escapeHtml(emp.email)}</div>
            <div class="small text-muted">${escapeHtml(emp.phone || '—')}</div>
          </td>
          <td>
            <span class="badge-role ${emp.role === 'OWNER' ? 'badge-owner' : 'badge-worker'}">${emp.role}</span>
          </td>
          <td>
            <span class="badge-status ${emp.status === 'ACTIVE' ? 'badge-instock' : 'badge-inactive'}">${emp.status}</span>
          </td>
          <td class="text-center fw-bold">${emp.totalSalesCount || 0}</td>
          <td class="fw-bold text-success">₹${Number(emp.totalRevenueGenerated || 0).toFixed(2)}</td>
          <td class="small text-muted">${formatDateTime(emp.lastLoginAt)}</td>
          <td>
            <div class="d-flex gap-1">
              <button class="btn btn-outline btn-sm btn-view-emp" data-id="${emp.id}" title="View Activity & Sales">
                <i data-lucide="eye" style="width: 14px; height: 14px;"></i>
              </button>
              <button class="btn btn-outline btn-sm btn-edit-emp" data-id="${emp.id}" title="Edit Employee">
                <i data-lucide="edit-2" style="width: 14px; height: 14px;"></i>
              </button>
              ${!isSelf ? `
                <button class="btn btn-outline btn-sm btn-toggle-emp" data-id="${emp.id}" title="Toggle Active/Inactive">
                  <i data-lucide="power" style="width: 14px; height: 14px;"></i>
                </button>
                <button class="btn btn-danger-outline btn-sm btn-del-emp" data-id="${emp.id}" data-name="${escapeHtml(emp.fullName)}" title="Delete Employee">
                  <i data-lucide="trash-2" style="width: 14px; height: 14px;"></i>
                </button>
              ` : ''}
            </div>
          </td>
        </tr>
      `;
    }).join('');

    wrap.innerHTML = `
      <div class="med-table-wrapper">
        <table class="med-table">
          <thead>
            <tr>
              <th>Employee</th>
              <th>Contact</th>
              <th>Role</th>
              <th>Status</th>
              <th class="text-center">Bills</th>
              <th>Sales Revenue</th>
              <th>Last Login</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>${rows}</tbody>
        </table>
      </div>
    `;

    wrap.querySelectorAll('.btn-view-emp').forEach(b => b.addEventListener('click', () => openEmployeeDetailsModal(b.getAttribute('data-id'))));
    wrap.querySelectorAll('.btn-edit-emp').forEach(b => {
      b.addEventListener('click', () => {
        const emp = state.employees.find(e => String(e.id) === b.getAttribute('data-id'));
        if (emp) openEmployeeFormModal(emp);
      });
    });
    wrap.querySelectorAll('.btn-toggle-emp').forEach(b => b.addEventListener('click', () => handleToggleStatus(b.getAttribute('data-id'))));
    wrap.querySelectorAll('.btn-del-emp').forEach(b => b.addEventListener('click', () => handleDeleteEmployee(b.getAttribute('data-id'), b.getAttribute('data-name'))));
    if (window.lucide) window.lucide.createIcons();
  } catch (err) {
    wrap.innerHTML = `<div class="p-4 text-center text-danger">${escapeHtml(err.message)}</div>`;
  }
}

async function renderPerformanceTab(container) {
  container.innerHTML = `<div class="med-card p-5 text-center"><div class="spinner-border text-success"></div></div>`;
  try {
    const res = await api.getEmployeePerformance();
    const list = res.data || [];

    const rows = list.map((emp, idx) => `
      <tr>
        <td class="fw-bold text-muted">#${idx + 1}</td>
        <td>
          <div class="fw-bold text-dark">${escapeHtml(emp.fullName)}</div>
          <div class="small text-muted">${escapeHtml(emp.designation || emp.role)}</div>
        </td>
        <td><span class="badge-role ${emp.role === 'OWNER' ? 'badge-owner' : 'badge-worker'}">${emp.role}</span></td>
        <td class="text-center fw-bold">${emp.totalSalesCount || 0}</td>
        <td class="text-center">${emp.totalItemsSold || 0}</td>
        <td class="fw-bold text-success fs-6">₹${Number(emp.totalRevenueGenerated || 0).toFixed(2)}</td>
        <td class="small text-muted">${formatDateTime(emp.lastSaleDate)}</td>
      </tr>
    `).join('');

    container.innerHTML = `
      <div class="med-card">
        <div class="med-card-header">
          <div>
            <h5 class="fw-bold mb-0">Employee Sales Performance</h5>
            <div class="small text-muted">Live counter billing totals aggregated from MySQL sales</div>
          </div>
        </div>
        <div class="med-table-wrapper">
          <table class="med-table">
            <thead>
              <tr>
                <th>Rank</th>
                <th>Employee</th>
                <th>Role</th>
                <th class="text-center">Invoices Billed</th>
                <th class="text-center">Units Sold</th>
                <th>Total Sales Revenue</th>
                <th>Last Bill Date</th>
              </tr>
            </thead>
            <tbody>${rows}</tbody>
          </table>
        </div>
      </div>
    `;
    if (window.lucide) window.lucide.createIcons();
  } catch (err) {
    container.innerHTML = `<div class="med-card p-4 text-center text-danger">${escapeHtml(err.message)}</div>`;
  }
}

async function renderActivitiesTab(container) {
  container.innerHTML = `
    <div class="med-card mb-3 p-3 d-flex justify-content-between align-items-center flex-wrap gap-2">
      <div class="d-flex gap-2 align-items-center">
        <label class="small fw-semibold text-muted">Module:</label>
        <select class="form-select w-auto" id="act-module-filter" style="font-size: 0.875rem;">
          <option value="">All Modules</option>
          ${['AUTH', 'POS', 'CUSTOMERS', 'VENDORS', 'PURCHASES', 'EXPIRY', 'EMPLOYEES'].map(m =>
            `<option value="${m}" ${state.activityModuleFilter === m ? 'selected' : ''}>${m}</option>`
          ).join('')}
        </select>
      </div>
      <div class="small text-muted" id="act-count-badge">Loading activity trail...</div>
    </div>
    <div class="med-card" id="act-table-wrap">
      <div class="p-5 text-center"><div class="spinner-border text-success"></div></div>
    </div>
  `;

  document.getElementById('act-module-filter')?.addEventListener('change', (e) => {
    state.activityModuleFilter = e.target.value;
    state.activityPage = 0;
    loadActivitiesTable();
  });

  await loadActivitiesTable();
}

async function loadActivitiesTable() {
  const wrap = document.getElementById('act-table-wrap');
  const badge = document.getElementById('act-count-badge');
  if (!wrap) return;

  try {
    const params = { page: state.activityPage, size: 20 };
    if (state.activityModuleFilter) params.module = state.activityModuleFilter;

    const res = await api.getEmployeeActivities(params);
    const pageData = res.data;
    state.activities = pageData.content || [];
    state.activityTotalPages = pageData.totalPages || 1;
    if (badge) badge.textContent = `${pageData.totalElements || 0} logged events`;

    if (state.activities.length === 0) {
      wrap.innerHTML = `
        <div class="empty-state">
          <div class="empty-state-icon"><i data-lucide="activity"></i></div>
          <h5 class="fw-bold text-dark">No employee activities recorded yet</h5>
          <p class="text-muted small mb-0">Logins, POS checkouts, and management actions will appear here automatically.</p>
        </div>
      `;
      if (window.lucide) window.lucide.createIcons();
      return;
    }

    const rows = state.activities.map(a => `
      <tr>
        <td class="small text-muted">${formatDateTime(a.createdAt)}</td>
        <td>
          <div class="fw-bold text-dark small">${escapeHtml(a.userName || 'System')}</div>
          <div class="text-muted" style="font-size: 0.72rem;">${escapeHtml(a.userEmail || '')}</div>
        </td>
        <td><span class="badge bg-light text-dark">${escapeHtml(a.module)}</span></td>
        <td><span class="font-monospace small fw-semibold text-success">${escapeHtml(a.action)}</span></td>
        <td class="small">${escapeHtml(a.description)}</td>
        <td class="font-monospace small text-muted">${escapeHtml(a.referenceId || '—')}</td>
      </tr>
    `).join('');

    wrap.innerHTML = `
      <div class="med-table-wrapper">
        <table class="med-table">
          <thead>
            <tr>
              <th>Timestamp</th>
              <th>Employee</th>
              <th>Module</th>
              <th>Action</th>
              <th>Description</th>
              <th>Reference</th>
            </tr>
          </thead>
          <tbody>${rows}</tbody>
        </table>
      </div>
      ${state.activityTotalPages > 1 ? `
        <div class="p-3 border-top d-flex justify-content-between align-items-center">
          <div class="small text-muted">Page ${state.activityPage + 1} of ${state.activityTotalPages}</div>
          <div class="d-flex gap-2">
            <button class="btn btn-outline btn-sm" id="act-prev" ${state.activityPage === 0 ? 'disabled' : ''}>Previous</button>
            <button class="btn btn-outline btn-sm" id="act-next" ${state.activityPage + 1 >= state.activityTotalPages ? 'disabled' : ''}>Next</button>
          </div>
        </div>
      ` : ''}
    `;

    document.getElementById('act-prev')?.addEventListener('click', () => { state.activityPage--; loadActivitiesTable(); });
    document.getElementById('act-next')?.addEventListener('click', () => { state.activityPage++; loadActivitiesTable(); });
    if (window.lucide) window.lucide.createIcons();
  } catch (err) {
    wrap.innerHTML = `<div class="p-4 text-center text-danger">${escapeHtml(err.message)}</div>`;
  }
}

function openEmployeeFormModal(emp = null) {
  const isEdit = !!emp;
  const placeholder = document.getElementById('employee-modal-placeholder');

  placeholder.innerHTML = `
    <div class="med-modal-overlay">
      <div class="med-modal">
        <div class="med-modal-header">
          <div class="med-modal-title">
            <i data-lucide="${isEdit ? 'user-cog' : 'user-plus'}" class="text-success"></i>
            <span>${isEdit ? `Edit Employee: ${escapeHtml(emp.fullName)}` : 'Add New Employee'}</span>
          </div>
          <button class="btn btn-sm btn-outline" id="btn-close-emp-modal">✕</button>
        </div>
        <form id="employee-form">
          <div class="med-modal-body">
            <div class="form-grid">
              <div class="form-group">
                <label class="form-label">Full Name *</label>
                <input type="text" class="form-input" id="emp-name" required value="${escapeHtml(emp?.fullName || '')}" placeholder="e.g. Priya Sharma">
              </div>
              <div class="form-group">
                <label class="form-label">Email Address *</label>
                <input type="email" class="form-input" id="emp-email" required value="${escapeHtml(emp?.email || '')}" placeholder="staff@medipoint.com">
              </div>
              <div class="form-group">
                <label class="form-label">Phone Number *</label>
                <input type="tel" class="form-input" id="emp-phone" required value="${escapeHtml(emp?.phone || '')}" placeholder="+91 98765 43210">
              </div>
              <div class="form-group">
                <label class="form-label">Designation</label>
                <input type="text" class="form-input" id="emp-designation" value="${escapeHtml(emp?.designation || '')}" placeholder="e.g. Pharmacist / Cashier">
              </div>
              <div class="form-group">
                <label class="form-label">Role *</label>
                <select class="form-select" id="emp-role">
                  <option value="WORKER" ${(!emp || emp.role === 'WORKER') ? 'selected' : ''}>WORKER (POS, Customers, Catalog)</option>
                  <option value="OWNER" ${emp?.role === 'OWNER' ? 'selected' : ''}>OWNER (Full Store & Financial Access)</option>
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Account Status *</label>
                <select class="form-select" id="emp-status">
                  <option value="ACTIVE" ${(!emp || emp.status === 'ACTIVE') ? 'selected' : ''}>ACTIVE</option>
                  <option value="INACTIVE" ${emp?.status === 'INACTIVE' ? 'selected' : ''}>INACTIVE</option>
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">${isEdit ? 'New Password (leave blank to keep)' : 'Password * (min 6 chars)'}</label>
                <input type="password" class="form-input" id="emp-password" ${isEdit ? '' : 'required minlength="6"'} placeholder="${isEdit ? 'Optional password reset' : 'Encrypted via BCrypt'}">
              </div>
              <div class="form-group">
                <label class="form-label">Joining Date</label>
                <input type="date" class="form-input" id="emp-joining" value="${emp?.joiningDate || ''}">
              </div>
              <div class="form-group col-span-2">
                <label class="form-label">Address</label>
                <input type="text" class="form-input" id="emp-address" value="${escapeHtml(emp?.address || '')}" placeholder="Residential address">
              </div>
            </div>
          </div>
          <div class="med-modal-footer">
            <button type="button" class="btn btn-outline" id="btn-cancel-emp-modal">Cancel</button>
            <button type="submit" class="btn btn-primary" id="btn-save-emp">
              <i data-lucide="save"></i> ${isEdit ? 'Save Changes' : 'Create Employee'}
            </button>
          </div>
        </form>
      </div>
    </div>
  `;

  const closeFn = () => { placeholder.innerHTML = ''; };
  document.getElementById('btn-close-emp-modal').addEventListener('click', closeFn);
  document.getElementById('btn-cancel-emp-modal').addEventListener('click', closeFn);

  document.getElementById('employee-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const saveBtn = document.getElementById('btn-save-emp');
    const passwordVal = document.getElementById('emp-password').value;

    if (!isEdit && (!passwordVal || passwordVal.trim().length < 6)) {
      toast.error('Validation Error', 'Password must be at least 6 characters long.');
      return;
    }

    const payload = {
      fullName: document.getElementById('emp-name').value.trim(),
      email: document.getElementById('emp-email').value.trim(),
      phone: document.getElementById('emp-phone').value.trim(),
      designation: document.getElementById('emp-designation').value.trim() || null,
      role: document.getElementById('emp-role').value,
      status: document.getElementById('emp-status').value,
      password: passwordVal && passwordVal.trim() ? passwordVal.trim() : null,
      joiningDate: document.getElementById('emp-joining').value || null,
      address: document.getElementById('emp-address').value.trim() || null
    };

    try {
      saveBtn.disabled = true;
      saveBtn.innerHTML = `<span class="spinner-border spinner-border-sm"></span> Saving...`;
      if (isEdit) {
        await api.updateEmployee(emp.id, payload);
        toast.success('Employee Updated', `${payload.fullName} updated successfully.`);
      } else {
        await api.createEmployee(payload);
        toast.success('Employee Created', `${payload.fullName} added (${payload.role}).`);
      }
      closeFn();
      loadTabContent();
    } catch (err) {
      toast.error('Save Failed', err.message);
      saveBtn.disabled = false;
      saveBtn.innerHTML = `<i data-lucide="save"></i> ${isEdit ? 'Save Changes' : 'Create Employee'}`;
      if (window.lucide) window.lucide.createIcons();
    }
  });

  if (window.lucide) window.lucide.createIcons();
}

async function openEmployeeDetailsModal(id) {
  const placeholder = document.getElementById('employee-modal-placeholder');
  placeholder.innerHTML = `
    <div class="med-modal-overlay">
      <div class="med-modal med-modal-lg">
        <div class="med-modal-body p-5 text-center"><div class="spinner-border text-success"></div></div>
      </div>
    </div>
  `;

  try {
    const res = await api.getEmployee(id);
    const emp = res.data;
    const acts = emp.recentActivities || [];
    const sales = emp.recentSales || [];

    const actRows = acts.length > 0 ? acts.map(a => `
      <tr>
        <td class="small text-muted">${formatDateTime(a.createdAt)}</td>
        <td><span class="badge bg-light text-dark">${escapeHtml(a.module)}</span></td>
        <td class="small">${escapeHtml(a.description)}</td>
      </tr>
    `).join('') : `<tr><td colspan="3" class="text-center text-muted py-3">No recent activity logged.</td></tr>`;

    const saleRows = sales.length > 0 ? sales.map(s => `
      <tr>
        <td class="font-monospace small fw-bold">${escapeHtml(s.invoiceNumber)}</td>
        <td class="small">${escapeHtml(s.customerName || 'Walk-in')}</td>
        <td class="fw-bold text-success small">₹${Number(s.totalAmount).toFixed(2)}</td>
        <td class="small text-muted">${formatDateTime(s.saleDate)}</td>
      </tr>
    `).join('') : `<tr><td colspan="4" class="text-center text-muted py-3">No bills processed yet.</td></tr>`;

    placeholder.innerHTML = `
      <div class="med-modal-overlay">
        <div class="med-modal med-modal-lg">
          <div class="med-modal-header">
            <div class="med-modal-title">
              <i data-lucide="user-check" class="text-success"></i>
              <span>${escapeHtml(emp.fullName)}</span>
            </div>
            <button class="btn btn-sm btn-outline" id="btn-close-emp-detail">✕</button>
          </div>
          <div class="med-modal-body">
            <div class="row g-3 mb-4">
              <div class="col-md-6">
                <div class="p-3 bg-light rounded border h-100 small">
                  <div><strong>Email:</strong> ${escapeHtml(emp.email)}</div>
                  <div><strong>Phone:</strong> ${escapeHtml(emp.phone || '—')}</div>
                  <div><strong>Role:</strong> ${emp.role} · <strong>Status:</strong> ${emp.status}</div>
                  <div><strong>Designation:</strong> ${escapeHtml(emp.designation || '—')}</div>
                  <div><strong>Last Login:</strong> ${formatDateTime(emp.lastLoginAt)}</div>
                </div>
              </div>
              <div class="col-md-6">
                <div class="row g-2 h-100">
                  <div class="col-6">
                    <div class="p-3 bg-light rounded border h-100 text-center d-flex flex-column justify-content-center">
                      <div class="small text-muted fw-semibold">BILLS PROCESSED</div>
                      <div class="fs-2 fw-bold text-dark">${emp.totalSalesCount || 0}</div>
                      <div class="small text-muted">${emp.totalItemsSold || 0} units sold</div>
                    </div>
                  </div>
                  <div class="col-6">
                    <div class="p-3 rounded border h-100 text-center d-flex flex-column justify-content-center" style="background: var(--primary-50);">
                      <div class="small text-success fw-semibold">SALES REVENUE</div>
                      <div class="fs-4 fw-bold text-success">₹${Number(emp.totalRevenueGenerated || 0).toFixed(2)}</div>
                      <div class="small text-muted">Total Billed</div>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <h6 class="fw-bold mb-2">Recent Sales</h6>
            <div class="med-table-wrapper border rounded mb-4">
              <table class="med-table">
                <thead><tr><th>Invoice</th><th>Customer</th><th>Amount</th><th>Date</th></tr></thead>
                <tbody>${saleRows}</tbody>
              </table>
            </div>

            <h6 class="fw-bold mb-2">Recent Activity Log</h6>
            <div class="med-table-wrapper border rounded">
              <table class="med-table">
                <thead><tr><th>Time</th><th>Module</th><th>Description</th></tr></thead>
                <tbody>${actRows}</tbody>
              </table>
            </div>
          </div>
          <div class="med-modal-footer">
            <button class="btn btn-outline" id="btn-close-emp-detail-2">Close</button>
          </div>
        </div>
      </div>
    `;

    const closeFn = () => { placeholder.innerHTML = ''; };
    document.getElementById('btn-close-emp-detail').addEventListener('click', closeFn);
    document.getElementById('btn-close-emp-detail-2').addEventListener('click', closeFn);
    if (window.lucide) window.lucide.createIcons();
  } catch (err) {
    placeholder.innerHTML = '';
    toast.error('Load Failed', err.message);
  }
}

async function handleToggleStatus(id) {
  try {
    const res = await api.toggleEmployeeStatus(id);
    toast.success('Status Updated', `Employee is now ${res.data.status}.`);
    loadTabContent();
  } catch (err) {
    toast.error('Action Failed', err.message);
  }
}

async function handleDeleteEmployee(id, name) {
  if (!confirm(`Delete employee "${name}"? Historical sales invoices will remain preserved.`)) return;
  try {
    await api.deleteEmployee(id);
    toast.success('Employee Deleted', `${name} removed.`);
    loadTabContent();
  } catch (err) {
    toast.error('Delete Failed', err.message);
  }
}

function formatDateTime(iso) {
  if (!iso) return '—';
  try {
    return new Date(iso).toLocaleString('en-IN', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  } catch { return iso; }
}

function escapeHtml(str) {
  if (!str) return '';
  return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#039;');
}
