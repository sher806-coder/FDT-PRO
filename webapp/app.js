(function () {
  "use strict";

  const STORAGE_KEY = "fdt_pro_standalone_web_v1";
  const MAX_LOGO_BYTES = 400 * 1024;
  const ALLOWED_LOGO_MIMES = [
    "image/png",
    "image/jpeg",
    "image/jpg",
    "image/webp",
    "image/gif"
  ];

  const TAB_TITLES = {
    dashboard: "Dashboard",
    register: "FDT Register",
    entry: "New / Edit FDT Entry",
    wetcalc: "Wet Density Calculator",
    materials: "Materials & Lab Quality",
    trends: "Trends & Proctor Curves",
    project: "Project Settings & Sync"
  };

  const MATERIAL_PREFIX = {
    Embankment: "EMB",
    Backfilling: "BF",
    Subbase: "SB",
    "Road Base": "RB",
    "Wet Mix": "WMM",
    Subgrade: "SG",
    Other: "OTH"
  };

  const PARTY_SLOTS = [
    { key: "employerLogo", role: "Client / Employer", nameKey: "employer" },
    { key: "consultantLogo", role: "Consultant", nameKey: "consultant" },
    { key: "contractorLogo", role: "Main Contractor", nameKey: "contractor" },
    { key: "subContractorLogo", role: "Sub-Contractor", nameKey: "subContractor" }
  ];

  function defaultState() {
    return {
      project: {
        id: "web_project_1",
        projectName: "",
        contractNumber: "",
        location: "",
        employer: "",
        consultant: "",
        contractor: "",
        subContractor: "",
        consultantRequestTemplateFileName: "",
        consultantRequestTemplateNotes: "",
        employerLogo: "",
        consultantLogo: "",
        contractorLogo: "",
        subContractorLogo: ""
      },
      fdtRecords: [],
      materialQualityReports: []
    };
  }

  let state = loadState();
  let activeMaterialChip = "ALL";
  let editingRefKey = null;
  let lastCalcResult = null;
  let toastTimer = null;

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return defaultState();
      const parsed = JSON.parse(raw);
      return {
        project: Object.assign(defaultState().project, parsed.project || {}),
        fdtRecords: Array.isArray(parsed.fdtRecords) ? parsed.fdtRecords : [],
        materialQualityReports: Array.isArray(parsed.materialQualityReports)
          ? parsed.materialQualityReports
          : []
      };
    } catch (_) {
      return defaultState();
    }
  }

  function saveState() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
      updateSidebarStatus("Saved locally • " + state.fdtRecords.length + " FDTs");
    } catch (_) {
      showToast("Browser storage is full. Export a Sync JSON backup now.", true);
    }
  }

  function esc(val) {
    return String(val == null ? "" : val)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function safeImageDataUri(uri) {
    if (typeof uri !== "string") return "";
    const trimmed = uri.trim();
    const ok = /^data:image\/(png|jpeg|jpg|webp|gif);base64,/i.test(trimmed);
    return ok ? trimmed : "";
  }

  function csvCell(val) {
    let s = String(val == null ? "" : val);
    if (/^[=+\-@\t\r]/.test(s)) {
      s = "'" + s;
    }
    if (/[",\r\n]/.test(s)) {
      s = '"' + s.replace(/"/g, '""') + '"';
    }
    return s;
  }

  function fmt(n, digits) {
    return typeof n === "number" && isFinite(n) && n > 0
      ? n.toFixed(digits)
      : "-";
  }

  function parseOptionalNumber(id) {
    const el = document.getElementById(id);
    if (!el) return null;
    const raw = String(el.value || "").trim();
    if (!raw) return null;
    const num = parseFloat(raw);
    return isFinite(num) ? num : null;
  }

  function todayIso() {
    return new Date().toISOString().slice(0, 10);
  }

  function showToast(msg, isError) {
    const el = document.getElementById("statusToast");
    if (!el) return;
    el.textContent = msg;
    el.classList.remove("hidden");
    if (isError) {
      el.style.background = "#FCE8E8";
      el.style.color = "#B42318";
      el.style.borderColor = "#F5C2C0";
    } else {
      el.style.background = "";
      el.style.color = "";
      el.style.borderColor = "";
    }
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      el.classList.add("hidden");
    }, 5200);
  }

  function updateSidebarStatus(text) {
    const el = document.getElementById("sidebarSyncStatus");
    if (el) el.textContent = text;
  }

  function materialPrefix(material) {
    const m = String(material || "").trim();
    return MATERIAL_PREFIX[m] || "OTH";
  }

  function nextMaterialSerial(material) {
    const prefix = materialPrefix(material);
    let maxSeq = 0;
    state.fdtRecords.forEach((r) => {
      const mat = r.soilType || r.layerReference || "";
      if (materialPrefix(mat) === prefix) {
        if (typeof r.materialSerialNumber === "number" && r.materialSerialNumber > maxSeq) {
          maxSeq = r.materialSerialNumber;
        }
        const lbl = String(r.materialSerialLabel || "");
        const match = lbl.match(new RegExp("^" + prefix + "-(\\d+)$", "i"));
        if (match) {
          const parsed = parseInt(match[1], 10);
          if (parsed > maxSeq) maxSeq = parsed;
        }
      }
    });
    const nextNum = maxSeq + 1;
    return {
      number: nextNum,
      label: prefix + "-" + String(nextNum).padStart(3, "0")
    };
  }

  function mergePayloads(baseRecords, baseMtrs, incoming) {
    const recMap = new Map();
    let addedRec = 0;
    let updatedRec = 0;

    (baseRecords || []).forEach((r) => {
      if (r && r.senderRefNumber) {
        recMap.set(String(r.senderRefNumber).trim().toLowerCase(), r);
      }
    });

    const incRecords = Array.isArray(incoming.fdtRecords)
      ? incoming.fdtRecords
      : Array.isArray(incoming.records)
        ? incoming.records
        : [];

    incRecords.forEach((r) => {
      if (!r || !r.senderRefNumber) return;
      const key = String(r.senderRefNumber).trim().toLowerCase();
      if (recMap.has(key)) {
        updatedRec++;
        recMap.set(key, Object.assign({}, recMap.get(key), r));
      } else {
        addedRec++;
        recMap.set(key, r);
      }
    });

    const mtrMap = new Map();
    let addedMtr = 0;
    let updatedMtr = 0;

    (baseMtrs || []).forEach((m) => {
      if (m && m.requestNumber) {
        mtrMap.set(String(m.requestNumber).trim().toLowerCase(), m);
      }
    });

    const incMtrs = Array.isArray(incoming.materialQualityReports)
      ? incoming.materialQualityReports
      : Array.isArray(incoming.materialRequests)
        ? incoming.materialRequests
        : [];

    incMtrs.forEach((m) => {
      if (!m || !m.requestNumber) return;
      const key = String(m.requestNumber).trim().toLowerCase();
      if (mtrMap.has(key)) {
        updatedMtr++;
        mtrMap.set(key, Object.assign({}, mtrMap.get(key), m));
      } else {
        addedMtr++;
        mtrMap.set(key, m);
      }
    });

    return {
      fdtRecords: Array.from(recMap.values()),
      materialQualityReports: Array.from(mtrMap.values()),
      addedRec,
      updatedRec,
      addedMtr,
      updatedMtr
    };
  }

  function switchTab(tabId) {
    if (!TAB_TITLES[tabId]) return;
    document.querySelectorAll(".nav-btn").forEach((btn) => {
      btn.classList.toggle("active", btn.getAttribute("data-tab") === tabId);
    });
    document.querySelectorAll(".tab-panel").forEach((panel) => {
      panel.classList.toggle("active", panel.id === "tab-" + tabId);
    });
    const titleEl = document.getElementById("pageTitle");
    if (titleEl) titleEl.textContent = TAB_TITLES[tabId];
    if (tabId === "trends") renderTrends();
    if (tabId === "dashboard") renderDashboard();
  }

  function renderHeader() {
    const p = state.project;
    const sub = document.getElementById("projectSubtitle");
    if (sub) {
      const parts = [];
      if (p.projectName) parts.push(p.projectName);
      if (p.contractNumber) parts.push("Contract: " + p.contractNumber);
      if (p.location) parts.push(p.location);
      sub.textContent = parts.length
        ? parts.join(" • ")
        : "Configure your project in Project & Sync";
    }

    const headerEl = document.getElementById("partyHeader");
    if (headerEl) {
      const cards = [];
      const addCard = (role, name, logo) => {
        const safeLogo = safeImageDataUri(logo);
        const imgHtml = safeLogo
          ? '<img class="party-logo" src="' + esc(safeLogo) + '" alt="' + esc(role) + ' logo">'
          : "";
        cards.push(
          '<div class="party-card">' +
            imgHtml +
            '<div class="party-role">' + esc(role) + "</div>" +
            '<div class="party-name">' + esc(name || "-") + "</div>" +
          "</div>"
        );
      };

      const hasAnyParty =
        p.employer || p.consultant || p.contractor || p.subContractor ||
        p.employerLogo || p.consultantLogo || p.contractorLogo || p.subContractorLogo;

      if (hasAnyParty) {
        addCard("Client / Employer", p.employer, p.employerLogo);
        addCard("Consultant", p.consultant, p.consultantLogo);
        addCard("Main Contractor", p.contractor, p.contractorLogo);
        if (p.subContractor || p.subContractorLogo) {
          addCard("Sub-Contractor", p.subContractor, p.subContractorLogo);
        }
        headerEl.innerHTML = cards.join("");
        headerEl.classList.remove("hidden");
      } else {
        headerEl.innerHTML = "";
        headerEl.classList.add("hidden");
      }
    }

    const banner = document.getElementById("templateBanner");
    if (banner) {
      const notes = [];
      if (p.consultantRequestTemplateFileName) {
        notes.push("Sample Form: " + p.consultantRequestTemplateFileName);
      }
      if (p.consultantRequestTemplateNotes) {
        notes.push(p.consultantRequestTemplateNotes);
      }
      if (notes.length) {
        banner.innerHTML = "<b>Consultant Request Format:</b> " + esc(notes.join(" • "));
        banner.classList.remove("hidden");
      } else {
        banner.classList.add("hidden");
      }
    }
  }

  function recordPrimarySpot(rec) {
    return (rec && Array.isArray(rec.spots) && rec.spots[0]) || {};
  }

  function docStatusLabel(rec) {
    const soft = rec.softCopyStatus || "Pending";
    const orig = rec.originalCopyStatus || "Pending";
    return "S:" + soft + " / O:" + orig;
  }

  function renderDashboard() {
    const all = state.fdtRecords;
    const passCount = all.filter((r) => r.overallResult === "PASS").length;
    const failCount = all.filter((r) => r.overallResult === "FAIL").length;
    const pendingCount = all.length - passCount - failCount;
    const passRate = passCount + failCount > 0
      ? ((passCount * 100) / (passCount + failCount)).toFixed(1) + "%"
      : "-";

    const kpiEl = document.getElementById("dashboardKpis");
    if (kpiEl) {
      kpiEl.innerHTML =
        '<div class="kpi"><div class="lbl">Total FDTs</div><div class="val">' + all.length + "</div></div>" +
        '<div class="kpi pass"><div class="lbl">PASS</div><div class="val">' + passCount + "</div></div>" +
        '<div class="kpi fail"><div class="lbl">FAIL</div><div class="val">' + failCount + "</div></div>" +
        '<div class="kpi"><div class="lbl">Pending</div><div class="val">' + pendingCount + "</div></div>" +
        '<div class="kpi"><div class="lbl">Pass Rate</div><div class="val">' + passRate + "</div></div>" +
        '<div class="kpi"><div class="lbl">Quality Reports</div><div class="val">' + state.materialQualityReports.length + "</div></div>";
    }

    const softDone = all.filter((r) => r.softCopyStatus === "Received").length;
    const origDone = all.filter(
      (r) => r.originalCopyStatus === "Received" || r.originalCopyStatus === "Verified"
    ).length;
    const linkedQuality = all.filter((r) => !!String(r.qualityTestReportRef || "").trim()).length;
    const approvedMtr = state.materialQualityReports.filter((m) => m.status === "APPROVED").length;

    const docEl = document.getElementById("docReadinessList");
    if (docEl) {
      docEl.innerHTML =
        '<div class="stat-item"><span>Soft Copy Lab Reports Received</span><b>' + softDone + " / " + all.length + "</b></div>" +
        '<div class="stat-item"><span>Original Hard Copies Received / Verified</span><b>' + origDone + " / " + all.length + "</b></div>" +
        '<div class="stat-item"><span>FDTs Linked to Quality Report Ref</span><b>' + linkedQuality + " / " + all.length + "</b></div>" +
        '<div class="stat-item"><span>Approved Material Quality Reports</span><b>' + approvedMtr + " / " + state.materialQualityReports.length + "</b></div>";
    }

    const recentBody = document.getElementById("recentFdtBody");
    if (recentBody) {
      const recent = all.slice().reverse().slice(0, 8);
      if (!recent.length) {
        recentBody.innerHTML = '<tr><td colspan="9" class="muted">No FDT records yet. Click "+ New FDT" or import a Sync JSON from Android.</td></tr>';
      } else {
        recentBody.innerHTML = recent.map((r) => {
          const s0 = recordPrimarySpot(r);
          const res = r.overallResult || "PENDING";
          return "<tr>" +
            "<td><b>" + esc(r.senderRefNumber) + "</b></td>" +
            "<td>" + esc(r.materialSerialLabel || "-") + "</td>" +
            "<td>" + esc(r.testingDate || "-") + "</td>" +
            "<td>" + esc(r.testMethod || "-") + "</td>" +
            "<td>" + esc(r.soilType || r.layerReference || "-") + "</td>" +
            "<td>" + esc(r.locationDisplay || r.roadStructure || "-") + "</td>" +
            "<td>" + fmt(s0.fieldDryDensity, 3) + "</td>" +
            "<td>" + (typeof s0.compactionPct === "number" && isFinite(s0.compactionPct) ? s0.compactionPct.toFixed(1) + "%" : "-") + "</td>" +
            '<td><span class="badge ' + esc(res) + '">' + esc(res) + "</span></td>" +
          "</tr>";
        }).join("");
      }
    }

    drawProctorCanvas(document.getElementById("dashProctorCanvas"), all, 95);
  }

  function getFilteredRegisterRecords() {
    const q = String((document.getElementById("regSearch") || {}).value || "").trim().toLowerCase();
    const std = (document.getElementById("regStdFilter") || {}).value || "ALL";
    const resFilter = (document.getElementById("regResultFilter") || {}).value || "ALL";

    return state.fdtRecords.filter((r) => {
      const mat = String(r.soilType || r.layerReference || "Other").trim();
      const matOk = activeMaterialChip === "ALL" || mat === activeMaterialChip;
      const method = String(r.testMethod || "");
      const stdOk = std === "ALL" || method.toUpperCase().includes(std.toUpperCase());
      const res = r.overallResult || "PENDING";
      const resOk = resFilter === "ALL" || res === resFilter;
      const hay = [
        r.senderRefNumber,
        r.materialSerialLabel,
        mat,
        r.locationDisplay,
        r.roadStructure,
        r.qualityTestReportRef,
        r.labReportNumber,
        r.wirNumber,
        r.remarks
      ].join(" ").toLowerCase();
      const qOk = !q || hay.includes(q);
      return matOk && stdOk && resOk && qOk;
    });
  }

  function renderRegister() {
    const all = state.fdtRecords;
    const materials = Array.from(
      new Set(all.map((r) => String(r.soilType || r.layerReference || "Other").trim()).filter(Boolean))
    );
    const chipsEl = document.getElementById("regMaterialChips");
    if (chipsEl) {
      chipsEl.innerHTML = "";
      ["ALL"].concat(materials).forEach((mat) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "chip" + (activeMaterialChip === mat ? " active" : "");
        btn.textContent = mat === "ALL" ? "All Materials (" + all.length + ")" : mat;
        btn.addEventListener("click", () => {
          activeMaterialChip = mat;
          renderRegister();
        });
        chipsEl.appendChild(btn);
      });
    }

    const filtered = getFilteredRegisterRecords();
    const tbody = document.getElementById("registerBody");
    if (!tbody) return;

    if (!filtered.length) {
      tbody.innerHTML = '<tr><td colspan="15" class="muted">No matching FDT records found.</td></tr>';
      return;
    }

    tbody.innerHTML = filtered.map((r) => {
      const s0 = recordPrimarySpot(r);
      const res = r.overallResult || "PENDING";
      const refEnc = esc(r.senderRefNumber);
      return "<tr>" +
        "<td><b>" + refEnc + "</b></td>" +
        "<td>" + esc(r.materialSerialLabel || "-") + "</td>" +
        "<td>" + esc(r.testingDate || "-") + "</td>" +
        "<td>" + esc(r.testMethod || "-") + "</td>" +
        "<td>" + esc(r.soilType || r.layerReference || "-") + "</td>" +
        "<td>" + esc(r.locationDisplay || r.roadStructure || "-") + "</td>" +
        "<td>" + fmt(s0.wetDensity, 3) + "</td>" +
        "<td>" + fmt(s0.moistureContentPct, 1) + "</td>" +
        "<td>" + fmt(s0.fieldDryDensity, 3) + "</td>" +
        "<td>" + fmt(r.mdd, 3) + "</td>" +
        "<td>" + (typeof s0.compactionPct === "number" && isFinite(s0.compactionPct) ? s0.compactionPct.toFixed(1) + "%" : "-") + "</td>" +
        "<td>" + esc(r.qualityTestReportRef || "-") + "</td>" +
        "<td>" + esc(docStatusLabel(r)) + "</td>" +
        '<td><span class="badge ' + esc(res) + '">' + esc(res) + "</span></td>" +
        '<td><button class="btn outline sm" type="button" data-edit-ref="' + refEnc + '">Edit</button></td>' +
      "</tr>";
    }).join("");

    tbody.querySelectorAll("[data-edit-ref]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const ref = btn.getAttribute("data-edit-ref");
        loadRecordIntoEntry(ref);
      });
    });
  }

  function loadRecordIntoEntry(refNumber) {
    const rec = state.fdtRecords.find(
      (r) => String(r.senderRefNumber || "").toLowerCase() === String(refNumber || "").toLowerCase()
    );
    if (!rec) return;
    const s0 = recordPrimarySpot(rec);
    editingRefKey = String(rec.senderRefNumber).trim().toLowerCase();

    document.getElementById("entryHeading").textContent = "Edit FDT Record — " + rec.senderRefNumber;
    document.getElementById("entryRef").value = rec.senderRefNumber || "";
    document.getElementById("entryDate").value = rec.testingDate || todayIso();
    document.getElementById("entryStd").value = rec.testMethod || "ASTM D1556";
    document.getElementById("entryMaterial").value = rec.soilType || rec.layerReference || "Embankment";
    document.getElementById("entryWir").value = rec.wirNumber || "";
    document.getElementById("entryLocation").value = rec.locationDisplay || rec.roadStructure || "";
    document.getElementById("entryWet").value = s0.wetDensity != null ? s0.wetDensity : "";
    document.getElementById("entryMoist").value = s0.moistureContentPct != null ? s0.moistureContentPct : "";
    document.getElementById("entryMdd").value = rec.mdd != null ? rec.mdd : "";
    document.getElementById("entryOmc").value = rec.omc != null ? rec.omc : "";
    document.getElementById("entryReqPct").value = rec.acceptanceThreshold != null ? rec.acceptanceThreshold : "95.0";
    document.getElementById("entryQualityRef").value = rec.qualityTestReportRef || "";
    document.getElementById("entryLabName").value = rec.laboratoryName || "";
    document.getElementById("entryLabReportNo").value = rec.labReportNumber || "";
    document.getElementById("entrySoftCopy").value = rec.softCopyStatus || "Pending";
    document.getElementById("entryOrigCopy").value = rec.originalCopyStatus || "Pending";
    document.getElementById("entryRemarks").value = rec.remarks || "";

    const badge = document.getElementById("nextSerialPreview");
    if (badge) badge.textContent = "Serial: " + (rec.materialSerialLabel || "Auto");
    updateEntryLiveCalc();
    switchTab("entry");
  }

  function clearEntryForm() {
    editingRefKey = null;
    document.getElementById("fdtEntryForm").reset();
    document.getElementById("entryHeading").textContent = "Record Field Density Test (FDT)";
    document.getElementById("entryDate").value = todayIso();
    document.getElementById("entryReqPct").value = "95.0";
    updateNextSerialBadge();
    updateEntryLiveCalc();
  }

  function updateNextSerialBadge() {
    const badge = document.getElementById("nextSerialPreview");
    if (!badge || editingRefKey) return;
    const mat = document.getElementById("entryMaterial").value;
    badge.textContent = "Next Serial: " + nextMaterialSerial(mat).label;
  }

  function updateEntryLiveCalc() {
    const wet = parseOptionalNumber("entryWet");
    const moist = parseOptionalNumber("entryMoist");
    const mdd = parseOptionalNumber("entryMdd");
    const req = parseOptionalNumber("entryReqPct") || 95.0;
    const out = document.getElementById("entryLiveCalc");
    if (!out) return;

    if (wet != null && wet > 0 && moist != null && moist >= 0) {
      const dry = wet / (1 + moist / 100);
      if (mdd != null && mdd > 0) {
        const comp = (dry / mdd) * 100;
        const verdict = comp >= req ? "PASS" : "FAIL";
        out.textContent =
          "Dry Density: " + dry.toFixed(3) + " g/cc  •  Compaction: " + comp.toFixed(1) + "%  •  Required: " + req.toFixed(1) + "%  •  Result: " + verdict;
      } else {
        out.textContent = "Dry Density: " + dry.toFixed(3) + " g/cc  •  Enter Lab MDD to compute Compaction % and PASS/FAIL.";
      }
    } else {
      out.textContent = "Enter Wet Density, Moisture %, and Lab MDD to auto-compute Dry Density, Compaction %, and PASS/FAIL.";
    }
  }

  function handleSaveFdt(ev) {
    ev.preventDefault();
    const ref = document.getElementById("entryRef").value.trim();
    if (!ref) {
      showToast("FDT Reference No. is required.", true);
      return;
    }

    const mat = document.getElementById("entryMaterial").value;
    const loc = document.getElementById("entryLocation").value.trim();
    const wet = parseOptionalNumber("entryWet");
    const moist = parseOptionalNumber("entryMoist");
    const mdd = parseOptionalNumber("entryMdd");
    const omc = parseOptionalNumber("entryOmc");
    const req = parseOptionalNumber("entryReqPct") || 95.0;

    const dry = wet != null && wet > 0 && moist != null && moist >= 0
      ? wet / (1 + moist / 100)
      : null;
    const comp = dry != null && mdd != null && mdd > 0 ? (dry / mdd) * 100 : null;
    const result = comp == null ? "PENDING" : comp >= req ? "PASS" : "FAIL";

    const refLower = ref.toLowerCase();
    const existing = state.fdtRecords.find(
      (r) => String(r.senderRefNumber || "").trim().toLowerCase() === (editingRefKey || refLower)
    );

    const serialInfo = existing && existing.materialSerialLabel
      ? { number: existing.materialSerialNumber || 1, label: existing.materialSerialLabel }
      : nextMaterialSerial(mat);

    const rec = Object.assign({}, existing || {}, {
      serialNumber: existing && existing.serialNumber ? existing.serialNumber : state.fdtRecords.length + 1,
      materialSerialNumber: serialInfo.number,
      materialSerialLabel: serialInfo.label,
      senderRefNumber: ref,
      testingDate: document.getElementById("entryDate").value || todayIso(),
      testMethod: document.getElementById("entryStd").value,
      soilType: mat,
      layerReference: mat,
      wirNumber: document.getElementById("entryWir").value.trim(),
      locationDisplay: loc,
      roadStructure: loc,
      qualityTestReportRef: document.getElementById("entryQualityRef").value.trim(),
      laboratoryName: document.getElementById("entryLabName").value.trim(),
      labReportNumber: document.getElementById("entryLabReportNo").value.trim(),
      softCopyStatus: document.getElementById("entrySoftCopy").value,
      originalCopyStatus: document.getElementById("entryOrigCopy").value,
      remarks: document.getElementById("entryRemarks").value.trim(),
      mdd: mdd != null && mdd > 0 ? mdd : null,
      omc: omc != null && omc >= 0 ? omc : null,
      acceptanceThreshold: req,
      overallResult: result,
      status: result === "PENDING" ? "TESTED" : result,
      spots: [
        {
          spotId: "web_1",
          spotChainage: loc,
          spotPosition: "CL",
          wetDensity: wet != null && wet > 0 ? wet : null,
          moistureContentPct: moist != null && moist >= 0 ? moist : null,
          fieldDryDensity: dry,
          compactionPct: comp,
          result: result,
          remarks: document.getElementById("entryRemarks").value.trim()
        }
      ]
    });

    if (existing) {
      const idx = state.fdtRecords.indexOf(existing);
      state.fdtRecords[idx] = rec;
    } else {
      state.fdtRecords.push(rec);
    }

    saveState();
    clearEntryForm();
    renderAll();
    showToast("Saved " + ref + " (" + serialInfo.label + ") — " + result + ".");
    switchTab("register");
  }

  function computeWetDensityCalc() {
    const wetSoil = parseOptionalNumber("calcWetSoil");
    const sandBefore = parseOptionalNumber("calcSandBefore");
    const sandAfter = parseOptionalNumber("calcSandAfter");
    const coneMass = parseOptionalNumber("calcConeMass") || 0;
    const sandBulk = parseOptionalNumber("calcSandBulk") || 1.42;
    const directVol = parseOptionalNumber("calcDirectVol");

    let holeVol = null;
    if (directVol != null && directVol > 0) {
      holeVol = directVol;
    } else if (sandBefore != null && sandAfter != null && sandBulk > 0) {
      const sandInHole = sandBefore - sandAfter - coneMass;
      if (sandInHole > 0) holeVol = sandInHole / sandBulk;
    }

    const wetDensity = wetSoil != null && wetSoil > 0 && holeVol != null && holeVol > 0
      ? wetSoil / holeVol
      : null;

    const tinWt = parseOptionalNumber("calcTinWt");
    const wetTin = parseOptionalNumber("calcWetTin");
    const dryTin = parseOptionalNumber("calcDryTin");
    const directMoist = parseOptionalNumber("calcDirectMoist");

    let moistPct = null;
    if (directMoist != null && directMoist >= 0) {
      moistPct = directMoist;
    } else if (tinWt != null && wetTin != null && dryTin != null) {
      const drySoil = dryTin - tinWt;
      const water = wetTin - dryTin;
      if (drySoil > 0 && water >= 0) {
        moistPct = (water / drySoil) * 100;
      }
    }

    const mdd = parseOptionalNumber("calcMdd");
    const req = parseOptionalNumber("calcReq") || 95.0;

    const dryDensity = wetDensity != null && moistPct != null
      ? wetDensity / (1 + moistPct / 100)
      : null;
    const compactionPct = dryDensity != null && mdd != null && mdd > 0
      ? (dryDensity / mdd) * 100
      : null;
    const status = compactionPct == null ? "PENDING" : compactionPct >= req ? "PASS" : "FAIL";

    lastCalcResult = { holeVol, wetDensity, moistPct, dryDensity, compactionPct, mdd, req, status };

    const out = document.getElementById("calcOutputs");
    if (!out) return;
    const statusClass = status === "PASS" ? " pass" : status === "FAIL" ? " fail" : "";
    out.innerHTML =
      '<div class="kpi"><div class="lbl">Hole Volume (cc)</div><div class="val">' + (holeVol != null ? holeVol.toFixed(1) : "-") + "</div></div>" +
      '<div class="kpi"><div class="lbl">Wet Density (g/cc)</div><div class="val">' + (wetDensity != null ? wetDensity.toFixed(3) : "-") + "</div></div>" +
      '<div class="kpi"><div class="lbl">Moisture (%)</div><div class="val">' + (moistPct != null ? moistPct.toFixed(1) + "%" : "-") + "</div></div>" +
      '<div class="kpi"><div class="lbl">Dry Density (g/cc)</div><div class="val">' + (dryDensity != null ? dryDensity.toFixed(3) : "-") + "</div></div>" +
      '<div class="kpi' + statusClass + '"><div class="lbl">Compaction (%)</div><div class="val">' + (compactionPct != null ? compactionPct.toFixed(1) + "%" : "-") + "</div></div>" +
      '<div class="kpi' + statusClass + '"><div class="lbl">Result</div><div class="val">' + esc(status) + "</div></div>";
  }

  function handleSendCalcToEntry() {
    computeWetDensityCalc();
    if (!lastCalcResult || lastCalcResult.wetDensity == null) {
      showToast("Enter valid Sand Cone weights or Hole Volume first.", true);
      return;
    }
    clearEntryForm();
    document.getElementById("entryWet").value = lastCalcResult.wetDensity.toFixed(3);
    if (lastCalcResult.moistPct != null) {
      document.getElementById("entryMoist").value = lastCalcResult.moistPct.toFixed(1);
    }
    if (lastCalcResult.mdd != null && lastCalcResult.mdd > 0) {
      document.getElementById("entryMdd").value = lastCalcResult.mdd.toFixed(3);
    }
    document.getElementById("entryReqPct").value = lastCalcResult.req.toFixed(1);
    updateEntryLiveCalc();
    switchTab("entry");
    showToast("Calculator values copied into New FDT Entry.");
  }

  function renderMaterials() {
    const onlyFdt = !!document.getElementById("mtrOnlyFdtToggle").checked;
    const rows = state.materialQualityReports.filter((m) => !onlyFdt || m.relatedToFdt !== false);
    const tbody = document.getElementById("mtrBody");
    if (!tbody) return;

    if (!rows.length) {
      tbody.innerHTML = '<tr><td colspan="8" class="muted">No material testing requests recorded yet.</td></tr>';
      return;
    }

    tbody.innerHTML = rows.map((m) => {
      const status = m.status || "REQUESTED";
      return "<tr>" +
        "<td><b>" + esc(m.requestNumber) + "</b></td>" +
        "<td>" + esc(m.materialName || "-") + "</td>" +
        "<td>" + esc(m.testMethodStandard || "-") + "</td>" +
        "<td>" + (m.relatedToFdt === false ? "No" : "Yes") + "</td>" +
        "<td>" + esc(m.labReportNumber || "-") + "</td>" +
        "<td>" + fmt(m.mddValue, 3) + "</td>" +
        "<td>" + fmt(m.omcValue, 1) + "</td>" +
        '<td><span class="badge ' + esc(status) + '">' + esc(status) + "</span></td>" +
      "</tr>";
    }).join("");
  }

  function handleSaveMtr(ev) {
    ev.preventDefault();
    const reqNo = document.getElementById("mtrNo").value.trim();
    if (!reqNo) {
      showToast("Request No. is required.", true);
      return;
    }

    const mtr = {
      serialNumber: state.materialQualityReports.length + 1,
      requestNumber: reqNo,
      requestDate: todayIso(),
      materialName: document.getElementById("mtrMaterial").value,
      testMethodStandard: document.getElementById("mtrStd").value,
      relatedToFdt: document.getElementById("mtrRelated").value === "true",
      labReportNumber: document.getElementById("mtrReportNo").value.trim(),
      mddValue: parseOptionalNumber("mtrMdd"),
      omcValue: parseOptionalNumber("mtrOmc"),
      status: document.getElementById("mtrStatus").value
    };

    const existingIdx = state.materialQualityReports.findIndex(
      (m) => String(m.requestNumber || "").toLowerCase() === reqNo.toLowerCase()
    );
    if (existingIdx >= 0) {
      state.materialQualityReports[existingIdx] = Object.assign(
        {},
        state.materialQualityReports[existingIdx],
        mtr
      );
    } else {
      state.materialQualityReports.push(mtr);
    }

    document.getElementById("mtrForm").reset();
    saveState();
    renderMaterials();
    renderDashboard();
    showToast("Saved Material Request " + reqNo + ".");
  }

  function drawProctorCanvas(canvas, records, defaultThreshold) {
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    const pts = (records || []).map((r) => {
      const s0 = recordPrimarySpot(r);
      return {
        dry: s0.fieldDryDensity,
        moist: s0.moistureContentPct,
        mdd: r.mdd,
        omc: r.omc,
        threshold: r.acceptanceThreshold || defaultThreshold || 95,
        res: r.overallResult || "PENDING"
      };
    }).filter((p) => typeof p.dry === "number" && p.dry > 0 && typeof p.moist === "number" && p.moist >= 0);

    const refMdd = (pts.find((p) => p.mdd > 0) || {}).mdd ||
      ((records || []).find((r) => r.mdd > 0) || {}).mdd || 2.18;
    const refOmc = (pts.find((p) => p.omc > 0) || {}).omc ||
      ((records || []).find((r) => r.omc > 0) || {}).omc || 8.5;
    const threshold = (pts.find((p) => p.threshold > 0) || {}).threshold || defaultThreshold || 95;

    const minW = Math.max(0, refOmc - 6);
    const maxW = refOmc + 6;
    const minD = Math.max(0.5, refMdd - 0.35);
    const maxD = refMdd + 0.08;
    const padL = 58;
    const padR = 24;
    const padT = 26;
    const padB = 34;

    const xOf = (moist) => padL + ((moist - minW) / (maxW - minW)) * (w - padL - padR);
    const yOf = (dens) => h - padB - ((dens - minD) / (maxD - minD)) * (h - padT - padB);

    ctx.strokeStyle = "#E2E8F0";
    ctx.lineWidth = 1;
    for (let i = 0; i <= 4; i++) {
      const y = padT + (i / 4) * (h - padT - padB);
      ctx.beginPath();
      ctx.moveTo(padL, y);
      ctx.lineTo(w - padR, y);
      ctx.stroke();

      const labelVal = maxD - (i / 4) * (maxD - minD);
      ctx.fillStyle = "#52667A";
      ctx.font = "11px system-ui";
      ctx.fillText(labelVal.toFixed(2), 8, y + 4);
    }

    ctx.fillStyle = "#102A43";
    ctx.font = "bold 12px system-ui";
    ctx.fillText(
      "MDD " + refMdd.toFixed(3) + " g/cc @ OMC " + refOmc.toFixed(1) + "%  (" + threshold.toFixed(0) + "% spec dashed)",
      padL,
      16
    );
    ctx.fillStyle = "#52667A";
    ctx.font = "11px system-ui";
    ctx.fillText(minW.toFixed(1) + "%", padL, h - 10);
    ctx.fillText("Moisture %", w / 2 - 28, h - 10);
    ctx.fillText(maxW.toFixed(1) + "%", w - padR - 32, h - 10);

    // Proctor 100% curve
    ctx.strokeStyle = "#1D5FA7";
    ctx.lineWidth = 2.5;
    ctx.beginPath();
    for (let i = 0; i <= 32; i++) {
      const m = minW + (i / 32) * (maxW - minW);
      const d = refMdd - 0.005 * (m - refOmc) * (m - refOmc);
      if (i === 0) ctx.moveTo(xOf(m), yOf(d));
      else ctx.lineTo(xOf(m), yOf(d));
    }
    ctx.stroke();

    // Specification % curve
    const factor = threshold / 100;
    ctx.setLineDash([7, 5]);
    ctx.strokeStyle = "#146C43";
    ctx.lineWidth = 1.8;
    ctx.beginPath();
    for (let i = 0; i <= 32; i++) {
      const m = minW + (i / 32) * (maxW - minW);
      const d = (refMdd - 0.005 * (m - refOmc) * (m - refOmc)) * factor;
      if (i === 0) ctx.moveTo(xOf(m), yOf(d));
      else ctx.lineTo(xOf(m), yOf(d));
    }
    ctx.stroke();
    ctx.setLineDash([]);

    // Field points
    pts.forEach((p) => {
      const px = Math.max(padL, Math.min(w - padR, xOf(p.moist)));
      const py = Math.max(padT, Math.min(h - padB, yOf(p.dry)));
      ctx.fillStyle = p.res === "FAIL" ? "#B42318" : p.res === "PASS" ? "#146C43" : "#D97706";
      ctx.beginPath();
      ctx.arc(px, py, 5.5, 0, Math.PI * 2);
      ctx.fill();
      ctx.strokeStyle = "#FFFFFF";
      ctx.lineWidth = 1.2;
      ctx.stroke();
    });
  }

  function renderTrends() {
    const filterEl = document.getElementById("trendMaterialFilter");
    const mats = Array.from(
      new Set(state.fdtRecords.map((r) => String(r.soilType || r.layerReference || "Other").trim()).filter(Boolean))
    );
    const current = filterEl.value || "ALL";
    filterEl.innerHTML = '<option value="ALL">All Materials</option>' +
      mats.map((m) => '<option value="' + esc(m) + '">' + esc(m) + "</option>").join("");
    filterEl.value = mats.includes(current) ? current : "ALL";

    const selected = filterEl.value;
    const filtered = selected === "ALL"
      ? state.fdtRecords
      : state.fdtRecords.filter((r) => String(r.soilType || r.layerReference || "Other").trim() === selected);

    drawProctorCanvas(document.getElementById("fullProctorCanvas"), filtered, 95);

    const grid = document.getElementById("perMaterialGraphs");
    if (!grid) return;
    if (!mats.length) {
      grid.innerHTML = '<p class="muted">Add FDT records to generate separate Proctor compaction curves per material.</p>';
      return;
    }

    grid.innerHTML = mats.map((m, idx) => {
      const matRows = state.fdtRecords.filter((r) => String(r.soilType || r.layerReference || "Other").trim() === m);
      const passed = matRows.filter((r) => r.overallResult === "PASS").length;
      const failed = matRows.filter((r) => r.overallResult === "FAIL").length;
      return '<div class="card">' +
        '<div class="card-head"><h2>' + esc(m) + '</h2><span class="badge">' + matRows.length + " test(s) • " + passed + "P/" + failed + "F</span></div>" +
        '<canvas id="matCanvas_' + idx + '" width="480" height="210" class="chart-canvas"></canvas>' +
      "</div>";
    }).join("");

    mats.forEach((m, idx) => {
      const matRows = state.fdtRecords.filter((r) => String(r.soilType || r.layerReference || "Other").trim() === m);
      drawProctorCanvas(document.getElementById("matCanvas_" + idx), matRows, 95);
    });
  }

  function renderProjectForm() {
    const p = state.project;
    document.getElementById("projName").value = p.projectName || "";
    document.getElementById("projContract").value = p.contractNumber || "";
    document.getElementById("projLocation").value = p.location || "";
    document.getElementById("projEmployer").value = p.employer || "";
    document.getElementById("projConsultant").value = p.consultant || "";
    document.getElementById("projContractor").value = p.contractor || "";
    document.getElementById("projSubContractor").value = p.subContractor || "";
    document.getElementById("projTemplateFile").value = p.consultantRequestTemplateFileName || "";
    document.getElementById("projTemplateNotes").value = p.consultantRequestTemplateNotes || "";

    const logoGrid = document.getElementById("logoUploadGrid");
    if (!logoGrid) return;
    logoGrid.innerHTML = PARTY_SLOTS.map((slot) => {
      const safeLogo = safeImageDataUri(p[slot.key]);
      const preview = safeLogo
        ? '<img src="' + esc(safeLogo) + '" alt="' + esc(slot.role) + '">'
        : "No logo uploaded";
      const clearBtn = safeLogo
        ? '<button class="btn outline sm" type="button" data-clear-logo="' + esc(slot.key) + '">Remove Logo</button>'
        : "";
      return '<div class="logo-box">' +
        '<div class="party-role">' + esc(slot.role) + "</div>" +
        '<div class="logo-preview">' + preview + "</div>" +
        '<label class="btn outline sm file-trigger">Upload Logo<input type="file" accept="image/png,image/jpeg,image/webp,image/gif" data-logo-slot="' + esc(slot.key) + '"></label>' +
        clearBtn +
      "</div>";
    }).join("");

    logoGrid.querySelectorAll("[data-logo-slot]").forEach((input) => {
      input.addEventListener("change", (ev) => {
        const file = ev.target.files && ev.target.files[0];
        if (!file) return;
        if (!ALLOWED_LOGO_MIMES.includes(file.type.toLowerCase())) {
          showToast("Please upload a PNG, JPG, WEBP, or GIF logo.", true);
          return;
        }
        if (file.size > MAX_LOGO_BYTES) {
          showToast("Logo file must be 400 KB or smaller for offline browser storage.", true);
          return;
        }
        const reader = new FileReader();
        reader.onload = () => {
          const uri = safeImageDataUri(String(reader.result || ""));
          if (!uri) {
            showToast("Unsupported logo image format.", true);
            return;
          }
          state.project[input.getAttribute("data-logo-slot")] = uri;
          saveState();
          renderHeader();
          renderProjectForm();
          showToast("Updated company logo.");
        };
        reader.readAsDataURL(file);
      });
    });

    logoGrid.querySelectorAll("[data-clear-logo]").forEach((btn) => {
      btn.addEventListener("click", () => {
        state.project[btn.getAttribute("data-clear-logo")] = "";
        saveState();
        renderHeader();
        renderProjectForm();
        showToast("Logo removed (project data untouched).");
      });
    });
  }

  function handleSaveProject(ev) {
    ev.preventDefault();
    state.project.projectName = document.getElementById("projName").value.trim();
    state.project.contractNumber = document.getElementById("projContract").value.trim();
    state.project.location = document.getElementById("projLocation").value.trim();
    state.project.employer = document.getElementById("projEmployer").value.trim();
    state.project.consultant = document.getElementById("projConsultant").value.trim();
    state.project.contractor = document.getElementById("projContractor").value.trim();
    state.project.subContractor = document.getElementById("projSubContractor").value.trim();
    state.project.consultantRequestTemplateFileName = document.getElementById("projTemplateFile").value.trim();
    state.project.consultantRequestTemplateNotes = document.getElementById("projTemplateNotes").value.trim();
    saveState();
    renderHeader();
    showToast("Saved project details and 4-party header configuration.");
  }

  function exportSyncJson() {
    const payload = {
      schemaVersion: 2,
      source: "FDT_PRO_WEB_COMPANION",
      exportedAt: new Date().toISOString().slice(0, 16).replace("T", " "),
      projectId: state.project.id || "web_project_1",
      contractNumber: state.project.contractNumber || "",
      fdtRecords: state.fdtRecords,
      materialQualityReports: state.materialQualityReports
    };
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "FDTPro_Sync_" + todayIso() + ".json";
    a.click();
    URL.revokeObjectURL(url);
    showToast(
      "Exported Sync JSON (" + state.fdtRecords.length + " FDTs, " + state.materialQualityReports.length + " quality reports)."
    );
  }

  function importSyncJsonFile(file) {
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const parsed = JSON.parse(String(reader.result || "{}"));
        const merged = mergePayloads(state.fdtRecords, state.materialQualityReports, parsed);
        state.fdtRecords = merged.fdtRecords;
        state.materialQualityReports = merged.materialQualityReports;
        if (!state.project.contractNumber && parsed.contractNumber) {
          state.project.contractNumber = String(parsed.contractNumber);
        }
        if (parsed.projectId && state.project.id === "web_project_1") {
          state.project.id = String(parsed.projectId);
        }
        saveState();
        renderAll();
        showToast(
          "Merged Sync JSON: +" + merged.addedRec + " new / " + merged.updatedRec +
          " updated FDT(s), +" + merged.addedMtr + " new quality report(s). Nothing deleted."
        );
      } catch (err) {
        showToast("Invalid Sync JSON file: " + err.message, true);
      }
    };
    reader.readAsText(file);
  }

  function exportRegisterCsv() {
    const headers = [
      "Ref No.",
      "Material Serial",
      "Date",
      "Standard",
      "Material",
      "WIR No.",
      "Location",
      "Wet Density (g/cc)",
      "Moisture (%)",
      "Dry Density (g/cc)",
      "Lab MDD (g/cc)",
      "Lab OMC (%)",
      "Compaction (%)",
      "Quality Report Ref",
      "Lab Name",
      "Lab Report No.",
      "Soft Copy",
      "Original Copy",
      "Result",
      "Remarks"
    ];
    const rows = getFilteredRegisterRecords().map((r) => {
      const s0 = recordPrimarySpot(r);
      return [
        r.senderRefNumber || "",
        r.materialSerialLabel || "",
        r.testingDate || "",
        r.testMethod || "",
        r.soilType || r.layerReference || "",
        r.wirNumber || "",
        r.locationDisplay || r.roadStructure || "",
        s0.wetDensity != null ? s0.wetDensity.toFixed(3) : "",
        s0.moistureContentPct != null ? s0.moistureContentPct.toFixed(1) : "",
        s0.fieldDryDensity != null ? s0.fieldDryDensity.toFixed(3) : "",
        r.mdd != null ? r.mdd.toFixed(3) : "",
        r.omc != null ? r.omc.toFixed(1) : "",
        s0.compactionPct != null ? s0.compactionPct.toFixed(1) : "",
        r.qualityTestReportRef || "",
        r.laboratoryName || "",
        r.labReportNumber || "",
        r.softCopyStatus || "Pending",
        r.originalCopyStatus || "Pending",
        r.overallResult || "PENDING",
        r.remarks || ""
      ].map(csvCell).join(",");
    });

    const csv = [headers.map(csvCell).join(",")].concat(rows).join("\r\n");
    const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "FDT_Register_" + todayIso() + ".csv";
    a.click();
    URL.revokeObjectURL(url);
    showToast("Exported Register CSV (" + rows.length + " row(s)).");
  }

  function renderAll() {
    renderHeader();
    renderDashboard();
    renderRegister();
    renderMaterials();
    renderTrends();
    renderProjectForm();
    updateNextSerialBadge();
    updateSidebarStatus("Offline Local Storage • " + state.fdtRecords.length + " FDTs");
  }

  function wireEvents() {
    document.querySelectorAll(".nav-btn").forEach((btn) => {
      btn.addEventListener("click", () => switchTab(btn.getAttribute("data-tab")));
    });
    document.querySelectorAll("[data-goto]").forEach((btn) => {
      btn.addEventListener("click", () => switchTab(btn.getAttribute("data-goto")));
    });

    document.getElementById("printReportBtn").addEventListener("click", () => window.print());
    document.getElementById("newFdtTopBtn").addEventListener("click", () => {
      clearEntryForm();
      switchTab("entry");
    });

    document.getElementById("quickExportJsonBtn").addEventListener("click", exportSyncJson);
    document.getElementById("syncExportBtn").addEventListener("click", exportSyncJson);
    document.getElementById("exportCsvBtn").addEventListener("click", exportRegisterCsv);
    document.getElementById("syncExportCsvBtn").addEventListener("click", exportRegisterCsv);

    ["quickImportJsonInput", "syncImportInput"].forEach((id) => {
      document.getElementById(id).addEventListener("change", (ev) => {
        const file = ev.target.files && ev.target.files[0];
        importSyncJsonFile(file);
        ev.target.value = "";
      });
    });

    ["regSearch", "regStdFilter", "regResultFilter"].forEach((id) => {
      document.getElementById(id).addEventListener("input", renderRegister);
      document.getElementById(id).addEventListener("change", renderRegister);
    });

    document.getElementById("fdtEntryForm").addEventListener("submit", handleSaveFdt);
    document.getElementById("clearEntryBtn").addEventListener("click", clearEntryForm);
    document.getElementById("entryMaterial").addEventListener("change", updateNextSerialBadge);
    ["entryWet", "entryMoist", "entryMdd", "entryReqPct"].forEach((id) => {
      document.getElementById(id).addEventListener("input", updateEntryLiveCalc);
    });

    [
      "calcWetSoil", "calcSandBefore", "calcSandAfter", "calcConeMass",
      "calcSandBulk", "calcDirectVol", "calcTinWt", "calcWetTin",
      "calcDryTin", "calcDirectMoist", "calcMdd", "calcReq"
    ].forEach((id) => {
      document.getElementById(id).addEventListener("input", computeWetDensityCalc);
    });
    document.getElementById("sendCalcToEntryBtn").addEventListener("click", handleSendCalcToEntry);

    document.getElementById("mtrForm").addEventListener("submit", handleSaveMtr);
    document.getElementById("mtrOnlyFdtToggle").addEventListener("change", renderMaterials);

    document.getElementById("trendMaterialFilter").addEventListener("change", renderTrends);
    document.getElementById("projectForm").addEventListener("submit", handleSaveProject);
  }

  function registerServiceWorker() {
    if ("serviceWorker" in navigator && (location.protocol === "https:" || location.protocol === "http:")) {
      navigator.serviceWorker.register("./sw.js").catch(() => {});
    }
  }

  document.getElementById("entryDate").value = todayIso();
  wireEvents();
  computeWetDensityCalc();
  renderAll();
  registerServiceWorker();
})();
