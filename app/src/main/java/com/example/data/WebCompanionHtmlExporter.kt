package com.example.data

import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.MaterialTestingRequest
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates a self-contained, XSS-safe, responsive Web & Desktop HTML workspace
 * with 4-company logos, consultant request format notes, live Sand Cone / Moisture Tin
 * density calculator, Proctor compaction curve, and two-way JSON sync with FDT Pro Android.
 */
object WebCompanionHtmlExporter {

    fun generateHtml(
        project: FdtProject,
        records: List<FdtRecord>,
        materialRequests: List<MaterialTestingRequest>
    ): String {
        val activeRecords = records.filter { !it.archived }
        val exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val recordsJson = safeJsonForScript(GoogleDriveBackupManager.serializeRecords(activeRecords).toString())
        val mtrsJson = safeJsonForScript(GoogleDriveBackupManager.serializeMaterialRequests(materialRequests).toString())

        val projNameEsc = escapeHtml(project.projectName)
        val contractEsc = escapeHtml(project.contractNumber)
        val locationEsc = escapeHtml(project.location ?: "-")
        val templateNote = listOfNotNull(
            project.consultantRequestTemplateFileName?.takeIf { it.isNotBlank() }?.let { "Sample Form: $it" },
            project.consultantRequestTemplateNotes?.takeIf { it.isNotBlank() }
        ).joinToString(" • ")

        val partyCards = buildList {
            add(Triple("Client / Employer", project.employer ?: "-", project.resolvedEmployerLogo()))
            add(Triple("Consultant", project.consultant ?: "-", project.resolvedConsultantLogo()))
            add(Triple("Main Contractor", project.contractor ?: "-", project.resolvedContractorLogo()))
            if (!project.subContractor.isNullOrBlank() || !project.resolvedSubContractorLogo().isNullOrBlank()) {
                add(Triple("Sub-Contractor", project.subContractor ?: "-", project.resolvedSubContractorLogo()))
            }
        }.joinToString("") { (role, name, logoUri) ->
            val safeLogo = logoUri?.takeIf { it.startsWith("data:image/") }?.let {
                "<img src=\"${escapeHtml(it)}\" alt=\"${escapeHtml(role)} logo\" class=\"logo-img\"/>"
            } ?: ""
            "<div class=\"party-card\">$safeLogo<div class=\"party-role\">${escapeHtml(role)}</div><div class=\"party-name\">${escapeHtml(name)}</div></div>"
        }

        val templateBanner = if (templateNote.isNotBlank()) {
            "<div class=\"template-banner\"><b>Consultant Request Format:</b> ${escapeHtml(templateNote)}</div>"
        } else ""

        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>FDT Pro Web Companion — $projNameEsc</title>
<style>
  :root{--navy:#0D253F;--navy2:#13365A;--blue:#1D5FA7;--green:#146C43;--red:#B42318;--bg:#F4F7FA;--card:#FFFFFF;--border:#DCE5EE;--muted:#52667A}
  *{box-sizing:border-box}
  body{font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;margin:0;background:var(--bg);color:#11263C}
  header{background:var(--navy);color:#fff;padding:16px 22px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px}
  header h1{margin:0;font-size:19px}
  header .sub{font-size:12px;opacity:.82;margin-top:2px}
  .sync-bar{display:flex;gap:8px;flex-wrap:wrap;align-items:center}
  main{max-width:1240px;margin:16px auto;padding:0 16px 40px;display:grid;gap:14px}
  .parties{display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:10px}
  .party-card{background:var(--card);border:1px solid var(--border);border-radius:10px;padding:10px;text-align:center}
  .logo-img{max-height:42px;max-width:120px;object-fit:contain;margin-bottom:6px;display:block;margin-left:auto;margin-right:auto}
  .party-role{font-size:10px;font-weight:700;text-transform:uppercase;color:var(--muted);letter-spacing:.04em}
  .party-name{font-size:13px;font-weight:700;color:var(--navy);margin-top:2px}
  .template-banner{background:#EBF3FC;border:1px solid #B7D3F0;border-radius:10px;padding:9px 14px;font-size:12px;color:var(--navy)}
  section{background:var(--card);border:1px solid var(--border);border-radius:12px;padding:15px}
  section h2{margin:0 0 10px 0;font-size:15px;color:var(--navy);display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(175px,1fr));gap:9px}
  input,select,button{padding:8px 10px;border-radius:8px;border:1px solid #C5D2DF;font-size:13px;font-family:inherit}
  button{background:var(--blue);color:#fff;border:none;font-weight:600;cursor:pointer;padding:9px 13px}
  button.secondary{background:#fff;color:var(--navy);border:1px solid #C5D2DF}
  button.green{background:var(--green)}
  button:hover{filter:brightness(.95)}
  .kpi-row{display:grid;grid-template-columns:repeat(auto-fit,minmax(145px,1fr));gap:10px}
  .kpi{background:#F8FAFC;border:1px solid var(--border);border-radius:10px;padding:10px 12px}
  .kpi .lbl{font-size:11px;color:var(--muted);font-weight:600}
  .kpi .val{font-size:20px;font-weight:800;color:var(--navy);margin-top:2px}
  .table-wrap{overflow-x:auto}
  table{width:100%;border-collapse:collapse;font-size:12.5px}
  th,td{padding:7px 8px;border-bottom:1px solid #E5ECF3;text-align:left;white-space:nowrap}
  th{background:#EDF3F9;color:var(--navy);font-weight:700}
  .badge{padding:2px 7px;border-radius:6px;font-weight:700;font-size:11px;background:#E1F3EA;color:var(--green)}
  .badge.FAIL{background:#FCE8E8;color:var(--red)}
  .badge.PENDING{background:#FEF3C7;color:#92400E}
  .chip{padding:5px 10px;border-radius:999px;border:1px solid #C5D2DF;background:#fff;color:var(--navy);font-size:12px;font-weight:600;cursor:pointer}
  .chip.active{background:var(--navy);color:#fff;border-color:var(--navy)}
  .status-msg{font-size:12px;color:var(--green);font-weight:600;min-height:16px}
  .file-label{display:inline-flex;align-items:center;gap:6px;background:rgba(255,255,255,.14);border:1px solid rgba(255,255,255,.35);color:#fff;padding:8px 12px;border-radius:8px;font-size:13px;font-weight:600;cursor:pointer}
  .file-label input{display:none}
  @media print{.sync-bar,.no-print,#entrySection,#calcSection,#mtrFormBox{display:none!important}body{background:#fff}section{border:1px solid #999;break-inside:avoid}}
</style>
</head>
<body>
<header>
  <div>
    <h1>FDT Pro — Web &amp; Desktop QA/QC Companion</h1>
    <div class="sub">$projNameEsc &bull; Contract: $contractEsc &bull; Site: $locationEsc &bull; Exported: $exportedAt</div>
  </div>
  <div class="sync-bar">
    <button class="secondary" id="printPdfBtn" type="button">Print / PDF</button>
    <label class="file-label">Import Sync JSON<input id="importJsonInput" type="file" accept=".json,application/json"/></label>
    <button class="green" id="exportJsonBtn" type="button">Export Sync JSON</button>
  </div>
</header>
<main>
  <div class="parties">$partyCards</div>
  $templateBanner
  <div id="syncStatus" class="status-msg">Two-way JSON sync ready. Any FDT records added or updated here can be exported back into the Android app non-destructively.</div>

  <section>
    <div class="kpi-row" id="kpiRow"></div>
  </section>

  <section id="calcSection">
    <h2>Auto Wet &amp; Dry Density Calculator (Sand Cone / Moisture Tin)</h2>
    <div class="grid">
      <input id="wetSoil" type="number" step="0.1" placeholder="Wet Soil Mass (g)">
      <input id="holeVol" type="number" step="0.1" placeholder="Hole Volume (cc)">
      <input id="moistPct" type="number" step="0.1" placeholder="Moisture Content (%)">
      <input id="mddVal" type="number" step="0.001" placeholder="Lab MDD (g/cc)">
      <input id="reqPct" type="number" step="0.1" value="95.0" placeholder="Required Comp. (%)">
    </div>
    <p id="calcOut" style="font-weight:700;margin:10px 0 0;color:var(--navy)">Enter weights to auto-compute Wet Density, Dry Density &amp; Compaction %</p>
  </section>

  <section id="entrySection">
    <h2>Add FDT Record (Desktop Entry &rarr; Sync to Android)</h2>
    <div class="grid">
      <input id="newRef" placeholder="FDT Ref No. (e.g. FDT-105)">
      <input id="newDate" type="date">
      <select id="newStd"><option value="ASTM D1556">ASTM D1556 (Sand Cone)</option><option value="BS EN 1377-9">BS EN 1377-9</option></select>
      <input id="newMat" placeholder="Material / Layer (e.g. Subbase)">
      <input id="newLoc" placeholder="Location / Chainage">
      <input id="newWet" type="number" step="0.001" placeholder="Wet Density (g/cc)">
      <input id="newMoist" type="number" step="0.1" placeholder="Moisture (%)">
      <input id="newMdd" type="number" step="0.001" placeholder="Lab MDD (g/cc)">
      <input id="newOmc" type="number" step="0.1" placeholder="Lab OMC (%)">
      <input id="newQRef" placeholder="Quality Report Ref">
    </div>
    <div style="margin-top:10px;display:flex;gap:8px;flex-wrap:wrap">
      <button id="addRecordBtn" type="button">Add / Update Record</button>
      <button id="resetLocalBtn" class="secondary" type="button">Reset Browser Drafts</button>
    </div>
  </section>

  <section>
    <h2>
      <span>FDT Register (<span id="fdtCount">0</span>)</span>
      <span class="no-print" style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">
        <input id="searchInput" placeholder="Search ref, material, location..." style="min-width:210px;font-weight:400">
        <button id="exportCsvBtn" class="secondary" type="button">Export CSV</button>
      </span>
    </h2>
    <div id="matChips" style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:10px"></div>
    <div class="table-wrap">
      <table>
        <thead><tr><th>Ref</th><th>Date</th><th>Std</th><th>Material / Layer</th><th>Location</th><th>Wet (g/cc)</th><th>Moist%</th><th>Dry (g/cc)</th><th>MDD</th><th>Comp%</th><th>Quality Rpt</th><th>Result</th></tr></thead>
        <tbody id="regBody"></tbody>
      </table>
    </div>
  </section>

  <section>
    <h2>Proctor Compaction Curve &amp; Field Test Points</h2>
    <canvas id="curveCanvas" width="960" height="270" style="width:100%;max-height:270px;background:#FAFBFD;border:1px solid var(--border);border-radius:8px"></canvas>
  </section>

  <section>
    <h2>Material Quality Reports Register (<span id="mtrCount">0</span>)</h2>
    <div id="mtrFormBox" style="margin-bottom:12px">
      <div class="grid">
        <input id="newMtrNo" placeholder="Request No. (e.g. MTR-005)">
        <input id="newMtrMat" placeholder="Material Name (e.g. Subbase)">
        <select id="newMtrStd"><option value="ASTM">ASTM</option><option value="BS_EN">BS EN</option></select>
        <input id="newMtrRpt" placeholder="Lab Report No.">
        <input id="newMtrMdd" type="number" step="0.001" placeholder="MDD (g/cc)">
        <input id="newMtrOmc" type="number" step="0.1" placeholder="OMC (%)">
        <select id="newMtrStatus"><option value="REQUESTED">Requested</option><option value="IN_LAB">In Lab</option><option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option></select>
      </div>
      <div style="margin-top:8px"><button id="addMtrBtn" type="button">Add / Update Material Request</button></div>
    </div>
    <div class="table-wrap">
      <table>
        <thead><tr><th>Request No.</th><th>Material</th><th>Standard</th><th>Lab Report No.</th><th>MDD</th><th>OMC</th><th>Status</th></tr></thead>
        <tbody id="mtrBody"></tbody>
      </table>
    </div>
  </section>
</main>
<script>
(function(){
  const STORAGE_KEY = "fdt_pro_portal_" + ${safeJsonForScript(org.json.JSONObject.quote(project.id.ifBlank { project.contractNumber }))};
  const SEED_RECORDS = $recordsJson;
  const SEED_MTRS = $mtrsJson;
  let state = { fdtRecords: SEED_RECORDS, materialQualityReports: SEED_MTRS };
  let activeMaterial = "ALL";
  try {
    const saved = localStorage.getItem(STORAGE_KEY);
    if (saved) {
      const parsed = JSON.parse(saved);
      if (Array.isArray(parsed.fdtRecords)) {
        state = mergePayloads(state, parsed).merged;
      }
    }
  } catch (e) {}

  function esc(v){
    return String(v == null ? "" : v).replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&#39;");
  }
  function csvCell(v){
    let s = String(v == null ? "" : v);
    if (/^[=+\-@\t\r]/.test(s)) s = "'" + s;
    if (/[",\r\n]/.test(s)) s = '"' + s.replace(/"/g, '""') + '"';
    return s;
  }
  function saveState(){
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); } catch (e) {}
  }
  function setStatus(msg){
    const el = document.getElementById("syncStatus");
    if (el) el.textContent = msg;
  }
  function mergePayloads(base, incoming){
    const recMap = new Map();
    let addedRec = 0, addedMtr = 0;
    (base.fdtRecords || []).forEach(r => { if (r.senderRefNumber) recMap.set(r.senderRefNumber.toLowerCase(), r); });
    (incoming.fdtRecords || incoming.records || []).forEach(r => {
      if (!r || !r.senderRefNumber) return;
      const k = r.senderRefNumber.toLowerCase();
      if (!recMap.has(k)) addedRec++;
      recMap.set(k, r);
    });
    const mtrMap = new Map();
    (base.materialQualityReports || []).forEach(m => { if (m.requestNumber) mtrMap.set(m.requestNumber.toLowerCase(), m); });
    (incoming.materialQualityReports || incoming.materialRequests || []).forEach(m => {
      if (!m || !m.requestNumber) return;
      const k = m.requestNumber.toLowerCase();
      if (!mtrMap.has(k)) addedMtr++;
      mtrMap.set(k, m);
    });
    return {
      merged: { fdtRecords: Array.from(recMap.values()), materialQualityReports: Array.from(mtrMap.values()) },
      addedRec, addedMtr
    };
  }
  function fmt(n, d){ return (typeof n === "number" && isFinite(n) && n > 0) ? n.toFixed(d) : "-"; }

  function calcDensity(){
    const w = parseFloat(document.getElementById("wetSoil").value);
    const v = parseFloat(document.getElementById("holeVol").value);
    const m = parseFloat(document.getElementById("moistPct").value);
    const mdd = parseFloat(document.getElementById("mddVal").value);
    const req = parseFloat(document.getElementById("reqPct").value) || 95;
    const out = document.getElementById("calcOut");
    if (w > 0 && v > 0) {
      const wet = w / v;
      const dry = isNaN(m) ? null : wet / (1 + m / 100);
      const comp = (dry && mdd > 0) ? (dry / mdd) * 100 : null;
      const status = comp == null ? "" : (comp >= req ? " — PASS" : " — FAIL");
      out.textContent = "Wet Density: " + wet.toFixed(3) + " g/cc" +
        (dry != null ? "  •  Dry Density: " + dry.toFixed(3) + " g/cc" : "") +
        (comp != null ? "  •  Compaction: " + comp.toFixed(1) + "%" + status : "");
    }
  }
  ["wetSoil","holeVol","moistPct","mddVal","reqPct"].forEach(id => {
    document.getElementById(id).addEventListener("input", calcDensity);
  });

  function render(){
    const q = (document.getElementById("searchInput").value || "").trim().toLowerCase();
    const all = state.fdtRecords || [];
    const mats = Array.from(new Set(all.map(r => (r.soilType || r.layerReference || "General").trim()).filter(Boolean)));
    const chipsEl = document.getElementById("matChips");
    chipsEl.innerHTML = "";
    ["ALL"].concat(mats).forEach(m => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "chip" + (activeMaterial === m ? " active" : "");
      btn.textContent = m === "ALL" ? "All Materials (" + all.length + ")" : m;
      btn.onclick = () => { activeMaterial = m; render(); };
      chipsEl.appendChild(btn);
    });

    const filtered = all.filter(r => {
      const mat = (r.soilType || r.layerReference || "General").trim();
      const mOk = activeMaterial === "ALL" || mat === activeMaterial;
      const qOk = !q || [r.senderRefNumber, mat, r.locationDisplay, r.roadStructure, r.qualityTestReportRef, r.labReportNumber].join(" ").toLowerCase().includes(q);
      return mOk && qOk;
    });

    const passCount = filtered.filter(r => r.overallResult === "PASS").length;
    const failCount = filtered.filter(r => r.overallResult === "FAIL").length;
    const pendCount = filtered.length - passCount - failCount;
    const passPct = (passCount + failCount) > 0 ? ((passCount * 100) / (passCount + failCount)).toFixed(1) + "%" : "-";
    document.getElementById("kpiRow").innerHTML =
      '<div class="kpi"><div class="lbl">FDT Records</div><div class="val">' + filtered.length + '</div></div>' +
      '<div class="kpi"><div class="lbl">PASS</div><div class="val" style="color:var(--green)">' + passCount + '</div></div>' +
      '<div class="kpi"><div class="lbl">FAIL</div><div class="val" style="color:var(--red)">' + failCount + '</div></div>' +
      '<div class="kpi"><div class="lbl">Pending</div><div class="val">' + pendCount + '</div></div>' +
      '<div class="kpi"><div class="lbl">Pass Rate</div><div class="val">' + passPct + '</div></div>';

    document.getElementById("fdtCount").textContent = filtered.length;
    document.getElementById("regBody").innerHTML = filtered.map(r => {
      const s0 = (r.spots && r.spots[0]) || {};
      const res = r.overallResult || "PENDING";
      return "<tr><td><b>" + esc(r.senderRefNumber) + "</b></td><td>" + esc(r.testingDate) + "</td><td>" + esc(r.testMethod || "-") +
        "</td><td>" + esc(r.soilType || r.layerReference || "-") + "</td><td>" + esc(r.locationDisplay || r.roadStructure || "-") +
        "</td><td>" + fmt(s0.wetDensity, 3) + "</td><td>" + fmt(s0.moistureContentPct, 1) +
        "</td><td>" + fmt(s0.fieldDryDensity, 3) + "</td><td>" + fmt(r.mdd, 3) +
        "</td><td>" + (s0.compactionPct ? s0.compactionPct.toFixed(1) + "%" : "-") +
        "</td><td>" + esc(r.qualityTestReportRef || "-") +
        "</td><td><span class='badge " + esc(res) + "'>" + esc(res) + "</span></td></tr>";
    }).join("");

    const mtrs = state.materialQualityReports || [];
    document.getElementById("mtrCount").textContent = mtrs.length;
    document.getElementById("mtrBody").innerHTML = mtrs.map(m =>
      "<tr><td><b>" + esc(m.requestNumber) + "</b></td><td>" + esc(m.materialName) + "</td><td>" + esc(m.testMethodStandard || "-") +
      "</td><td>" + esc(m.labReportNumber || "-") + "</td><td>" + fmt(m.mddValue, 3) + "</td><td>" + fmt(m.omcValue, 1) +
      "</td><td>" + esc(m.status) + "</td></tr>"
    ).join("");

    drawProctor(filtered);
  }

  function drawProctor(rows){
    const c = document.getElementById("curveCanvas");
    const ctx = c.getContext("2d");
    ctx.clearRect(0, 0, c.width, c.height);
    const pts = rows.map(r => {
      const s0 = (r.spots && r.spots[0]) || {};
      return { dry: s0.fieldDryDensity, moist: s0.moistureContentPct, mdd: r.mdd, omc: r.omc, res: r.overallResult };
    }).filter(p => p.dry > 0 && p.moist > 0);
    const refMdd = (pts.find(p => p.mdd > 0) || {}).mdd || 2.18;
    const refOmc = (pts.find(p => p.omc > 0) || {}).omc || 9.0;
    const minW = Math.max(0, refOmc - 6), maxW = refOmc + 6;
    const minD = Math.max(0.5, refMdd - 0.35), maxD = refMdd + 0.08;
    const padL = 56, padR = 24, padT = 22, padB = 34;
    const xOf = w => padL + ((w - minW) / (maxW - minW)) * (c.width - padL - padR);
    const yOf = d => c.height - padB - ((d - minD) / (maxD - minD)) * (c.height - padT - padB);

    ctx.strokeStyle = "#E2E8F0"; ctx.lineWidth = 1;
    for (let i = 0; i <= 4; i++) {
      const y = padT + (i / 4) * (c.height - padT - padB);
      ctx.beginPath(); ctx.moveTo(padL, y); ctx.lineTo(c.width - padR, y); ctx.stroke();
    }
    ctx.fillStyle = "#52667A"; ctx.font = "11px system-ui";
    ctx.fillText("MDD " + refMdd.toFixed(3) + " g/cc @ OMC " + refOmc.toFixed(1) + "%", padL, 14);
    ctx.fillText(minW.toFixed(1) + "%", padL, c.height - 10);
    ctx.fillText(maxW.toFixed(1) + "%", c.width - padR - 32, c.height - 10);

    ctx.strokeStyle = "#1D5FA7"; ctx.lineWidth = 2.5; ctx.beginPath();
    for (let i = 0; i <= 28; i++) {
      const w = minW + (i / 28) * (maxW - minW);
      const d = refMdd - 0.005 * (w - refOmc) * (w - refOmc);
      if (i === 0) ctx.moveTo(xOf(w), yOf(d)); else ctx.lineTo(xOf(w), yOf(d));
    }
    ctx.stroke();

    ctx.setLineDash([7, 5]); ctx.strokeStyle = "#146C43"; ctx.lineWidth = 1.8; ctx.beginPath();
    for (let i = 0; i <= 28; i++) {
      const w = minW + (i / 28) * (maxW - minW);
      const d = (refMdd - 0.005 * (w - refOmc) * (w - refOmc)) * 0.95;
      if (i === 0) ctx.moveTo(xOf(w), yOf(d)); else ctx.lineTo(xOf(w), yOf(d));
    }
    ctx.stroke(); ctx.setLineDash([]);

    pts.forEach(p => {
      const px = Math.max(padL, Math.min(c.width - padR, xOf(p.moist)));
      const py = Math.max(padT, Math.min(c.height - padB, yOf(p.dry)));
      ctx.fillStyle = p.res === "FAIL" ? "#B42318" : (p.res === "PASS" ? "#146C43" : "#D97706");
      ctx.beginPath(); ctx.arc(px, py, 5.5, 0, Math.PI * 2); ctx.fill();
    });
  }

  document.getElementById("searchInput").addEventListener("input", render);
  document.getElementById("newDate").value = new Date().toISOString().slice(0, 10);

  document.getElementById("addRecordBtn").addEventListener("click", () => {
    const ref = document.getElementById("newRef").value.trim();
    if (!ref) { setStatus("Enter an FDT Reference No. before adding."); return; }
    const wet = parseFloat(document.getElementById("newWet").value);
    const moist = parseFloat(document.getElementById("newMoist").value);
    const mdd = parseFloat(document.getElementById("newMdd").value);
    const omc = parseFloat(document.getElementById("newOmc").value);
    const dry = (wet > 0 && !isNaN(moist)) ? wet / (1 + moist / 100) : null;
    const comp = (dry && mdd > 0) ? (dry / mdd) * 100 : null;
    const res = comp == null ? "PENDING" : (comp >= 95 ? "PASS" : "FAIL");
    const rec = {
      serialNumber: (state.fdtRecords.length + 1),
      senderRefNumber: ref,
      testingDate: document.getElementById("newDate").value || new Date().toISOString().slice(0, 10),
      testMethod: document.getElementById("newStd").value,
      soilType: document.getElementById("newMat").value.trim() || "Embankment",
      layerReference: document.getElementById("newMat").value.trim() || "Embankment",
      locationDisplay: document.getElementById("newLoc").value.trim(),
      qualityTestReportRef: document.getElementById("newQRef").value.trim(),
      mdd: mdd > 0 ? mdd : null,
      omc: omc > 0 ? omc : null,
      overallResult: res,
      spots: [{
        spotId: "web_1",
        spotChainage: document.getElementById("newLoc").value.trim(),
        spotPosition: "CL",
        wetDensity: wet > 0 ? wet : null,
        moistureContentPct: !isNaN(moist) ? moist : null,
        fieldDryDensity: dry,
        compactionPct: comp,
        result: res
      }]
    };
    const merged = mergePayloads(state, { fdtRecords: [rec] });
    state = merged.merged;
    saveState();
    render();
    setStatus("Saved " + ref + " locally. Click 'Export Sync JSON' to sync back into FDT Pro Android.");
  });

  document.getElementById("exportJsonBtn").addEventListener("click", () => {
    const payload = {
      schemaVersion: 2,
      source: "FDT_PRO_WEB_COMPANION",
      exportedAt: new Date().toISOString().slice(0, 16).replace("T", " "),
      projectId: ${safeJsonForScript(org.json.JSONObject.quote(project.id))},
      contractNumber: ${safeJsonForScript(org.json.JSONObject.quote(project.contractNumber))},
      fdtRecords: state.fdtRecords,
      materialQualityReports: state.materialQualityReports
    };
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = "FDTPro_Sync_" + new Date().toISOString().slice(0, 10) + ".json";
    a.click();
    URL.revokeObjectURL(a.href);
    setStatus("Exported FDTPro_Sync JSON (" + state.fdtRecords.length + " FDTs, " + state.materialQualityReports.length + " quality reports). Import it in FDT Pro Android.");
  });

  document.getElementById("importJsonInput").addEventListener("change", (ev) => {
    const file = ev.target.files && ev.target.files[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const parsed = JSON.parse(String(reader.result));
        const res = mergePayloads(state, parsed);
        state = res.merged;
        saveState();
        render();
        setStatus("Merged sync JSON: +" + res.addedRec + " new FDT(s), +" + res.addedMtr + " quality report(s). No existing records deleted.");
      } catch (err) {
        setStatus("Invalid sync JSON file: " + err.message);
      }
    };
    reader.readAsText(file);
  });

  document.getElementById("resetLocalBtn").addEventListener("click", () => {
    localStorage.removeItem(STORAGE_KEY);
    state = { fdtRecords: SEED_RECORDS, materialQualityReports: SEED_MTRS };
    render();
    setStatus("Reset browser draft cache to original exported snapshot.");
  });

  document.getElementById("printPdfBtn").addEventListener("click", () => window.print());

  document.getElementById("exportCsvBtn").addEventListener("click", () => {
    const headers = ["Ref","Date","Standard","Material","Location","Wet (g/cc)","Moisture %","Dry (g/cc)","MDD","OMC %","Compaction %","Quality Report Ref","Result"];
    const rows = (state.fdtRecords || []).map(r => {
      const s0 = (r.spots && r.spots[0]) || {};
      return [
        r.senderRefNumber || "", r.testingDate || "", r.testMethod || "",
        r.soilType || r.layerReference || "", r.locationDisplay || r.roadStructure || "",
        s0.wetDensity != null ? Number(s0.wetDensity).toFixed(3) : "",
        s0.moistureContentPct != null ? Number(s0.moistureContentPct).toFixed(1) : "",
        s0.fieldDryDensity != null ? Number(s0.fieldDryDensity).toFixed(3) : "",
        r.mdd != null ? Number(r.mdd).toFixed(3) : "",
        r.omc != null ? Number(r.omc).toFixed(1) : "",
        s0.compactionPct != null ? Number(s0.compactionPct).toFixed(1) : "",
        r.qualityTestReportRef || "", r.overallResult || "PENDING"
      ].map(csvCell).join(",");
    });
    const csv = [headers.map(csvCell).join(",")].concat(rows).join("\r\n");
    const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = "FDT_Register_" + new Date().toISOString().slice(0, 10) + ".csv";
    a.click();
    URL.revokeObjectURL(a.href);
    setStatus("Exported FDT Register CSV (" + rows.length + " row(s)).");
  });

  document.getElementById("addMtrBtn").addEventListener("click", () => {
    const reqNo = document.getElementById("newMtrNo").value.trim();
    if (!reqNo) { setStatus("Enter a Material Request No. before adding."); return; }
    const mdd = parseFloat(document.getElementById("newMtrMdd").value);
    const omc = parseFloat(document.getElementById("newMtrOmc").value);
    const mtr = {
      serialNumber: (state.materialQualityReports.length + 1),
      requestNumber: reqNo,
      requestDate: new Date().toISOString().slice(0, 10),
      materialName: document.getElementById("newMtrMat").value.trim() || "Embankment",
      testMethodStandard: document.getElementById("newMtrStd").value,
      relatedToFdt: true,
      labReportNumber: document.getElementById("newMtrRpt").value.trim(),
      mddValue: mdd > 0 ? mdd : null,
      omcValue: !isNaN(omc) ? omc : null,
      status: document.getElementById("newMtrStatus").value
    };
    const merged = mergePayloads(state, { materialQualityReports: [mtr] });
    state = merged.merged;
    saveState();
    render();
    setStatus("Saved material request " + reqNo + " locally. Click 'Export Sync JSON' to sync to Android.");
  });

  render();
})();
</script>
</body>
</html>
        """.trimIndent()
    }

    fun writeToFile(
        outputFile: File,
        project: FdtProject,
        records: List<FdtRecord>,
        materialRequests: List<MaterialTestingRequest>
    ): File {
        outputFile.parentFile?.mkdirs()
        outputFile.writeText(generateHtml(project, records, materialRequests), Charsets.UTF_8)
        return outputFile
    }

    internal fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    internal fun safeJsonForScript(json: String): String = json
        .replace("</", "<\\/")
        .replace("\u2028", "\\u2028")
        .replace("\u2029", "\\u2029")
}
