/* =================================================================
   MEDIPOINT PURCHASE MANAGEMENT MODULE (PHASE 3 - MODULE 9)
   Features: Create POs, Multi-medicine batches, Receive/Cancel,
             Stock updated exactly once on RECEIVED, Purchase Invoice
   Owner Access Only
   ================================================================= */

import { api } from '../api.js';
import { toast } from '../components/toast.js';

let state = {
  purchases: [],
  vendors: [],
  catalogMedicines: [],
  page: 0,
  totalPages: 1,
  totalElements: 0,
  searchQuery: '',
  statusFilter: '',
  loading: false
};

export async function renderPurchasesPage() {
  return `
    <div class="purchases-container animate-fade-in">
      <div class="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-3">
        <div>
          <h2 class="fw-bold mb-1" style="color: var(--slate-900);">Purchase Orders & Stock Inward</h2>
          <p class="text-muted small mb-0">Create vendor purchase orders, track batch/expiry inward, and generate purchase invoices. Inventory updates once upon receipt.</p>
        </div>
        <button class="btn btn-primary shadow-sm" id="btn-new-purchase">
          <i data-lucide="plus-circle"></i>
          <span>New Purchase Order</span>
        </button>
      </div>

      <!-- Search & Filter Toolbar -->
      <div class="med-card mb-4 p-3">
        <div class="d-flex flex-wrap gap-3 align-items-center justify-content-between">
          <div class="d-flex flex-wrap gap-2 flex-grow-1 align-items-center" style="max-width: 620px;">
            <div class="header-search flex-grow-1" style="width: auto; min-width: 260px;">
              <i data-lucide="search"></i>
              <input type="text" id="purchase-search-input" placeholder="Search by PO number, invoice #, or vendor..." value="${escapeHtml(state.searchQuery)}">
            </div>
            <select class="form-select w-auto" id="purchase-status-filter" style="min-width: 145px; font-size: 0.875rem;">
              <option value="">All Statuses</option>
              <option value="PENDING" ${state.statusFilter === 'PENDING' ? 'selected' : ''}>PENDING</option>
              <option value="RECEIVED" ${state.statusFilter === 'RECEIVED' ? 'selected' : ''}>RECEIVED</option>
              <option value="CANCELLED" ${state.statusFilter === 'CANCELLED' ? 'selected' : ''}>CANCELLED</option>
            </select>
          </div>
          <div class="text-muted small" id="purchase-count-badge">Loading purchase orders...</div>
        </div>
      </div>

      <!-- Purchases Table -->
      <div class="med-card" id="purchase-table-container">
        <div class="p-5 text-center">
          <div class="spinner-border text-success" role="status"></div>
          <p class="mt-2 text-muted small">Loading purchase orders from MySQL...</p>
        </div>
      </div>

      <div id="purchase-modal-placeholder"></div>
    </div>
  `;
}

export function attachPurchasesEvents() {
  const searchInput = document.getElementById('purchase-search-input');
  const statusFilter = document.getElementById('purchase-status-filter');
  const btnNew = document.getElementById('btn-new-purchase');

  let timer = null;
  if (searchInput) {
    searchInput.addEventListener('input', (e) => {
      clearTimeout(timer);
      timer = setTimeout(() => {
        state.searchQuery = e.target.value.trim();
        state.page = 0;
        loadPurchases();
      }, 280);
    });
  }

  if (statusFilter) {
    statusFilter.addEventListener('change', (e) => {
      state.statusFilter = e.target.value;
      state.page = 0;
      loadPurchases();
    });
  }

  if (btnNew) {
    btnNew.addEventListener('click', () => openCreatePurchaseModal());
  }

  loadPurchases();
}

async function loadPurchases() {
  const container = document.getElementById('purchase-table-container');
  const badge = document.getElementById('purchase-count-badge');
  if (!container) return;

  try {
    state.loading = true;
    const params = { page: state.page, size: 15 };
    if (state.searchQuery) params.query = state.searchQuery;
    if (state.statusFilter) params.status = state.statusFilter;

    const res = await api.getPurchases(params);
    const pageData = res.data;
    state.purchases = pageData.content || [];
    state.totalPages = pageData.totalPages || 1;
    state.totalElements = pageData.totalElements || 0;

    if (badge) {
      badge.textContent = `Showing ${state.purchases.length} of ${state.totalElements} purchase orders`;
    }

    renderPurchasesTable(container);
  } catch (err) {
    console.error('Failed to load purchases:', err);
    container.innerHTML = `
      <div class="p-5 text-center text-danger">
        <i data-lucide="alert-circle" style="width: 44px; height: 44px;" class="mb-2"></i>
        <div class="fw-bold">Unable to load purchase orders</div>
        <div class="small text-muted mt-1">${escapeHtml(err.message)}</div>
      </div>
    `;
    if (window.lucide) window.lucide.createIcons();
  } finally {
    state.loading = false;
  }
}

function renderPurchasesTable(container) {
  if (state.purchases.length === 0) {
    container.innerHTML = `
      <div class="empty-state">
        <div class="empty-state-icon"><i data-lucide="shopping-bag"></i></div>
        <h4 class="fw-bold text-dark">No purchase orders found</h4>
        <p class="text-muted small mb-3">
          ${state.searchQuery || state.statusFilter ? 'Try adjusting your search or status filter.' : 'Create your first vendor purchase order to restock inventory.'}
        </p>
        <button class="btn btn-primary" id="btn-empty-new-po">
          <i data-lucide="plus-circle"></i> New Purchase Order
        </button>
      </div>
    `;
    const btn = document.getElementById('btn-empty-new-po');
    if (btn) btn.addEventListener('click', () => openCreatePurchaseModal());
    if (window.lucide) window.lucide.createIcons();
    return;
  }

  const rows = state.purchases.map(p => {
    const statusBadge = p.status === 'RECEIVED'
      ? '<span class="badge-status badge-instock">RECEIVED</span>'
      : (p.status === 'PENDING'
        ? '<span class="badge-status badge-lowstock">PENDING</span>'
        : '<span class="badge-status badge-inactive">CANCELLED</span>');

    const payBadge = p.paymentStatus === 'PAID'
      ? '<span class="badge bg-success-subtle text-success small">PAID</span>'
      : (p.paymentStatus === 'PARTIAL'
        ? '<span class="badge bg-warning-subtle text-warning-emphasis small">PARTIAL</span>'
        : '<span class="badge bg-danger-subtle text-danger small">PENDING</span>');

    const isPending = p.status === 'PENDING';
    const isCancelled = p.status === 'CANCELLED';

    return `
      <tr>
        <td>
          <div class="fw-bold font-monospace text-dark">${escapeHtml(p.purchaseNumber)}</div>
          <div class="small text-muted">Inv: ${escapeHtml(p.invoiceNumber)}</div>
        </td>
        <td>
          <div class="fw-semibold text-dark">${escapeHtml(p.vendorName)}</div>
          <div class="small text-muted">${formatDate(p.orderDate)}</div>
        </td>
        <td class="text-center"><span class="badge bg-light text-dark">${p.itemsCount}</span></td>
        <td class="fw-bold text-dark">₹${Number(p.totalAmount || 0).toFixed(2)}</td>
        <td>
          <div class="small">Paid: <strong>₹${Number(p.paidAmount || 0).toFixed(2)}</strong></div>
          <div class="small ${Number(p.pendingAmount) > 0 ? 'text-danger fw-semibold' : 'text-muted'}">Due: ₹${Number(p.pendingAmount || 0).toFixed(2)}</div>
        </td>
        <td>${payBadge}</td>
        <td>
          ${statusBadge}
          ${p.stockUpdated ? '<div class="small text-success mt-1" style="font-size: 0.7rem;">✓ Stock Updated</div>' : ''}
        </td>
        <td>
          <div class="d-flex gap-1 flex-wrap">
            <button class="btn btn-outline btn-sm btn-view-po" data-id="${p.id}" title="View & Print Purchase Invoice">
              <i data-lucide="file-text" style="width: 14px; height: 14px;"></i>
            </button>
            ${isPending ? `
              <button class="btn btn-primary btn-sm btn-receive-po" data-id="${p.id}" data-po="${escapeHtml(p.purchaseNumber)}" title="Mark Received & Update Stock">
                <i data-lucide="package-check" style="width: 14px; height: 14px;"></i> Receive
              </button>
              <button class="btn btn-danger-outline btn-sm btn-cancel-po" data-id="${p.id}" data-po="${escapeHtml(p.purchaseNumber)}" title="Cancel Order">
                Cancel
              </button>
            ` : ''}
            ${!isCancelled ? `
              <button class="btn btn-outline btn-sm btn-pay-po" data-id="${p.id}" title="Record Vendor Payment">
                <i data-lucide="indian-rupee" style="width: 14px; height: 14px;"></i>
              </button>
            ` : ''}
            ${!p.stockUpdated ? `
              <button class="btn btn-danger-outline btn-sm btn-del-po" data-id="${p.id}" data-po="${escapeHtml(p.purchaseNumber)}" title="Delete Order">
                <i data-lucide="trash-2" style="width: 14px; height: 14px;"></i>
              </button>
            ` : ''}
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
            <th>PO / Invoice</th>
            <th>Vendor & Date</th>
            <th class="text-center">Items</th>
            <th>Total</th>
            <th>Payments</th>
            <th>Pay Status</th>
            <th>Order Status</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>${rows}</tbody>
      </table>
    </div>
    ${renderPagination()}
  `;

  container.querySelectorAll('.btn-view-po').forEach(b => {
    b.addEventListener('click', () => openPurchaseInvoiceModal(b.getAttribute('data-id')));
  });
  container.querySelectorAll('.btn-receive-po').forEach(b => {
    b.addEventListener('click', () => handleReceivePurchase(b.getAttribute('data-id'), b.getAttribute('data-po')));
  });
  container.querySelectorAll('.btn-cancel-po').forEach(b => {
    b.addEventListener('click', () => handleCancelPurchase(b.getAttribute('data-id'), b.getAttribute('data-po')));
  });
  container.querySelectorAll('.btn-pay-po').forEach(b => {
    b.addEventListener('click', () => {
      const po = state.purchases.find(p => String(p.id) === b.getAttribute('data-id'));
      if (po) openPaymentModal(po);
    });
  });
  container.querySelectorAll('.btn-del-po').forEach(b => {
    b.addEventListener('click', () => handleDeletePurchase(b.getAttribute('data-id'), b.getAttribute('data-po')));
  });

  attachPaginationEvents();
  if (window.lucide) window.lucide.createIcons();
}

async function openCreatePurchaseModal() {
  const placeholder = document.getElementById('purchase-modal-placeholder');
  placeholder.innerHTML = `
    <div class="med-modal-overlay">
      <div class="med-modal med-modal-lg">
        <div class="med-modal-body p-5 text-center">
          <div class="spinner-border text-success"></div>
          <p class="mt-2 text-muted small">Loading vendors and medicine catalog...</p>
        </div>
      </div>
    </div>
  `;

  try {
    const [vendRes, medRes] = await Promise.all([
      api.getActiveVendors(),
      api.getMedicines({ page: 0, size: 100 })
    ]);
    state.vendors = vendRes.data || [];
    state.catalogMedicines = medRes.data?.content || [];

    if (state.vendors.length === 0) {
      placeholder.innerHTML = '';
      toast.warning('No Active Vendors', 'Please add at least one active vendor before creating a purchase order.');
      return;
    }

    const vendorOptions = state.vendors.map(v => `<option value="${v.id}">${escapeHtml(v.name)} (${escapeHtml(v.phone)})</option>`).join('');
    let lineItems = [createEmptyLineItem()];

    const renderModal = () => {
      const medOptions = state.catalogMedicines.map(m =>
        `<option value="${m.id}">${escapeHtml(m.name)} (Batch: ${escapeHtml(m.batchNumber)})</option>`
      ).join('');

      const itemRowsHtml = lineItems.map((item, idx) => `
        <div class="p-3 border rounded mb-2 bg-light po-line-row" data-idx="${idx}">
          <div class="d-flex justify-content-between align-items-center mb-2">
            <span class="small fw-bold text-dark">Medicine Item #${idx + 1}</span>
            ${lineItems.length > 1 ? `<button type="button" class="btn btn-danger-outline btn-sm btn-remove-po-item" data-idx="${idx}">Remove</button>` : ''}
          </div>
          <div class="row g-2">
            <div class="col-md-4">
              <label class="form-label small mb-0">Catalog Template (Optional)</label>
              <select class="form-select form-select-sm po-item-med-select" data-idx="${idx}">
                <option value="">-- Custom / New Medicine --</option>
                ${medOptions}
              </select>
            </div>
            <div class="col-md-4">
              <label class="form-label small mb-0">Medicine Name *</label>
              <input type="text" class="form-input form-control-sm po-item-name" data-idx="${idx}" required value="${escapeHtml(item.medicineName)}" placeholder="e.g. Paracetamol 500mg">
            </div>
            <div class="col-md-4">
              <label class="form-label small mb-0">Batch Number *</label>
              <input type="text" class="form-input form-control-sm po-item-batch" data-idx="${idx}" required value="${escapeHtml(item.batchNumber)}" placeholder="e.g. PCM-2026-X1">
            </div>
            <div class="col-md-3">
              <label class="form-label small mb-0">Mfg Date</label>
              <input type="date" class="form-input form-control-sm po-item-mfg" data-idx="${idx}" value="${item.manufacturingDate}">
            </div>
            <div class="col-md-3">
              <label class="form-label small mb-0">Expiry Date *</label>
              <input type="date" class="form-input form-control-sm po-item-exp" data-idx="${idx}" required value="${item.expiryDate}">
            </div>
            <div class="col-md-2">
              <label class="form-label small mb-0">Qty *</label>
              <input type="number" min="1" class="form-input form-control-sm po-item-qty" data-idx="${idx}" required value="${item.quantity}">
            </div>
            <div class="col-md-2">
              <label class="form-label small mb-0">Buy Price (₹)*</label>
              <input type="number" min="0" step="0.01" class="form-input form-control-sm po-item-price" data-idx="${idx}" required value="${item.purchasePrice}">
            </div>
            <div class="col-md-2">
              <label class="form-label small mb-0">Tax %</label>
              <input type="number" min="0" max="100" step="0.01" class="form-input form-control-sm po-item-tax" data-idx="${idx}" value="${item.taxPercent}">
            </div>
            <div class="col-md-3">
              <label class="form-label small mb-0">Sell Price (₹)</label>
              <input type="number" min="0" step="0.01" class="form-input form-control-sm po-item-sell" data-idx="${idx}" value="${item.sellingPrice}">
            </div>
            <div class="col-md-3">
              <label class="form-label small mb-0">Unit</label>
              <input type="text" class="form-input form-control-sm po-item-unit" data-idx="${idx}" value="${escapeHtml(item.unit)}">
            </div>
            <div class="col-md-6 d-flex align-items-end justify-content-end">
              <div class="small fw-bold text-success" id="po-line-total-${idx}">
                Line Total: ₹${computeLineTotal(item).toFixed(2)}
              </div>
            </div>
          </div>
        </div>
      `).join('');

      placeholder.innerHTML = `
        <div class="med-modal-overlay">
          <div class="med-modal med-modal-lg" style="max-width: 960px;">
            <div class="med-modal-header">
              <div class="med-modal-title">
                <i data-lucide="shopping-bag" class="text-success"></i>
                <span>Create Purchase Order</span>
              </div>
              <button class="btn btn-sm btn-outline" id="btn-close-po-create">✕</button>
            </div>
            <form id="po-create-form">
              <div class="med-modal-body">
                <div class="row g-3 mb-3">
                  <div class="col-md-4">
                    <label class="form-label">Select Vendor *</label>
                    <select class="form-select" id="po-vendor-id" required>${vendorOptions}</select>
                  </div>
                  <div class="col-md-4">
                    <label class="form-label">Supplier Invoice # (Optional)</label>
                    <input type="text" class="form-input" id="po-invoice-number" placeholder="Auto-generated if blank">
                  </div>
                  <div class="col-md-4">
                    <label class="form-label">Initial Order Status</label>
                    <select class="form-select" id="po-status">
                      <option value="PENDING">PENDING (Does not add stock yet)</option>
                      <option value="RECEIVED">RECEIVED (Immediately add stock)</option>
                    </select>
                  </div>
                </div>

                <div class="d-flex justify-content-between align-items-center mb-2">
                  <h6 class="fw-bold mb-0">Medicine Line Items</h6>
                  <button type="button" class="btn btn-outline btn-sm" id="btn-add-po-line">
                    <i data-lucide="plus" style="width: 14px; height: 14px;"></i> Add Medicine Row
                  </button>
                </div>

                <div id="po-lines-container">${itemRowsHtml}</div>

                <div class="row g-3 mt-3 pt-3 border-top">
                  <div class="col-md-3">
                    <label class="form-label">Discount (₹)</label>
                    <input type="number" min="0" step="0.01" class="form-input" id="po-discount" value="0">
                  </div>
                  <div class="col-md-3">
                    <label class="form-label">Paid Amount (₹)</label>
                    <input type="number" min="0" step="0.01" class="form-input" id="po-paid" value="0">
                  </div>
                  <div class="col-md-6">
                    <label class="form-label">Notes</label>
                    <input type="text" class="form-input" id="po-notes" placeholder="Delivery notes or payment terms...">
                  </div>
                </div>

                <div class="mt-3 p-3 rounded border d-flex justify-content-between align-items-center flex-wrap gap-2" style="background: var(--primary-50);">
                  <div class="small">Subtotal: <strong id="po-sum-sub">₹0.00</strong> · Tax: <strong id="po-sum-tax">₹0.00</strong></div>
                  <div class="fs-5 fw-bold text-success">Grand Total: <span id="po-sum-total">₹0.00</span></div>
                </div>
              </div>

              <div class="med-modal-footer">
                <button type="button" class="btn btn-outline" id="btn-cancel-po-create">Cancel</button>
                <button type="submit" class="btn btn-primary" id="btn-submit-po">
                  <i data-lucide="check-circle"></i> Create Purchase Order
                </button>
              </div>
            </form>
          </div>
        </div>
      `;

      // Restore selected medicine template dropdown values
      lineItems.forEach((item, idx) => {
        const sel = placeholder.querySelector(`.po-item-med-select[data-idx="${idx}"]`);
        if (sel && item.medicineId) sel.value = String(item.medicineId);
      });

      bindLineEvents();
      recalcTotals();
      if (window.lucide) window.lucide.createIcons();
    };

    const recalcTotals = () => {
      let sub = 0;
      let tax = 0;
      lineItems.forEach((it, idx) => {
        const base = (Number(it.purchasePrice) || 0) * (Number(it.quantity) || 0);
        const t = base * ((Number(it.taxPercent) || 0) / 100);
        sub += base;
        tax += t;
        const lineEl = document.getElementById(`po-line-total-${idx}`);
        if (lineEl) lineEl.textContent = `Line Total: ₹${(base + t).toFixed(2)}`;
      });
      const disc = parseFloat(document.getElementById('po-discount')?.value || '0') || 0;
      const grand = Math.max(0, sub + tax - disc);
      const subEl = document.getElementById('po-sum-sub');
      const taxEl = document.getElementById('po-sum-tax');
      const totEl = document.getElementById('po-sum-total');
      if (subEl) subEl.textContent = `₹${sub.toFixed(2)}`;
      if (taxEl) taxEl.textContent = `₹${tax.toFixed(2)}`;
      if (totEl) totEl.textContent = `₹${grand.toFixed(2)}`;
    };

    const bindLineEvents = () => {
      const closeFn = () => { placeholder.innerHTML = ''; };
      document.getElementById('btn-close-po-create').addEventListener('click', closeFn);
      document.getElementById('btn-cancel-po-create').addEventListener('click', closeFn);
      document.getElementById('btn-add-po-line').addEventListener('click', () => {
        lineItems.push(createEmptyLineItem());
        renderModal();
      });

      document.getElementById('po-discount')?.addEventListener('input', recalcTotals);

      placeholder.querySelectorAll('.btn-remove-po-item').forEach(btn => {
        btn.addEventListener('click', () => {
          const idx = parseInt(btn.getAttribute('data-idx'), 10);
          lineItems.splice(idx, 1);
          renderModal();
        });
      });

      placeholder.querySelectorAll('.po-item-med-select').forEach(sel => {
        sel.addEventListener('change', () => {
          const idx = parseInt(sel.getAttribute('data-idx'), 10);
          const med = state.catalogMedicines.find(m => String(m.id) === sel.value);
          if (med) {
            lineItems[idx].medicineId = med.id;
            lineItems[idx].medicineName = med.name;
            lineItems[idx].genericName = med.genericName || '';
            lineItems[idx].brand = med.brand || '';
            lineItems[idx].category = med.category || '';
            lineItems[idx].manufacturer = med.manufacturer || '';
            lineItems[idx].unit = med.unit || 'Strip';
            lineItems[idx].purchasePrice = med.purchasePrice || 0;
            lineItems[idx].sellingPrice = med.sellingPrice || 0;
            renderModal();
          } else {
            lineItems[idx].medicineId = null;
          }
        });
      });

      const bindField = (cls, prop, isNum = false) => {
        placeholder.querySelectorAll(cls).forEach(inp => {
          inp.addEventListener('input', () => {
            const idx = parseInt(inp.getAttribute('data-idx'), 10);
            lineItems[idx][prop] = isNum ? (parseFloat(inp.value) || 0) : inp.value;
            recalcTotals();
          });
        });
      };

      bindField('.po-item-name', 'medicineName');
      bindField('.po-item-batch', 'batchNumber');
      bindField('.po-item-mfg', 'manufacturingDate');
      bindField('.po-item-exp', 'expiryDate');
      bindField('.po-item-qty', 'quantity', true);
      bindField('.po-item-price', 'purchasePrice', true);
      bindField('.po-item-tax', 'taxPercent', true);
      bindField('.po-item-sell', 'sellingPrice', true);
      bindField('.po-item-unit', 'unit');

      document.getElementById('po-create-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const btn = document.getElementById('btn-submit-po');

        for (let i = 0; i < lineItems.length; i++) {
          const it = lineItems[i];
          if (!it.medicineName.trim() || !it.batchNumber.trim() || !it.expiryDate || it.quantity < 1) {
            toast.error('Validation Error', `Please complete all required fields for Item #${i + 1}.`);
            return;
          }
          if (it.manufacturingDate && it.expiryDate && it.manufacturingDate > it.expiryDate) {
            toast.error('Invalid Dates', `Manufacturing date cannot be after expiry date on Item #${i + 1}.`);
            return;
          }
        }

        const payload = {
          vendorId: parseInt(document.getElementById('po-vendor-id').value, 10),
          invoiceNumber: document.getElementById('po-invoice-number').value.trim() || null,
          status: document.getElementById('po-status').value,
          discountAmount: parseFloat(document.getElementById('po-discount').value || '0') || 0,
          paidAmount: parseFloat(document.getElementById('po-paid').value || '0') || 0,
          notes: document.getElementById('po-notes').value.trim() || null,
          items: lineItems.map(it => ({
            medicineId: it.medicineId || null,
            medicineName: it.medicineName.trim(),
            genericName: it.genericName || null,
            brand: it.brand || null,
            category: it.category || null,
            manufacturer: it.manufacturer || null,
            unit: it.unit || 'Strip',
            batchNumber: it.batchNumber.trim(),
            manufacturingDate: it.manufacturingDate || null,
            expiryDate: it.expiryDate,
            quantity: parseInt(it.quantity, 10),
            purchasePrice: Number(it.purchasePrice),
            sellingPrice: it.sellingPrice !== '' && it.sellingPrice != null ? Number(it.sellingPrice) : null,
            taxPercent: Number(it.taxPercent || 0)
          }))
        };

        try {
          btn.disabled = true;
          btn.innerHTML = `<span class="spinner-border spinner-border-sm"></span> Creating PO...`;
          const res = await api.createPurchase(payload);
          toast.success('Purchase Order Created', `PO ${res.data.purchaseNumber} saved (${res.data.status}).`);
          closeFn();
          loadPurchases();
        } catch (err) {
          toast.error('Create Failed', err.message);
          btn.disabled = false;
          btn.innerHTML = `<i data-lucide="check-circle"></i> Create Purchase Order`;
          if (window.lucide) window.lucide.createIcons();
        }
      });
    };

    renderModal();
  } catch (err) {
    placeholder.innerHTML = '';
    toast.error('Load Failed', err.message);
  }
}

function createEmptyLineItem() {
  const nextYear = new Date();
  nextYear.setFullYear(nextYear.getFullYear() + 1);
  return {
    medicineId: null,
    medicineName: '',
    genericName: '',
    brand: '',
    category: 'General',
    manufacturer: '',
    unit: 'Strip',
    batchNumber: '',
    manufacturingDate: '',
    expiryDate: nextYear.toISOString().split('T')[0],
    quantity: 10,
    purchasePrice: 0,
    sellingPrice: 0,
    taxPercent: 5
  };
}

function computeLineTotal(it) {
  const base = (Number(it.purchasePrice) || 0) * (Number(it.quantity) || 0);
  return base + base * ((Number(it.taxPercent) || 0) / 100);
}

async function handleReceivePurchase(id, poNumber) {
  if (!confirm(`Mark purchase order ${poNumber} as RECEIVED? This will increase inventory stock for all line items exactly once.`)) return;
  try {
    await api.receivePurchase(id);
    toast.success('Purchase Received', `${poNumber} marked RECEIVED and inventory updated.`);
    loadPurchases();
  } catch (err) {
    toast.error('Action Failed', err.message);
  }
}

async function handleCancelPurchase(id, poNumber) {
  if (!confirm(`Cancel purchase order ${poNumber}? Cancelled orders do not update inventory.`)) return;
  try {
    await api.updatePurchaseStatus(id, 'CANCELLED');
    toast.success('Purchase Cancelled', `${poNumber} marked CANCELLED.`);
    loadPurchases();
  } catch (err) {
    toast.error('Action Failed', err.message);
  }
}

async function handleDeletePurchase(id, poNumber) {
  if (!confirm(`Delete purchase order ${poNumber}?`)) return;
  try {
    await api.deletePurchase(id);
    toast.success('Purchase Deleted', `${poNumber} removed.`);
    loadPurchases();
  } catch (err) {
    toast.error('Delete Failed', err.message);
  }
}

function openPaymentModal(po) {
  const placeholder = document.getElementById('purchase-modal-placeholder');
  placeholder.innerHTML = `
    <div class="med-modal-overlay">
      <div class="med-modal" style="max-width: 440px;">
        <div class="med-modal-header">
          <div class="med-modal-title">
            <i data-lucide="indian-rupee" class="text-success"></i>
            <span>Record Payment (${escapeHtml(po.purchaseNumber)})</span>
          </div>
          <button class="btn btn-sm btn-outline" id="btn-close-pay">✕</button>
        </div>
        <form id="po-payment-form">
          <div class="med-modal-body">
            <div class="p-3 bg-light rounded border mb-3 small">
              <div><strong>Vendor:</strong> ${escapeHtml(po.vendorName)}</div>
              <div><strong>Order Total:</strong> ₹${Number(po.totalAmount).toFixed(2)}</div>
              <div><strong>Currently Paid:</strong> ₹${Number(po.paidAmount).toFixed(2)}</div>
              <div class="text-danger fw-bold"><strong>Remaining Due:</strong> ₹${Number(po.pendingAmount).toFixed(2)}</div>
            </div>
            <div class="form-group">
              <label class="form-label">Total Paid Amount (₹) *</label>
              <input type="number" min="0" max="${Number(po.totalAmount)}" step="0.01" class="form-input" id="po-new-paid" required value="${Number(po.totalAmount)}">
            </div>
          </div>
          <div class="med-modal-footer">
            <button type="button" class="btn btn-outline" id="btn-cancel-pay">Cancel</button>
            <button type="submit" class="btn btn-primary" id="btn-save-pay">Update Payment</button>
          </div>
        </form>
      </div>
    </div>
  `;

  const closeFn = () => { placeholder.innerHTML = ''; };
  document.getElementById('btn-close-pay').addEventListener('click', closeFn);
  document.getElementById('btn-cancel-pay').addEventListener('click', closeFn);

  document.getElementById('po-payment-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const val = parseFloat(document.getElementById('po-new-paid').value);
    try {
      await api.updatePurchasePayment(po.id, val);
      toast.success('Payment Updated', `Updated payment on ${po.purchaseNumber}.`);
      closeFn();
      loadPurchases();
    } catch (err) {
      toast.error('Update Failed', err.message);
    }
  });
  if (window.lucide) window.lucide.createIcons();
}

async function openPurchaseInvoiceModal(id) {
  const placeholder = document.getElementById('purchase-modal-placeholder');
  placeholder.innerHTML = `
    <div class="med-modal-overlay">
      <div class="med-modal med-modal-lg">
        <div class="med-modal-body p-5 text-center"><div class="spinner-border text-success"></div></div>
      </div>
    </div>
  `;

  try {
    const res = await api.getPurchase(id);
    const po = res.data;

    const rows = (po.items || []).map(it => `
      <tr>
        <td>
          <div class="fw-bold text-dark">${escapeHtml(it.medicineName)}</div>
          <div class="small text-muted font-monospace">Batch: ${escapeHtml(it.batchNumber)}</div>
        </td>
        <td class="small">${it.manufacturingDate || '—'}</td>
        <td class="small">${it.expiryDate || '—'}</td>
        <td class="text-center">${it.quantity} ${escapeHtml(it.unit || '')}</td>
        <td class="text-end">₹${Number(it.purchasePrice).toFixed(2)}</td>
        <td class="text-end">${Number(it.taxPercent).toFixed(1)}% (₹${Number(it.taxAmount).toFixed(2)})</td>
        <td class="text-end fw-bold">₹${Number(it.lineTotal).toFixed(2)}</td>
      </tr>
    `).join('');

    placeholder.innerHTML = `
      <div class="med-modal-overlay">
        <div class="med-modal med-modal-lg">
          <div class="med-modal-header bg-success text-white">
            <div class="med-modal-title text-white">
              <i data-lucide="file-text"></i>
              <span>Purchase Invoice — ${escapeHtml(po.invoiceNumber)}</span>
            </div>
            <button class="btn btn-sm btn-outline text-white border-white" id="btn-close-po-inv">✕</button>
          </div>
          <div class="med-modal-body p-4">
            <div class="d-flex justify-content-between flex-wrap gap-3 border-bottom pb-3 mb-3">
              <div>
                <h4 class="fw-bold mb-0" style="color: var(--primary-800);">MediPoint Pharmacy</h4>
                <div class="small text-muted">Purchase Order & Goods Receipt Invoice</div>
                <div class="small mt-2"><strong>PO Number:</strong> <span class="font-monospace">${escapeHtml(po.purchaseNumber)}</span></div>
                <div class="small"><strong>Invoice #:</strong> <span class="font-monospace">${escapeHtml(po.invoiceNumber)}</span></div>
              </div>
              <div class="text-end">
                <div class="fw-bold text-dark">${escapeHtml(po.vendorName)}</div>
                <div class="small text-muted">${escapeHtml(po.vendorPhone || '')}</div>
                <div class="small text-muted">${escapeHtml(po.vendorAddress || '')}</div>
                ${po.vendorGstNumber ? `<div class="small text-muted">GSTIN: ${escapeHtml(po.vendorGstNumber)}</div>` : ''}
                <div class="small mt-1"><strong>Status:</strong> ${po.status} · <strong>Date:</strong> ${formatDate(po.orderDate)}</div>
              </div>
            </div>

            <div class="med-table-wrapper border rounded mb-3">
              <table class="med-table">
                <thead>
                  <tr>
                    <th>Medicine & Batch</th>
                    <th>MFG</th>
                    <th>EXP</th>
                    <th class="text-center">Qty</th>
                    <th class="text-end">Unit Cost</th>
                    <th class="text-end">Tax</th>
                    <th class="text-end">Line Total</th>
                  </tr>
                </thead>
                <tbody>${rows}</tbody>
              </table>
            </div>

            <div class="row justify-content-end">
              <div class="col-md-5">
                <div class="p-3 bg-light rounded border">
                  <div class="d-flex justify-content-between small mb-1"><span>Subtotal:</span><span>₹${Number(po.subtotal).toFixed(2)}</span></div>
                  <div class="d-flex justify-content-between small mb-1"><span>Tax Total:</span><span>₹${Number(po.taxAmount).toFixed(2)}</span></div>
                  <div class="d-flex justify-content-between small mb-1"><span>Discount:</span><span>-₹${Number(po.discountAmount).toFixed(2)}</span></div>
                  <div class="d-flex justify-content-between fw-bold fs-5 text-success border-top pt-2 mt-2">
                    <span>Grand Total:</span><span>₹${Number(po.totalAmount).toFixed(2)}</span>
                  </div>
                  <div class="d-flex justify-content-between small mt-2"><span>Paid:</span><span>₹${Number(po.paidAmount).toFixed(2)}</span></div>
                  <div class="d-flex justify-content-between small fw-bold text-danger"><span>Pending Balance:</span><span>₹${Number(po.pendingAmount).toFixed(2)}</span></div>
                </div>
              </div>
            </div>
          </div>
          <div class="med-modal-footer">
            <button class="btn btn-outline" id="btn-print-po-inv"><i data-lucide="printer"></i> Print Invoice</button>
            <button class="btn btn-primary" id="btn-done-po-inv">Close</button>
          </div>
        </div>
      </div>
    `;

    const closeFn = () => { placeholder.innerHTML = ''; };
    document.getElementById('btn-close-po-inv').addEventListener('click', closeFn);
    document.getElementById('btn-done-po-inv').addEventListener('click', closeFn);
    document.getElementById('btn-print-po-inv').addEventListener('click', () => window.print());
    if (window.lucide) window.lucide.createIcons();
  } catch (err) {
    placeholder.innerHTML = '';
    toast.error('Load Failed', err.message);
  }
}

function renderPagination() {
  if (state.totalPages <= 1) return '';
  return `
    <div class="p-3 border-top d-flex justify-content-between align-items-center">
      <div class="small text-muted">Page ${state.page + 1} of ${state.totalPages}</div>
      <div class="d-flex gap-2">
        <button class="btn btn-outline btn-sm" id="po-prev-page" ${state.page === 0 ? 'disabled' : ''}>Previous</button>
        <button class="btn btn-outline btn-sm" id="po-next-page" ${state.page + 1 >= state.totalPages ? 'disabled' : ''}>Next</button>
      </div>
    </div>
  `;
}

function attachPaginationEvents() {
  const prev = document.getElementById('po-prev-page');
  const next = document.getElementById('po-next-page');
  if (prev) prev.addEventListener('click', () => { state.page = Math.max(0, state.page - 1); loadPurchases(); });
  if (next) next.addEventListener('click', () => { state.page = Math.min(state.totalPages - 1, state.page + 1); loadPurchases(); });
}

function formatDate(iso) {
  if (!iso) return '—';
  try {
    return new Date(iso).toLocaleString('en-IN', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  } catch { return iso; }
}

function escapeHtml(str) {
  if (!str) return '';
  return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#039;');
}
