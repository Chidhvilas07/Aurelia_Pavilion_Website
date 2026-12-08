'use strict';

(() => {
  const API_BOOKINGS = '/api/v1/hall-bookings';
  const API_HALLS = '/api/v1/halls';
  const GST_RATE = 0.18;

  const CATERING_RATES = {
    NONE: { label: 'Venue Only (No Catering)', perGuest: 0 },
    ROYAL_VEG: { label: 'Royal Vegetarian Feast', perGuest: 950 },
    GRAND_FEAST: { label: 'Grand Heritage Banquet', perGuest: 1450 },
    BESPOKE_BANQUET: { label: 'Bespoke Culinary Atelier', perGuest: 2100 },
  };

  const DECOR_RATES = {
    CLASSIC: { label: 'Classic Floral & Drapes', flatCost: 25000, summary: 'Ivory stage draping & fresh marigold accents' },
    HERITAGE_MANDAP: { label: 'Heritage Mandap Pavilion', flatCost: 65000, summary: 'Architectural floral mandap & chandelier uplighting' },
    BESPOKE_ROYAL: { label: 'Bespoke Royal Botanical', flatCost: 135000, summary: 'Custom floral ceiling installations & candle aisle' },
  };

  const TIME_SLOT_LABELS = {
    FULL_DAY: 'Full Day (08:00 – 23:30)',
    MORNING: 'Morning Muhurtham (06:00 – 14:30)',
    EVENING: 'Evening Reception (16:00 – 23:30)',
  };

  const state = {
    halls: [],
    bookings: [],
    summary: null,
    statusTab: 'ALL',
    searchTerm: '',
    calendarHallFilter: 'ALL',
    calendarYear: new Date().getFullYear(),
    calendarMonth: new Date().getMonth(),
    activeReport: null,
    modalMode: 'create',
    editingId: null,
    pendingDeleteBooking: null,
    paymentBooking: null,
    conflictAvailable: null,
    conflictTimer: null,
  };

  let bookingModalInstance = null;
  let paymentModalInstance = null;
  let invoiceModalInstance = null;
  let deleteModalInstance = null;
  let apiDocsModalInstance = null;

  // --- Formatting & Safety Helpers ---
  function escapeHtml(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function resolveStaticImageUrl(rawUrl) {
    if (!rawUrl) return '/images/hero_grand_pavilion_1796103473345.jpg';
    if (rawUrl.startsWith('/src/assets/images/')) {
      return rawUrl.replace('/src/assets/images/', '/images/');
    }
    return rawUrl;
  }

  function formatCurrency(amount) {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: 'INR',
      maximumFractionDigits: 0,
    }).format(Number(amount) || 0);
  }

  function formatDisplayDate(isoDate) {
    if (!isoDate || !/^\d{4}-\d{2}-\d{2}$/.test(isoDate)) return isoDate || '';
    const [y, m, d] = isoDate.split('-').map(Number);
    return new Date(y, m - 1, d).toLocaleDateString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    });
  }

  function getOffsetIsoDate(daysAhead) {
    const dt = new Date();
    dt.setDate(dt.getDate() + daysAhead);
    const y = dt.getFullYear();
    const m = String(dt.getMonth() + 1).padStart(2, '0');
    const d = String(dt.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
  }

  function calculatePricing(rentAmount, expectedGuests, cateringPackage, decorTier, advancePaid) {
    const rent = Math.max(0, Number(rentAmount) || 0);
    const guests = Math.max(0, Math.floor(Number(expectedGuests) || 0));
    const perGuest = CATERING_RATES[cateringPackage]?.perGuest ?? 0;
    const decorCost = DECOR_RATES[decorTier]?.flatCost ?? 0;
    const cateringCost = guests * perGuest;
    const subtotal = rent + cateringCost + decorCost;
    const gstAmount = Math.round(subtotal * GST_RATE);
    const totalAmount = Math.round(subtotal + gstAmount);
    const advance = Math.max(0, Number(advancePaid) || 0);
    const balanceDue = Math.max(0, totalAmount - advance);
    return { cateringCost, decorCost, subtotal, gstAmount, totalAmount, balanceDue };
  }

  function showToast(type, message) {
    const container = document.getElementById('toastContainer');
    const el = document.createElement('div');
    const isErr = type === 'error';
    el.className = `alert ${isErr ? 'alert-danger' : 'alert-success'} alert-dismissible fade show shadow-sm mb-2 small`;
    el.setAttribute('role', 'status');
    el.innerHTML = `
      <div class="d-flex align-items-center gap-2">
        <i class="bi ${isErr ? 'bi-exclamation-triangle' : 'bi-check-circle'}"></i>
        <span>${escapeHtml(message)}</span>
      </div>
      <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
    `;
    container.appendChild(el);
    setTimeout(() => {
      if (el.parentNode) el.remove();
    }, 5000);
  }

  // --- Fetch Wrapper (Safe 204 No Content & Structured JSON Errors) ---
  async function apiRequest(url, options = {}) {
    const response = await fetch(url, options);
    if (response.status === 204) {
      return null;
    }
    const text = await response.text();
    let data = null;
    if (text) {
      try {
        data = JSON.parse(text);
      } catch {
        data = { error: text };
      }
    }
    if (!response.ok) {
      const err = new Error(data?.error || `HTTP ${response.status}`);
      err.status = response.status;
      err.fieldErrors = data?.fieldErrors || null;
      err.conflict = data?.conflict || null;
      throw err;
    }
    return data;
  }

  // --- Initial & Full Data Loading ---
  async function loadInitialData() {
    renderTableLoading();
    try {
      const [halls, bookings, summary] = await Promise.all([
        apiRequest(API_HALLS),
        apiRequest(API_BOOKINGS),
        apiRequest(`${API_BOOKINGS}/analytics/summary`),
      ]);
      state.halls = Array.isArray(halls) ? halls : [];
      state.bookings = Array.isArray(bookings) ? bookings : [];
      state.summary = summary;

      populateHallSelects();
      renderVenues();
      renderSummary();
      renderBookingsTable();
      await loadCalendarAvailability();
    } catch (err) {
      showToast('error', err.message || 'Unable to load bookings from server.');
      renderBookingsTable();
    }
  }

  async function refreshSummaryAndCalendar() {
    try {
      const [summary] = await Promise.all([
        apiRequest(`${API_BOOKINGS}/analytics/summary`),
        loadCalendarAvailability(),
      ]);
      state.summary = summary;
      renderSummary();
    } catch {
      // non-blocking
    }
  }

  function populateHallSelects() {
    const quickSel = document.getElementById('quickHallSelect');
    const calSel = document.getElementById('calendarHallFilter');
    const modalSel = document.getElementById('fHallName');

    const prevQuick = quickSel.value;
    const prevCal = calSel.value;

    quickSel.innerHTML = state.halls
      .map(
        (h) =>
          `<option value="${escapeHtml(h.name)}">${escapeHtml(h.name)} (${h.maxCapacity} max)</option>`
      )
      .join('');
    if (prevQuick && state.halls.some((h) => h.name === prevQuick)) {
      quickSel.value = prevQuick;
    }

    calSel.innerHTML =
      `<option value="ALL">All Pavilions</option>` +
      state.halls
        .map((h) => `<option value="${escapeHtml(h.name)}">${escapeHtml(h.name)}</option>`)
        .join('');
    if (prevCal) calSel.value = prevCal;

    modalSel.innerHTML = state.halls
      .map(
        (h) =>
          `<option value="${escapeHtml(h.name)}">${escapeHtml(h.name)} (Max ${h.maxCapacity} · ${formatCurrency(h.baseRent)})</option>`
      )
      .join('');
  }

  // --- Render Venue Cards ---
  function renderVenues() {
    const grid = document.getElementById('venuesGrid');
    grid.innerHTML = state.halls
      .map((hall) => {
        const imgUrl = resolveStaticImageUrl(hall.imageUrl);
        const amenity4 = (hall.amenities && hall.amenities[3]) || 'Backup Power Ready';
        return `
          <div class="col-md-6">
            <article class="venue-card h-100 d-flex flex-column">
              <div class="venue-img-wrap">
                <img src="${escapeHtml(imgUrl)}" alt="${escapeHtml(hall.name)}" referrerpolicy="no-referrer" />
              </div>
              <div class="p-4 flex-grow-1 d-flex flex-column justify-content-between gap-3">
                <div>
                  <div class="d-flex flex-wrap align-items-center gap-2 small text-secondary mb-2" style="font-size: 0.75rem">
                    <span>${escapeHtml(hall.category)}</span>
                    <span aria-hidden="true">·</span>
                    <span>${escapeHtml(hall.location)}</span>
                    <span aria-hidden="true">·</span>
                    <span class="tabular-nums">Up to ${hall.maxCapacity} Guests</span>
                  </div>
                  <div class="d-flex align-items-baseline justify-content-between gap-3 mb-2">
                    <h3 class="font-display fs-4 fw-semibold mb-0">${escapeHtml(hall.name)}</h3>
                    <div class="text-end flex-shrink-0">
                      <span class="font-mono-tabular fw-semibold">${formatCurrency(hall.baseRent)}</span>
                      <span class="d-block text-secondary" style="font-size: 0.7rem">Base Hall Tariff</span>
                    </div>
                  </div>
                  <p class="small text-secondary mb-3" style="line-height: 1.6">${escapeHtml(hall.description)}</p>
                  <div class="pt-3 border-top row g-2 small text-secondary" style="font-size: 0.75rem; border-color: #f0ede6 !important">
                    <div class="col-6 tabular-nums">${hall.bridalSuites} Bridal Suites</div>
                    <div class="col-6 tabular-nums">${hall.parkingSpaces} Valet Parking Bays</div>
                    <div class="col-6">${hall.airConditioned ? 'Climate Controlled AC' : 'Open-Air Ventilation'}</div>
                    <div class="col-6">${escapeHtml(amenity4)}</div>
                  </div>
                </div>
                <div class="pt-3 border-top d-flex align-items-center justify-content-between" style="border-color: var(--border-hairline) !important">
                  <button
                    type="button"
                    class="btn btn-link p-0 text-decoration-none text-dark small fw-medium btn-check-hall-dates"
                    data-hall="${escapeHtml(hall.name)}"
                  >
                    <i class="bi bi-calendar3 me-1"></i> Check Dates
                  </button>
                  <button
                    type="button"
                    class="btn btn-aurelia btn-sm px-3 py-2 btn-book-hall"
                    data-hall="${escapeHtml(hall.name)}"
                  >
                    Book Pavilion <i class="bi bi-arrow-up-right ms-1"></i>
                  </button>
                </div>
              </div>
            </article>
          </div>
        `;
      })
      .join('');

    grid.querySelectorAll('.btn-book-hall').forEach((btn) => {
      btn.addEventListener('click', () => openCreateModal(btn.dataset.hall));
    });
    grid.querySelectorAll('.btn-check-hall-dates').forEach((btn) => {
      btn.addEventListener('click', () => {
        state.calendarHallFilter = btn.dataset.hall;
        document.getElementById('calendarHallFilter').value = btn.dataset.hall;
        loadCalendarAvailability();
        document.getElementById('availability').scrollIntoView({ behavior: 'smooth' });
      });
    });
  }

  // --- Calendar Availability Matrix ---
  async function loadCalendarAvailability() {
    const monthKey = `${state.calendarYear}-${String(state.calendarMonth + 1).padStart(2, '0')}`;
    const label = new Date(state.calendarYear, state.calendarMonth, 1).toLocaleDateString('en-IN', {
      month: 'long',
      year: 'numeric',
    });
    document.getElementById('calendarMonthLabel').textContent = label;

    const params = new URLSearchParams({ month: monthKey });
    if (state.calendarHallFilter && state.calendarHallFilter !== 'ALL') {
      params.set('hallName', state.calendarHallFilter);
    }

    let monthBookings = [];
    try {
      monthBookings = (await apiRequest(`${API_BOOKINGS}/availability?${params.toString()}`)) || [];
    } catch {
      monthBookings = [];
    }

    const byDate = new Map();
    for (const b of monthBookings) {
      const list = byDate.get(b.eventDate) || [];
      list.push(b);
      byDate.set(b.eventDate, list);
    }

    const firstWeekday = new Date(state.calendarYear, state.calendarMonth, 1).getDay();
    const daysInMonth = new Date(state.calendarYear, state.calendarMonth + 1, 0).getDate();
    const todayIso = getOffsetIsoDate(0);
    const defaultTargetHall =
      state.calendarHallFilter !== 'ALL'
        ? state.calendarHallFilter
        : state.halls[0]?.name || 'Royal Darbar Grand Ballroom';

    const cells = [];
    for (let i = 0; i < firstWeekday; i++) {
      cells.push(`<div class="calendar-cell is-muted"></div>`);
    }
    for (let d = 1; d <= daysInMonth; d++) {
      const dateIso = `${monthKey}-${String(d).padStart(2, '0')}`;
      const dayList = byDate.get(dateIso) || [];
      const isPastOrToday = dateIso <= todayIso;
      const isToday = dateIso === todayIso;
      const hasFullLock =
        state.calendarHallFilter !== 'ALL' && dayList.some((b) => b.timeSlot === 'FULL_DAY');

      const tagsHtml = dayList
        .slice(0, 2)
        .map((b) => {
          const cls =
            b.bookingStatus === 'CONFIRMED' ? 'calendar-slot-confirmed' : 'calendar-slot-pending';
          const prefix =
            state.calendarHallFilter === 'ALL' ? b.hallName.split(' ')[0] : b.timeSlot;
          return `<div class="calendar-slot-tag ${cls}" title="${escapeHtml(b.hallName)} · ${escapeHtml(b.customerName)} (${escapeHtml(b.timeSlot)})"><strong>${escapeHtml(prefix)}</strong> · ${escapeHtml(b.customerName)}</div>`;
        })
        .join('');
      const extraHtml =
        dayList.length > 2
          ? `<div class="text-secondary" style="font-size:0.65rem">+${dayList.length - 2} more</div>`
          : '';

      const bookBtn =
        !isPastOrToday && !hasFullLock
          ? `<button type="button" class="btn btn-link p-0 text-decoration-none fw-medium btn-cal-book" data-date="${dateIso}" data-hall="${escapeHtml(defaultTargetHall)}" style="font-size:0.7rem;color:#14532d"><i class="bi bi-calendar-plus"></i> Book</button>`
          : '';

      cells.push(`
        <div class="calendar-cell ${isPastOrToday ? 'is-muted' : ''}">
          <div class="d-flex align-items-center justify-content-between gap-1">
            <span class="font-mono-tabular small ${isToday ? 'fw-bold text-decoration-underline' : 'fw-medium'}" style="${isToday ? 'color:#14532d' : ''}">${d}</span>
            ${bookBtn}
          </div>
          <div class="d-flex flex-column gap-1 mt-1">${tagsHtml}${extraHtml}</div>
        </div>
      `);
    }

    while (cells.length % 7 !== 0) {
      cells.push(`<div class="calendar-cell is-muted"></div>`);
    }

    const bodyEl = document.getElementById('calendarGridBody');
    bodyEl.innerHTML = cells.join('');
    bodyEl.querySelectorAll('.btn-cal-book').forEach((btn) => {
      btn.addEventListener('click', () => openCreateModal(btn.dataset.hall, btn.dataset.date));
    });
  }

  // --- Summary KPI Strip ---
  function renderSummary() {
    const s = state.summary;
    if (!s) return;
    document.getElementById('kpiTotalBookings').textContent = s.totalBookings;
    document.getElementById('kpiStatusSplit').textContent =
      `${s.confirmedCount} Confirmed · ${s.pendingCount} Pending`;
    document.getElementById('kpiConfirmedRev').textContent = formatCurrency(s.confirmedRevenue);
    document.getElementById('kpiUpcoming').textContent = s.upcomingWithin30Days;
    document.getElementById('kpiAvgCapacity').textContent = `Avg capacity ${s.averageCapacity} guests`;
    document.getElementById('kpiPendingReceivables').textContent = formatCurrency(s.pendingReceivables);
    document.getElementById('kpiAdvances').textContent = `Advances: ${formatCurrency(s.collectedAdvances)}`;
  }

  // --- Bookings Table ---
  function renderTableLoading() {
    const tbody = document.getElementById('bookingsTableBody');
    tbody.innerHTML = Array.from({ length: 4 })
      .map(
        () =>
          `<tr><td colspan="9" class="p-3"><div class="placeholder-glow"><span class="placeholder col-12 rounded"></span></div></td></tr>`
      )
      .join('');
  }

  function getFilteredBookings() {
    const q = state.searchTerm.trim().toLowerCase();
    return state.bookings.filter((b) => {
      if (state.statusTab !== 'ALL' && b.bookingStatus !== state.statusTab) return false;
      if (!q) return true;
      return (
        (b.customerName || '').toLowerCase().includes(q) ||
        (b.hallName || '').toLowerCase().includes(q) ||
        (b.bookingRef || '').toLowerCase().includes(q) ||
        String(b.bookingId).includes(q) ||
        (b.eventType || '').toLowerCase().includes(q)
      );
    });
  }

  function renderBookingsTable() {
    const tbody = document.getElementById('bookingsTableBody');
    const rows = getFilteredBookings();
    document.getElementById('btnExportCsv').disabled = rows.length === 0;

    if (rows.length === 0) {
      tbody.innerHTML = `
        <tr>
          <td colspan="9" class="py-5 px-4 text-center">
            <p class="fw-semibold mb-1">No reservations match this view</p>
            <p class="small text-secondary mb-3">Clear active report filters or create a new marriage hall reservation.</p>
            <button type="button" id="btnEmptyCreate" class="btn btn-aurelia btn-sm px-3">
              <i class="bi bi-plus-lg me-1"></i> Create First Reservation
            </button>
          </td>
        </tr>
      `;
      const emptyBtn = document.getElementById('btnEmptyCreate');
      if (emptyBtn) emptyBtn.addEventListener('click', () => openCreateModal());
      return;
    }

    tbody.innerHTML = rows
      .map((b) => {
        const isCancelled = b.bookingStatus === 'CANCELLED';
        const balanceHtml = isCancelled
          ? `<div class="text-secondary">Cancelled</div>`
          : b.balanceDue > 0
          ? `<div style="color:#b45309">Due ${formatCurrency(b.balanceDue)}</div>`
          : `<div style="color:#15803d">Paid in full</div>`;

        const payBtn =
          !isCancelled && b.balanceDue > 0
            ? `<button type="button" class="btn btn-sm btn-outline-success border-0 btn-row-pay" data-id="${b.bookingId}" title="Record Payment"><i class="bi bi-credit-card"></i></button>`
            : '';

        return `
          <tr>
            <td class="ps-4 py-3">
              <div class="font-mono-tabular small fw-semibold">#${b.bookingId}</div>
              <div class="font-mono-tabular text-secondary" style="font-size:0.72rem">${escapeHtml(b.bookingRef)}</div>
            </td>
            <td class="py-3">
              <div class="fw-medium">${escapeHtml(b.customerName)}</div>
              <div class="small text-secondary tabular-nums">${escapeHtml(b.customerPhone)}</div>
            </td>
            <td class="py-3">
              <div class="fw-medium">${escapeHtml(b.hallName)}</div>
              <div class="small text-secondary">${escapeHtml(b.eventType)}</div>
            </td>
            <td class="py-3">
              <div class="font-mono-tabular small fw-medium">${escapeHtml(formatDisplayDate(b.eventDate))}</div>
              <div class="small text-secondary">${escapeHtml(b.timeSlot)}</div>
            </td>
            <td class="py-3 text-end font-mono-tabular small">
              <div class="fw-medium">${b.hallCapacity}</div>
              <div class="text-secondary">${b.expectedGuests} guests</div>
            </td>
            <td class="py-3 text-end font-mono-tabular small fw-medium">
              ${formatCurrency(b.rentAmount)}
            </td>
            <td class="py-3 text-end font-mono-tabular small">
              <div class="fw-semibold">${formatCurrency(b.totalAmount)}</div>
              ${balanceHtml}
            </td>
            <td class="py-3">
              <span class="status-badge status-${escapeHtml(b.bookingStatus)}">${escapeHtml(b.bookingStatus)}</span>
            </td>
            <td class="pe-4 py-3 text-end text-nowrap">
              <button type="button" class="btn btn-sm btn-light border-0 btn-row-invoice" data-id="${b.bookingId}" title="Invoice"><i class="bi bi-receipt"></i></button>
              ${payBtn}
              <button type="button" class="btn btn-sm btn-light border-0 btn-row-edit" data-id="${b.bookingId}" title="Edit"><i class="bi bi-pencil"></i></button>
              <button type="button" class="btn btn-sm btn-outline-danger border-0 btn-row-delete" data-id="${b.bookingId}" title="Delete"><i class="bi bi-trash"></i></button>
            </td>
          </tr>
        `;
      })
      .join('');

    tbody.querySelectorAll('.btn-row-invoice').forEach((btn) =>
      btn.addEventListener('click', () => openInvoiceModal(Number(btn.dataset.id)))
    );
    tbody.querySelectorAll('.btn-row-pay').forEach((btn) =>
      btn.addEventListener('click', () => openPaymentModal(Number(btn.dataset.id)))
    );
    tbody.querySelectorAll('.btn-row-edit').forEach((btn) =>
      btn.addEventListener('click', () => openEditModal(Number(btn.dataset.id)))
    );
    tbody.querySelectorAll('.btn-row-delete').forEach((btn) =>
      btn.addEventListener('click', () => openDeleteModal(Number(btn.dataset.id)))
    );
  }

  // --- Report Queries ---
  function setActiveReport(label, endpoint, rows) {
    state.bookings = Array.isArray(rows) ? rows : [];
    state.activeReport = { label, endpoint };

    const ctrl = document.getElementById('activeReportControls');
    ctrl.classList.remove('d-none');
    ctrl.classList.add('d-flex');
    document.getElementById('activeReportLabel').textContent = `Active: ${label}`;

    const trace = document.getElementById('reportQueryTrace');
    trace.classList.remove('d-none');
    trace.classList.add('d-flex');
    document.getElementById('reportEndpointText').textContent = `GET ${endpoint}`;
    document.getElementById('reportCountText').textContent = `${state.bookings.length} matching records`;

    renderBookingsTable();
  }

  async function resetReports() {
    state.activeReport = null;
    document.getElementById('reportErrorAlert').classList.add('d-none');
    document.getElementById('activeReportControls').classList.add('d-none');
    document.getElementById('activeReportControls').classList.remove('d-flex');
    document.getElementById('reportQueryTrace').classList.add('d-none');
    document.getElementById('reportQueryTrace').classList.remove('d-flex');
    await loadInitialData();
  }

  function showReportError(msg) {
    const el = document.getElementById('reportErrorAlert');
    el.textContent = msg;
    el.classList.remove('d-none');
  }

  // --- Booking Modal (Create / Edit + Validations + Conflict Check) ---
  function clearFormValidation() {
    document.getElementById('bookingFormError').classList.add('d-none');
    const fields = [
      'CustomerName',
      'CustomerPhone',
      'CustomerEmail',
      'HallName',
      'EventDate',
      'HallCapacity',
      'ExpectedGuests',
      'RentAmount',
      'AdvancePaid',
    ];
    fields.forEach((f) => {
      const input = document.getElementById(`f${f}`);
      const err = document.getElementById(`err${f}`);
      if (input) input.classList.remove('is-invalid');
      if (err) err.textContent = '';
    });
  }

  function setFieldError(fieldKey, msg) {
    const map = {
      customerName: 'CustomerName',
      customerPhone: 'CustomerPhone',
      customerEmail: 'CustomerEmail',
      hallName: 'HallName',
      eventDate: 'EventDate',
      hallCapacity: 'HallCapacity',
      expectedGuests: 'ExpectedGuests',
      rentAmount: 'RentAmount',
      advancePaid: 'AdvancePaid',
    };
    const suffix = map[fieldKey];
    if (suffix) {
      const input = document.getElementById(`f${suffix}`);
      const err = document.getElementById(`err${suffix}`);
      if (input) input.classList.add('is-invalid');
      if (err) err.textContent = msg;
    }
  }

  function updateLiveSummary() {
    const rent = document.getElementById('fRentAmount').value;
    const guests = document.getElementById('fExpectedGuests').value;
    const catering = document.getElementById('fCateringPackage').value;
    const decor = document.getElementById('fDecorTier').value;
    const advance = document.getElementById('fAdvancePaid').value;

    const p = calculatePricing(rent, guests, catering, decor, advance);
    document.getElementById('sumRent').textContent = formatCurrency(rent);
    document.getElementById('sumGuestsLabel').textContent = `Catering (${guests || 0} guests)`;
    document.getElementById('sumCatering').textContent = formatCurrency(p.cateringCost);
    document.getElementById('sumDecor').textContent = formatCurrency(p.decorCost);
    document.getElementById('sumSubtotal').textContent = formatCurrency(p.subtotal);
    document.getElementById('sumGst').textContent = formatCurrency(p.gstAmount);
    document.getElementById('sumTotal').textContent = formatCurrency(p.totalAmount);
    document.getElementById('sumAdvance').textContent = `− ${formatCurrency(advance)}`;
    document.getElementById('sumBalance').textContent = formatCurrency(p.balanceDue);
  }

  function scheduleConflictCheck() {
    clearTimeout(state.conflictTimer);
    const banner = document.getElementById('bookingConflictBanner');
    const submitBtn = document.getElementById('btnSubmitBooking');
    const status = document.getElementById('fBookingStatus').value;
    const hallName = document.getElementById('fHallName').value;
    const eventDate = document.getElementById('fEventDate').value;
    const timeSlot = document.getElementById('fTimeSlot').value;

    if (status === 'CANCELLED' || !hallName || !/^\d{4}-\d{2}-\d{2}$/.test(eventDate)) {
      banner.classList.add('d-none');
      state.conflictAvailable = true;
      submitBtn.disabled = false;
      return;
    }

    banner.className = 'alert alert-secondary py-2 px-3 small';
    banner.textContent = 'Checking hall availability...';

    state.conflictTimer = setTimeout(async () => {
      try {
        const params = new URLSearchParams({ hallName, eventDate, timeSlot });
        if (state.modalMode === 'edit' && state.editingId) {
          params.set('excludeId', String(state.editingId));
        }
        const res = await apiRequest(`${API_BOOKINGS}/check-conflict?${params.toString()}`);
        state.conflictAvailable = res.available;
        if (res.available) {
          banner.className = 'alert alert-success py-2 px-3 small';
          banner.innerHTML = `<i class="bi bi-check-circle me-1"></i> Slot Available: ${escapeHtml(hallName)} is open on ${escapeHtml(eventDate)} (${escapeHtml(timeSlot)}).`;
          submitBtn.disabled = false;
        } else {
          const c = res.conflict;
          banner.className = 'alert alert-danger py-2 px-3 small';
          banner.innerHTML = `<i class="bi bi-exclamation-triangle me-1"></i> Slot Conflict: ${escapeHtml(c.hallName)} is already reserved (${escapeHtml(c.bookingRef)} · ${escapeHtml(c.customerName)}, ${escapeHtml(c.timeSlot)}).`;
          submitBtn.disabled = true;
        }
      } catch {
        banner.classList.add('d-none');
        submitBtn.disabled = false;
      }
    }, 220);
  }

  function openCreateModal(prefillHall, prefillDate) {
    state.modalMode = 'create';
    state.editingId = null;
    clearFormValidation();

    const targetHall =
      state.halls.find((h) => h.name === prefillHall) || state.halls[0] || {
        name: 'Royal Darbar Grand Ballroom',
        maxCapacity: 850,
        baseRent: 285000,
      };

    document.getElementById('bookingModalTitle').textContent = 'New Pavilion Reservation';
    document.getElementById('btnSubmitBooking').textContent = 'Confirm Reservation';
    document.getElementById('fCustomerName').value = '';
    document.getElementById('fCustomerPhone').value = '';
    document.getElementById('fCustomerEmail').value = '';
    document.getElementById('fEventType').value = 'Wedding';
    document.getElementById('fBookingStatus').value = 'CONFIRMED';
    document.getElementById('fHallName').value = targetHall.name;
    document.getElementById('fEventDate').min = getOffsetIsoDate(1);
    document.getElementById('fEventDate').value = prefillDate || getOffsetIsoDate(10);
    document.getElementById('fTimeSlot').value = 'FULL_DAY';
    document.getElementById('fHallCapacity').value = targetHall.maxCapacity;
    document.getElementById('fExpectedGuests').value = Math.min(300, targetHall.maxCapacity);
    document.getElementById('fRentAmount').value = targetHall.baseRent;
    document.getElementById('fAdvancePaid').value = 100000;
    document.getElementById('fCateringPackage').value = 'ROYAL_VEG';
    document.getElementById('fDecorTier').value = 'CLASSIC';
    document.getElementById('fSpecialRequests').value = '';

    updateLiveSummary();
    scheduleConflictCheck();
    bookingModalInstance.show();
  }

  function openEditModal(bookingId) {
    const b = state.bookings.find((item) => item.bookingId === bookingId);
    if (!b) return;
    state.modalMode = 'edit';
    state.editingId = b.bookingId;
    clearFormValidation();

    document.getElementById('bookingModalTitle').textContent = `Edit Reservation ${b.bookingRef}`;
    document.getElementById('btnSubmitBooking').textContent = 'Save Changes';
    document.getElementById('fCustomerName').value = b.customerName;
    document.getElementById('fCustomerPhone').value = b.customerPhone || '';
    document.getElementById('fCustomerEmail').value = b.customerEmail || '';
    document.getElementById('fEventType').value = b.eventType || 'Wedding';
    document.getElementById('fBookingStatus').value = b.bookingStatus;
    document.getElementById('fHallName').value = b.hallName;
    document.getElementById('fEventDate').min =
      b.bookingStatus === 'CANCELLED' ? '' : getOffsetIsoDate(1);
    document.getElementById('fEventDate').value = b.eventDate;
    document.getElementById('fTimeSlot').value = b.timeSlot || 'FULL_DAY';
    document.getElementById('fHallCapacity').value = b.hallCapacity;
    document.getElementById('fExpectedGuests').value = b.expectedGuests;
    document.getElementById('fRentAmount').value = b.rentAmount;
    document.getElementById('fAdvancePaid').value = b.advancePaid;
    document.getElementById('fCateringPackage').value = b.cateringPackage || 'NONE';
    document.getElementById('fDecorTier').value = b.decorTier || 'CLASSIC';
    document.getElementById('fSpecialRequests').value = b.specialRequests || '';

    updateLiveSummary();
    scheduleConflictCheck();
    bookingModalInstance.show();
  }

  function validateBookingFormClient() {
    const errors = {};
    const rawCustomerName = document.getElementById('fCustomerName').value;
    const customerName = rawCustomerName.trim();
    const customerPhone = document.getElementById('fCustomerPhone').value.trim();
    const customerEmail = document.getElementById('fCustomerEmail').value.trim();
    const hallName = document.getElementById('fHallName').value.trim();
    const eventDate = document.getElementById('fEventDate').value.trim();
    const status = document.getElementById('fBookingStatus').value;
    const cap = Number(document.getElementById('fHallCapacity').value);
    const guests = Number(document.getElementById('fExpectedGuests').value);
    const rent = Number(document.getElementById('fRentAmount').value);
    const advance = Number(document.getElementById('fAdvancePaid').value || '0');
    const catering = document.getElementById('fCateringPackage').value;
    const decor = document.getElementById('fDecorTier').value;

    if (!customerName) {
      errors.customerName = 'Customer name is required.';
    } else if (/^\s/.test(rawCustomerName)) {
      errors.customerName = 'Customer name cannot start with a space.';
    } else if (customerName.startsWith('&')) {
      errors.customerName = "Customer name cannot start with '&'.";
    } else if (customerName.length < 2 || customerName.length > 100) {
      errors.customerName = 'Customer name must be between 2 and 100 characters.';
    } else if (/\d/.test(customerName)) {
      errors.customerName = 'Customer name cannot contain numbers.';
    } else if (!/^\p{L}[\p{L} &]*$/u.test(customerName)) {
      errors.customerName = "Only letters, spaces, and '&' (not at start) are allowed.";
    }

    if (!customerPhone) {
      errors.customerPhone = '10-digit mobile number is required.';
    } else if (!/^\d{10}$/.test(customerPhone)) {
      errors.customerPhone = 'Enter a valid 10-digit mobile number (digits only).';
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(customerEmail)) {
      errors.customerEmail = 'Enter a valid email address.';
    }
    if (!hallName) {
      errors.hallName = 'Please select a marriage hall.';
    }

    const today = getOffsetIsoDate(0);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(eventDate)) {
      errors.eventDate = 'Event date is required.';
    } else if (status !== 'CANCELLED' && eventDate <= today) {
      errors.eventDate = `Event date must be a future date after ${today}.`;
    }

    const matchedHall = state.halls.find((h) => h.name === hallName);
    if (!Number.isInteger(cap) || cap <= 50 || cap > 5000) {
      errors.hallCapacity = 'Hall capacity must be a whole number greater than 50.';
    } else if (matchedHall && cap > matchedHall.maxCapacity) {
      errors.hallCapacity = `Exceeds ${hallName} maximum capacity of ${matchedHall.maxCapacity} guests.`;
    }

    if (!Number.isInteger(guests) || guests < 20) {
      errors.expectedGuests = 'Expected guests must be at least 20.';
    } else if (Number.isInteger(cap) && guests > cap) {
      errors.expectedGuests = 'Expected guests cannot exceed hall capacity.';
    }

    if (!Number.isFinite(rent) || rent <= 0) {
      errors.rentAmount = 'Rent amount must be greater than ₹0.';
    }

    const pricing = calculatePricing(rent, guests, catering, decor, advance);
    if (!Number.isFinite(advance) || advance < 0) {
      errors.advancePaid = 'Advance paid cannot be negative.';
    } else if (pricing.totalAmount > 0 && advance > pricing.totalAmount) {
      errors.advancePaid = `Advance cannot exceed total payable (${formatCurrency(pricing.totalAmount)}).`;
    }

    return errors;
  }

  // --- Payment, Invoice, and Delete Modals ---
  function openPaymentModal(bookingId) {
    const b = state.bookings.find((item) => item.bookingId === bookingId);
    if (!b) return;
    state.paymentBooking = b;
    document.getElementById('paymentModalSubtitle').textContent = `${b.bookingRef} · ${b.customerName}`;
    document.getElementById('payTotalText').textContent = formatCurrency(b.totalAmount);
    document.getElementById('payAdvanceText').textContent = formatCurrency(b.advancePaid);
    document.getElementById('payBalanceText').textContent = formatCurrency(b.balanceDue);
    document.getElementById('paymentAmountInput').value = b.balanceDue;
    document.getElementById('paymentAmountInput').max = b.balanceDue;
    document.getElementById('paymentError').classList.add('d-none');
    paymentModalInstance.show();
  }

  function openInvoiceModal(bookingId) {
    const b = state.bookings.find((item) => item.bookingId === bookingId);
    if (!b) return;
    document.getElementById('invHeaderRef').textContent = `Reference ${b.bookingRef}`;
    const subtotal = Number(b.rentAmount) + Number(b.cateringCost) + Number(b.decorCost);
    const catInfo = CATERING_RATES[b.cateringPackage] || CATERING_RATES.NONE;
    const decInfo = DECOR_RATES[b.decorTier] || DECOR_RATES.CLASSIC;
    const slotLabel = TIME_SLOT_LABELS[b.timeSlot] || b.timeSlot;

    document.getElementById('invoiceBody').innerHTML = `
      <div class="d-flex flex-column flex-sm-row justify-content-between gap-3 pb-4 mb-4 border-bottom">
        <div>
          <h3 class="font-display fs-3 fw-semibold mb-1">Aurelia Pavilions</h3>
          <p class="small text-secondary mb-0">Heritage Banquet Estates · GSTIN 29AAACA9942L1Z8</p>
        </div>
        <div class="text-sm-end font-mono-tabular small">
          <div class="fw-semibold">${escapeHtml(b.bookingRef)}</div>
          <div class="text-secondary">Booking ID: #${b.bookingId}</div>
          <div class="text-secondary">Status: ${escapeHtml(b.bookingStatus)}</div>
        </div>
      </div>

      <div class="row g-4 pb-4 mb-4 border-bottom">
        <div class="col-sm-6">
          <p class="small text-secondary mb-1">Billed To</p>
          <p class="fw-semibold mb-1">${escapeHtml(b.customerName)}</p>
          <p class="small text-secondary mb-0">${escapeHtml(b.customerPhone)}</p>
          <p class="small text-secondary mb-0">${escapeHtml(b.customerEmail)}</p>
        </div>
        <div class="col-sm-6">
          <p class="small text-secondary mb-1">Event Schedule</p>
          <p class="fw-semibold mb-1">${escapeHtml(b.hallName)}</p>
          <p class="small text-secondary mb-0">${escapeHtml(formatDisplayDate(b.eventDate))} · ${escapeHtml(slotLabel)}</p>
          <p class="small text-secondary tabular-nums mb-0">${escapeHtml(b.eventType)} · ${b.expectedGuests} / ${b.hallCapacity} guests</p>
        </div>
      </div>

      <table class="table small mb-4">
        <thead>
          <tr class="text-secondary">
            <th>Description</th>
            <th class="text-end">Amount</th>
          </tr>
        </thead>
        <tbody>
          <tr>
            <td>
              <div class="fw-medium">Pavilion Venue Rental</div>
              <div class="text-secondary">${escapeHtml(b.hallName)}</div>
            </td>
            <td class="text-end font-mono-tabular">${formatCurrency(b.rentAmount)}</td>
          </tr>
          <tr>
            <td>
              <div class="fw-medium">${escapeHtml(catInfo.label)}</div>
              <div class="text-secondary tabular-nums">${b.expectedGuests} guests × ${formatCurrency(catInfo.perGuest)}</div>
            </td>
            <td class="text-end font-mono-tabular">${formatCurrency(b.cateringCost)}</td>
          </tr>
          <tr>
            <td>
              <div class="fw-medium">${escapeHtml(decInfo.label)}</div>
              <div class="text-secondary">${escapeHtml(decInfo.summary)}</div>
            </td>
            <td class="text-end font-mono-tabular">${formatCurrency(b.decorCost)}</td>
          </tr>
        </tbody>
      </table>

      <div class="ms-auto" style="max-width: 280px">
        <div class="d-flex justify-content-between small text-secondary mb-1">
          <span>Subtotal</span>
          <span class="font-mono-tabular">${formatCurrency(subtotal)}</span>
        </div>
        <div class="d-flex justify-content-between small text-secondary mb-2">
          <span>GST (18%)</span>
          <span class="font-mono-tabular">${formatCurrency(b.gstAmount)}</span>
        </div>
        <div class="d-flex justify-content-between fw-semibold fs-6 pt-2 border-top mb-2">
          <span>Total Invoice</span>
          <span class="font-mono-tabular">${formatCurrency(b.totalAmount)}</span>
        </div>
        <div class="d-flex justify-content-between small mb-2" style="color:#15803d">
          <span>Advance Paid</span>
          <span class="font-mono-tabular">− ${formatCurrency(b.advancePaid)}</span>
        </div>
        <div class="d-flex justify-content-between fw-semibold pt-2 border-top">
          <span>Balance Due</span>
          <span class="font-mono-tabular" style="color:#b45309">${formatCurrency(b.balanceDue)}</span>
        </div>
      </div>

      ${
        b.specialRequests
          ? `<div class="mt-4 pt-3 border-top small text-secondary"><strong>Special Instructions:</strong> ${escapeHtml(b.specialRequests)}</div>`
          : ''
      }
    `;
    invoiceModalInstance.show();
  }

  function openDeleteModal(bookingId) {
    const b = state.bookings.find((item) => item.bookingId === bookingId);
    if (!b) return;
    state.pendingDeleteBooking = b;
    document.getElementById('deleteModalTitle').textContent = `Delete Reservation #${b.bookingId}?`;
    document.getElementById('deleteModalMessage').innerHTML =
      `This will permanently remove booking <strong class="font-mono-tabular text-dark">${escapeHtml(b.bookingRef)}</strong> for <strong>${escapeHtml(b.customerName)}</strong> at ${escapeHtml(b.hallName)} on ${escapeHtml(formatDisplayDate(b.eventDate))}.`;
    deleteModalInstance.show();
  }

  function exportCsv() {
    const rows = getFilteredBookings();
    if (!rows.length) return;
    const headers = [
      'BookingID',
      'BookingRef',
      'CustomerName',
      'Phone',
      'Email',
      'HallName',
      'EventType',
      'EventDate',
      'TimeSlot',
      'HallCapacity',
      'ExpectedGuests',
      'RentAmount',
      'CateringPackage',
      'DecorTier',
      'GSTAmount',
      'TotalAmount',
      'AdvancePaid',
      'BalanceDue',
      'BookingStatus',
    ];
    const esc = (v) => {
      const s = String(v ?? '');
      return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
    };
    const csv = [
      headers.join(','),
      ...rows.map((b) =>
        [
          b.bookingId,
          b.bookingRef,
          b.customerName,
          b.customerPhone,
          b.customerEmail,
          b.hallName,
          b.eventType,
          b.eventDate,
          b.timeSlot,
          b.hallCapacity,
          b.expectedGuests,
          b.rentAmount,
          b.cateringPackage,
          b.decorTier,
          b.gstAmount,
          b.totalAmount,
          b.advancePaid,
          b.balanceDue,
          b.bookingStatus,
        ]
          .map(esc)
          .join(',')
      ),
    ].join('\n');

    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `hall-bookings-${getOffsetIsoDate(0)}.csv`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  }

  // --- Wire Up Events on DOM Ready ---
  document.addEventListener('DOMContentLoaded', () => {
    bookingModalInstance = new bootstrap.Modal(document.getElementById('bookingModal'));
    paymentModalInstance = new bootstrap.Modal(document.getElementById('paymentModal'));
    invoiceModalInstance = new bootstrap.Modal(document.getElementById('invoiceModal'));
    deleteModalInstance = new bootstrap.Modal(document.getElementById('deleteModal'));
    apiDocsModalInstance = new bootstrap.Modal(document.getElementById('apiDocsModal'));

    // Default dates
    const quickDateInput = document.getElementById('quickDateInput');
    quickDateInput.min = getOffsetIsoDate(1);
    quickDateInput.value = getOffsetIsoDate(12);

    document.getElementById('reportStartDate').value = getOffsetIsoDate(0);
    document.getElementById('reportEndDate').value = getOffsetIsoDate(60);

    // Header & Hero CTA buttons
    document.getElementById('btnHeaderReserve').addEventListener('click', () => openCreateModal());
    document.getElementById('btnHeroReserve').addEventListener('click', () => openCreateModal());
    document.getElementById('btnNewReservation').addEventListener('click', () => openCreateModal());
    document.getElementById('btnOpenApiSpec').addEventListener('click', () => apiDocsModalInstance.show());
    document.getElementById('btnFooterApiSpec').addEventListener('click', () => apiDocsModalInstance.show());
    document.getElementById('btnExportCsv').addEventListener('click', exportCsv);
    document.getElementById('btnPrintInvoice').addEventListener('click', () => window.print());

    // Quick Availability Checker
    document.getElementById('quickCheckForm').addEventListener('submit', async (e) => {
      e.preventDefault();
      const hallName = document.getElementById('quickHallSelect').value;
      const eventDate = document.getElementById('quickDateInput').value;
      const timeSlot = document.getElementById('quickSlotSelect').value;
      const fb = document.getElementById('quickCheckFeedback');
      const btn = document.getElementById('btnQuickCheck');

      btn.disabled = true;
      try {
        const params = new URLSearchParams({ hallName, eventDate, timeSlot });
        const res = await apiRequest(`${API_BOOKINGS}/check-conflict?${params.toString()}`);
        fb.classList.remove('d-none');
        if (res.available) {
          fb.innerHTML = `
            <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 small fw-medium" style="color:#15803d">
              <span><i class="bi bi-check-circle me-1"></i> ${escapeHtml(hallName)} is available on ${escapeHtml(eventDate)} (${escapeHtml(timeSlot)}).</span>
              <button type="button" id="btnQuickBookDate" class="btn btn-aurelia btn-sm">Proceed to Book This Date</button>
            </div>
          `;
          document
            .getElementById('btnQuickBookDate')
            .addEventListener('click', () => openCreateModal(hallName, eventDate));
        } else {
          const c = res.conflict;
          fb.innerHTML = `
            <div class="small fw-medium text-danger">
              <i class="bi bi-exclamation-triangle me-1"></i> Booked: ${escapeHtml(c.bookingRef)} (${escapeHtml(c.customerName)}, ${escapeHtml(c.timeSlot)}) holds this date.
            </div>
          `;
        }
      } catch (err) {
        fb.classList.remove('d-none');
        fb.innerHTML = `<div class="small text-danger">${escapeHtml(err.message)}</div>`;
      } finally {
        btn.disabled = false;
      }
    });

    // Calendar Controls
    document.getElementById('calendarHallFilter').addEventListener('change', (e) => {
      state.calendarHallFilter = e.target.value;
      loadCalendarAvailability();
    });
    document.getElementById('btnPrevMonth').addEventListener('click', () => {
      const dt = new Date(state.calendarYear, state.calendarMonth - 1, 1);
      state.calendarYear = dt.getFullYear();
      state.calendarMonth = dt.getMonth();
      loadCalendarAvailability();
    });
    document.getElementById('btnNextMonth').addEventListener('click', () => {
      const dt = new Date(state.calendarYear, state.calendarMonth + 1, 1);
      state.calendarYear = dt.getFullYear();
      state.calendarMonth = dt.getMonth();
      loadCalendarAvailability();
    });

    // Segmented Status Tabs & Live Search
    document.querySelectorAll('[data-status-tab]').forEach((tab) => {
      tab.addEventListener('click', () => {
        document.querySelectorAll('[data-status-tab]').forEach((t) => t.classList.remove('active'));
        tab.classList.add('active');
        state.statusTab = tab.dataset.statusTab;
        renderBookingsTable();
      });
    });

    document.getElementById('tableSearchInput').addEventListener('input', (e) => {
      state.searchTerm = e.target.value;
      renderBookingsTable();
    });

    // Report Triggers (using URLSearchParams)
    document.getElementById('reportDatesForm').addEventListener('submit', async (e) => {
      e.preventDefault();
      document.getElementById('reportErrorAlert').classList.add('d-none');
      const start = document.getElementById('reportStartDate').value;
      const end = document.getElementById('reportEndDate').value;
      if (!start || !end) return showReportError('Please select both start and end dates.');
      if (start > end) return showReportError('Start date cannot be after end date.');
      try {
        const params = new URLSearchParams({ start, end });
        const endpoint = `${API_BOOKINGS}/reports/dates?${params.toString()}`;
        const rows = await apiRequest(endpoint);
        setActiveReport(`Date Range: ${start} to ${end}`, endpoint, rows);
      } catch (err) {
        showReportError(err.message);
      }
    });

    document.getElementById('reportCapacityForm').addEventListener('submit', async (e) => {
      e.preventDefault();
      document.getElementById('reportErrorAlert').classList.add('d-none');
      const minCapacity = Number(document.getElementById('reportMinCapacity').value);
      if (!Number.isInteger(minCapacity) || minCapacity < 1) {
        return showReportError('Minimum capacity must be a positive whole number.');
      }
      try {
        const params = new URLSearchParams({ minCapacity: String(minCapacity) });
        const endpoint = `${API_BOOKINGS}/reports/capacity?${params.toString()}`;
        const rows = await apiRequest(endpoint);
        setActiveReport(`Minimum Capacity ≥ ${minCapacity} Guests`, endpoint, rows);
      } catch (err) {
        showReportError(err.message);
      }
    });

    document.getElementById('reportStatusForm').addEventListener('submit', async (e) => {
      e.preventDefault();
      document.getElementById('reportErrorAlert').classList.add('d-none');
      const status = document.getElementById('reportStatusSelect').value;
      try {
        const params = new URLSearchParams({ status });
        const endpoint = `${API_BOOKINGS}/reports/status?${params.toString()}`;
        const rows = await apiRequest(endpoint);
        setActiveReport(`Status Filter: ${status}`, endpoint, rows);
      } catch (err) {
        showReportError(err.message);
      }
    });

    document.getElementById('btnResetReport').addEventListener('click', resetReports);

    // Booking Form Dynamic Events
    document.getElementById('fHallName').addEventListener('change', (e) => {
      const found = state.halls.find((h) => h.name === e.target.value);
      if (found) {
        document.getElementById('fHallCapacity').value = found.maxCapacity;
        document.getElementById('fRentAmount').value = found.baseRent;
        const currGuests = Number(document.getElementById('fExpectedGuests').value) || 200;
        document.getElementById('fExpectedGuests').value = Math.min(currGuests, found.maxCapacity);
      }
      updateLiveSummary();
      scheduleConflictCheck();
    });

    ['fRentAmount', 'fExpectedGuests', 'fCateringPackage', 'fDecorTier', 'fAdvancePaid'].forEach(
      (id) => document.getElementById(id).addEventListener('input', updateLiveSummary)
    );

    ['fEventDate', 'fTimeSlot', 'fBookingStatus'].forEach((id) =>
      document.getElementById(id).addEventListener('change', scheduleConflictCheck)
    );

    document.getElementById('fCustomerName').addEventListener('input', (e) => {
      const raw = e.target.value;
      const errEl = document.getElementById('errCustomerName');
      const cleaned = raw.replace(/[^\p{L} &]/gu, '').replace(/^[\s&]+/, '');
      if (cleaned !== raw) {
        e.target.value = cleaned;
        e.target.classList.add('is-invalid');
        if (/^\s/.test(raw)) {
          errEl.textContent = 'Customer name cannot start with a space.';
        } else if (raw.startsWith('&')) {
          errEl.textContent = "Customer name cannot start with '&'.";
        } else if (/\d/.test(raw)) {
          errEl.textContent = 'Customer name cannot contain numbers.';
        } else {
          errEl.textContent = "Only letters, spaces, and '&' (not at start) are allowed.";
        }
      } else {
        e.target.classList.remove('is-invalid');
        errEl.textContent = '';
      }
    });

    document.getElementById('fCustomerPhone').addEventListener('input', (e) => {
      const digitsOnly = e.target.value.replace(/\D/g, '').slice(0, 10);
      if (e.target.value !== digitsOnly) {
        e.target.value = digitsOnly;
      }
      const errEl = document.getElementById('errCustomerPhone');
      if (digitsOnly.length > 0 && digitsOnly.length < 10) {
        e.target.classList.add('is-invalid');
        errEl.textContent = `Enter all 10 digits (${digitsOnly.length}/10).`;
      } else {
        e.target.classList.remove('is-invalid');
        errEl.textContent = '';
      }
    });

    // Submit Create / Update Booking
    document.getElementById('bookingForm').addEventListener('submit', async (e) => {
      e.preventDefault();
      clearFormValidation();

      const clientErrors = validateBookingFormClient();
      if (Object.keys(clientErrors).length > 0) {
        Object.entries(clientErrors).forEach(([k, msg]) => setFieldError(k, msg));
        const errBox = document.getElementById('bookingFormError');
        errBox.textContent = Object.values(clientErrors)[0];
        errBox.classList.remove('d-none');
        return;
      }

      const payload = {
        customerName: document.getElementById('fCustomerName').value.trim(),
        customerPhone: document.getElementById('fCustomerPhone').value.trim(),
        customerEmail: document.getElementById('fCustomerEmail').value.trim(),
        hallName: document.getElementById('fHallName').value.trim(),
        eventType: document.getElementById('fEventType').value,
        eventDate: document.getElementById('fEventDate').value,
        timeSlot: document.getElementById('fTimeSlot').value,
        hallCapacity: Number(document.getElementById('fHallCapacity').value),
        expectedGuests: Number(document.getElementById('fExpectedGuests').value),
        rentAmount: Number(document.getElementById('fRentAmount').value),
        cateringPackage: document.getElementById('fCateringPackage').value,
        decorTier: document.getElementById('fDecorTier').value,
        advancePaid: Number(document.getElementById('fAdvancePaid').value || '0'),
        bookingStatus: document.getElementById('fBookingStatus').value,
        specialRequests: document.getElementById('fSpecialRequests').value.trim(),
      };

      const btn = document.getElementById('btnSubmitBooking');
      btn.disabled = true;
      try {
        const isEdit = state.modalMode === 'edit' && state.editingId;
        const saved = await apiRequest(
          isEdit ? `${API_BOOKINGS}/${state.editingId}` : API_BOOKINGS,
          {
            method: isEdit ? 'PUT' : 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload),
          }
        );

        bookingModalInstance.hide();
        await resetReports();
        showToast(
          'success',
          isEdit
            ? `Reservation ${saved.bookingRef} updated.`
            : `Reservation ${saved.bookingRef} confirmed for ${saved.customerName}.`
        );
      } catch (err) {
        const errBox = document.getElementById('bookingFormError');
        errBox.textContent = err.message || 'Unable to save booking.';
        errBox.classList.remove('d-none');
        if (err.fieldErrors) {
          Object.entries(err.fieldErrors).forEach(([k, msg]) => setFieldError(k, msg));
        }
      } finally {
        btn.disabled = false;
      }
    });

    // Apply Payment
    document.getElementById('paymentForm').addEventListener('submit', async (e) => {
      e.preventDefault();
      const b = state.paymentBooking;
      if (!b) return;
      const errEl = document.getElementById('paymentError');
      errEl.classList.add('d-none');

      const amount = Number(document.getElementById('paymentAmountInput').value);
      if (!Number.isFinite(amount) || amount <= 0) {
        errEl.textContent = 'Payment amount must be greater than ₹0.';
        errEl.classList.remove('d-none');
        return;
      }
      if (amount > b.balanceDue) {
        errEl.textContent = `Payment cannot exceed remaining balance (${formatCurrency(b.balanceDue)}).`;
        errEl.classList.remove('d-none');
        return;
      }

      const btn = document.getElementById('btnApplyPayment');
      btn.disabled = true;
      try {
        const updated = await apiRequest(`${API_BOOKINGS}/${b.bookingId}/payment`, {
          method: 'PATCH',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ amount }),
        });
        paymentModalInstance.hide();
        state.bookings = state.bookings.map((item) =>
          item.bookingId === updated.bookingId ? updated : item
        );
        renderBookingsTable();
        await refreshSummaryAndCalendar();
        showToast(
          'success',
          `Payment recorded for ${updated.bookingRef}. Remaining balance: ${formatCurrency(updated.balanceDue)}.`
        );
      } catch (err) {
        errEl.textContent = err.message || 'Could not record payment.';
        errEl.classList.remove('d-none');
      } finally {
        btn.disabled = false;
      }
    });

    // Confirm Delete (Handles 204 No Content safely)
    document.getElementById('btnConfirmDelete').addEventListener('click', async () => {
      const b = state.pendingDeleteBooking;
      if (!b) return;
      const btn = document.getElementById('btnConfirmDelete');
      btn.disabled = true;
      try {
        await apiRequest(`${API_BOOKINGS}/${b.bookingId}`, { method: 'DELETE' });
        deleteModalInstance.hide();
        state.bookings = state.bookings.filter((item) => item.bookingId !== b.bookingId);
        renderBookingsTable();
        await refreshSummaryAndCalendar();
        showToast('success', `Booking ${b.bookingRef} deleted.`);
      } catch (err) {
        showToast('error', err.message || 'Failed to delete booking.');
      } finally {
        btn.disabled = false;
      }
    });

    // Boot
    loadInitialData();
  });
})();
