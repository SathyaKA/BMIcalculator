package com.smartbmi.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Serves minimal browser DOM/UI glue scripts directly from Java so all application
 * source code is maintained in Java classes without standalone custom .js files.
 */
public final class FrontendScriptHandler implements HttpHandler {

    private static String resolveScript(String path) {
        if (path == null) {
            return null;
        }
        return switch (path) {
            case "/js/theme.js" -> THEME_SCRIPT;
            case "/js/storage.js" -> STORAGE_SCRIPT;
            case "/js/gauge.js" -> GAUGE_SCRIPT;
            case "/js/pdf-report.js" -> PDF_SCRIPT;
            case "/js/calculator.js" -> CALCULATOR_SCRIPT;
            case "/js/history.js" -> HISTORY_SCRIPT;
            default -> null;
        };
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String script = resolveScript(path);
        if (script == null) {
            sendText(exchange, 404, "Script not found");
            return;
        }

        byte[] bytes = script.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/javascript; charset=utf-8");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        if ("HEAD".equalsIgnoreCase(method)) {
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
            return;
        }
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static void sendText(HttpExchange exchange, int status, String message) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static final String THEME_SCRIPT = """
            (function () {
              const THEME_KEY = 'smartbmi_theme';
              const THEMES = {
                PREMIUM: 'fitness-premium',
                LIGHT: 'light'
              };

              function getCurrentTheme() {
                return document.documentElement.getAttribute('data-theme') === THEMES.LIGHT
                  ? THEMES.LIGHT
                  : THEMES.PREMIUM;
              }

              function applyTheme(theme) {
                const normalized = theme === THEMES.LIGHT ? THEMES.LIGHT : THEMES.PREMIUM;
                document.documentElement.setAttribute('data-theme', normalized);
                localStorage.setItem(THEME_KEY, normalized);

                const iconEl = document.getElementById('theme-toggle-icon');
                const labelEl = document.getElementById('theme-toggle-label');
                const btnEl = document.getElementById('theme-toggle-btn');

                if (normalized === THEMES.LIGHT) {
                  if (iconEl) iconEl.textContent = '🌙';
                  if (labelEl) labelEl.textContent = 'Fitness Premium';
                  if (btnEl) btnEl.setAttribute('aria-label', 'Switch to Fitness Premium theme');
                } else {
                  if (iconEl) iconEl.textContent = '☀️';
                  if (labelEl) labelEl.textContent = 'Light Mode';
                  if (btnEl) btnEl.setAttribute('aria-label', 'Switch to Light Mode theme');
                }

                window.dispatchEvent(new CustomEvent('smartbmi:themechange', { detail: { theme: normalized } }));
              }

              function initThemeSwitcher() {
                const saved = localStorage.getItem(THEME_KEY);
                applyTheme(saved === THEMES.LIGHT ? THEMES.LIGHT : THEMES.PREMIUM);

                const toggleBtn = document.getElementById('theme-toggle-btn');
                if (toggleBtn) {
                  toggleBtn.addEventListener('click', () => {
                    const next = getCurrentTheme() === THEMES.LIGHT ? THEMES.PREMIUM : THEMES.LIGHT;
                    applyTheme(next);
                  });
                }
              }

              function initMobileNav() {
                const menuBtn = document.getElementById('nav-menu-btn');
                const nav = document.getElementById('primary-nav');
                if (!menuBtn || !nav) return;

                menuBtn.addEventListener('click', () => {
                  const isOpen = nav.classList.toggle('is-open');
                  menuBtn.setAttribute('aria-expanded', String(isOpen));
                });

                document.addEventListener('keydown', (event) => {
                  if (event.key === 'Escape' && nav.classList.contains('is-open')) {
                    nav.classList.remove('is-open');
                    menuBtn.setAttribute('aria-expanded', 'false');
                    menuBtn.focus();
                  }
                });
              }

              let toastTimer = null;
              function showToast(message) {
                const toast = document.getElementById('toast');
                if (!toast) return;
                toast.textContent = message;
                toast.classList.add('is-visible');
                clearTimeout(toastTimer);
                toastTimer = setTimeout(() => {
                  toast.classList.remove('is-visible');
                }, 3200);
              }

              window.SmartBmiUI = {
                getCurrentTheme,
                applyTheme,
                showToast
              };

              document.addEventListener('DOMContentLoaded', () => {
                initThemeSwitcher();
                initMobileNav();
              });
            })();
            """;

    private static final String STORAGE_SCRIPT = """
            (function () {
              const STORAGE_KEY = 'smartbmi_history_v1';

              function readAll() {
                try {
                  const raw = localStorage.getItem(STORAGE_KEY);
                  if (!raw) return [];
                  const parsed = JSON.parse(raw);
                  return Array.isArray(parsed) ? parsed : [];
                } catch (err) {
                  return [];
                }
              }

              function writeAll(records) {
                localStorage.setItem(STORAGE_KEY, JSON.stringify(records));
              }

              function buildSignature(record) {
                return [
                  record.ageYears,
                  record.ageMonths,
                  record.sex,
                  Number(record.normalizedWeightKg).toFixed(2),
                  Number(record.normalizedHeightM).toFixed(4),
                  Number(record.bmi).toFixed(1),
                  record.categoryCode
                ].join('|');
              }

              function isSameDay(a, b) {
                return String(a || '').slice(0, 10) === String(b || '').slice(0, 10);
              }

              function saveRecord(record) {
                const records = readAll();
                const signature = buildSignature(record);
                const duplicate = records.some((item) => item.signature === signature && isSameDay(item.recordedDate, record.recordedDate));
                if (duplicate) {
                  return { saved: false, reason: 'duplicate' };
                }

                const id = typeof crypto !== 'undefined' && crypto.randomUUID
                  ? crypto.randomUUID()
                  : 'rec_' + Date.now() + '_' + Math.random().toString(16).slice(2, 8);

                const entry = {
                  ...record,
                  id,
                  signature,
                  savedAt: new Date().toISOString()
                };
                records.unshift(entry);
                writeAll(records);
                return { saved: true, record: entry };
              }

              function updateRecord(id, updatedFields) {
                const records = readAll();
                const index = records.findIndex((r) => r.id === id);
                if (index === -1) return null;
                const merged = { ...records[index], ...updatedFields };
                merged.signature = buildSignature(merged);
                records[index] = merged;
                writeAll(records);
                return merged;
              }

              function deleteRecord(id) {
                const records = readAll().filter((r) => r.id !== id);
                writeAll(records);
                return records;
              }

              function clearHistory() {
                localStorage.removeItem(STORAGE_KEY);
              }

              window.SmartBmiStorage = {
                getRecords: readAll,
                saveRecord,
                updateRecord,
                deleteRecord,
                clearHistory
              };
            })();
            """;

    private static final String GAUGE_SCRIPT = """
            (function () {
              const CX = 180;
              const CY = 170;
              const RADIUS = 130;
              const STROKE_WIDTH = 24;

              const ADULT_BANDS = [
                { label: 'Underweight', min: 12, max: 18.5, color: '#38bdf8' },
                { label: 'Normal', min: 18.5, max: 25.0, color: '#a3e635' },
                { label: 'Overweight', min: 25.0, max: 30.0, color: '#fb923c' },
                { label: 'Obesity', min: 30.0, max: 40.0, color: '#f87171' }
              ];

              const WHO_5_19_BANDS = [
                { label: 'Severe Thinness', min: -4, max: -3, color: '#0ea5e9' },
                { label: 'Thinness', min: -3, max: -2, color: '#38bdf8' },
                { label: 'Normal', min: -2, max: 1, color: '#a3e635' },
                { label: 'Overweight', min: 1, max: 2, color: '#fb923c' },
                { label: 'Obesity', min: 2, max: 4, color: '#f87171' }
              ];

              const WHO_0_5_BANDS = [
                { label: 'Severe Thinness', min: -4, max: -3, color: '#0ea5e9' },
                { label: 'Thinness', min: -3, max: -2, color: '#38bdf8' },
                { label: 'Normal', min: -2, max: 1, color: '#a3e635' },
                { label: 'Risk Overweight', min: 1, max: 2, color: '#facc15' },
                { label: 'Overweight', min: 2, max: 3, color: '#fb923c' },
                { label: 'Obesity', min: 3, max: 4, color: '#f87171' }
              ];

              function polarToCartesian(cx, cy, radius, angleDegFromLeft) {
                const rad = ((180 - angleDegFromLeft) * Math.PI) / 180;
                return {
                  x: cx + radius * Math.cos(rad),
                  y: cy - radius * Math.sin(rad)
                };
              }

              function describeArc(cx, cy, radius, startDeg, endDeg) {
                const start = polarToCartesian(cx, cy, radius, startDeg);
                const end = polarToCartesian(cx, cy, radius, endDeg);
                const largeArcFlag = endDeg - startDeg <= 180 ? '0' : '1';
                return `M ${start.x.toFixed(2)} ${start.y.toFixed(2)} A ${radius} ${radius} 0 ${largeArcFlag} 1 ${end.x.toFixed(2)} ${end.y.toFixed(2)}`;
              }

              function mapValueToAngle(val, min, max) {
                const clamped = Math.max(min, Math.min(max, val));
                return ((clamped - min) / (max - min)) * 180;
              }

              function renderGauge(result) {
                const segmentsGroup = document.getElementById('gauge-segments');
                const ticksGroup = document.getElementById('gauge-ticks');
                const needleGroup = document.getElementById('gauge-needle');
                const legendEl = document.getElementById('gauge-legend');
                const descEl = document.getElementById('gauge-a11y-desc');
                if (!segmentsGroup || !ticksGroup || !needleGroup) return;

                let bands = ADULT_BANDS;
                let minVal = 12;
                let maxVal = 40;
                let ticks = [12, 18.5, 25, 30, 35, 40];
                let neutralMode = false;

                if (result && result.ageGroup === 'CHILD_0_TO_5' && result.whoDataAvailable) {
                  bands = WHO_0_5_BANDS;
                  minVal = -4;
                  maxVal = 4;
                  ticks = [-3, -2, 0, 1, 2, 3];
                } else if (result && result.ageGroup === 'CHILD_5_TO_19' && result.whoDataAvailable) {
                  bands = WHO_5_19_BANDS;
                  minVal = -4;
                  maxVal = 4;
                  ticks = [-3, -2, 0, 1, 2];
                } else if (result && result.ageGroup === 'ADOLESCENT_19_GAP') {
                  neutralMode = true;
                }

                segmentsGroup.innerHTML = '';
                ticksGroup.innerHTML = '';

                if (neutralMode) {
                  const trackPath = document.createElementNS('http://www.w3.org/2000/svg', 'path');
                  trackPath.setAttribute('d', describeArc(CX, CY, RADIUS, 0, 180));
                  trackPath.setAttribute('fill', 'none');
                  trackPath.setAttribute('stroke', 'var(--gauge-track)');
                  trackPath.setAttribute('stroke-width', String(STROKE_WIDTH));
                  trackPath.setAttribute('stroke-linecap', 'round');
                  segmentsGroup.appendChild(trackPath);

                  needleGroup.style.opacity = '0.3';
                  needleGroup.style.transform = 'rotate(0deg)';
                  if (legendEl) {
                    legendEl.innerHTML = '<span>WHO 2007 tables end at 19y 0m (228 mo); adult thresholds begin at 20y.</span>';
                  }
                  if (descEl) {
                    descEl.textContent = 'BMI calculated, but no WHO or adult classification is applied between 19y 1m and 19y 11m.';
                  }
                  return;
                }

                needleGroup.style.opacity = '1';

                bands.forEach((band) => {
                  const startDeg = mapValueToAngle(band.min, minVal, maxVal);
                  const endDeg = mapValueToAngle(band.max, minVal, maxVal);
                  const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
                  path.setAttribute('d', describeArc(CX, CY, RADIUS, startDeg, endDeg));
                  path.setAttribute('fill', 'none');
                  path.setAttribute('stroke', band.color);
                  path.setAttribute('stroke-width', String(STROKE_WIDTH));
                  segmentsGroup.appendChild(path);
                });

                ticks.forEach((tickVal) => {
                  const deg = mapValueToAngle(tickVal, minVal, maxVal);
                  const inner = polarToCartesian(CX, CY, RADIUS - STROKE_WIDTH / 2 - 4, deg);
                  const outer = polarToCartesian(CX, CY, RADIUS + STROKE_WIDTH / 2 + 2, deg);
                  const labelPos = polarToCartesian(CX, CY, RADIUS + STROKE_WIDTH / 2 + 16, deg);

                  const line = document.createElementNS('http://www.w3.org/2000/svg', 'line');
                  line.setAttribute('x1', inner.x.toFixed(1));
                  line.setAttribute('y1', inner.y.toFixed(1));
                  line.setAttribute('x2', outer.x.toFixed(1));
                  line.setAttribute('y2', outer.y.toFixed(1));
                  line.setAttribute('stroke', 'var(--text-muted)');
                  line.setAttribute('stroke-width', '1.5');
                  ticksGroup.appendChild(line);

                  const text = document.createElementNS('http://www.w3.org/2000/svg', 'text');
                  text.setAttribute('x', labelPos.x.toFixed(1));
                  text.setAttribute('y', (labelPos.y + 4).toFixed(1));
                  text.setAttribute('text-anchor', 'middle');
                  text.setAttribute('font-size', '11');
                  text.setAttribute('font-weight', '700');
                  text.setAttribute('fill', 'var(--text-muted)');
                  text.textContent = minVal < 0 ? (tickVal > 0 ? `+${tickVal} SD` : `${tickVal} SD`) : String(tickVal);
                  ticksGroup.appendChild(text);
                });

                const cssRotation = result && typeof result.gaugeAngleDeg === 'number' ? result.gaugeAngleDeg : 0;
                needleGroup.style.transform = `rotate(${cssRotation.toFixed(2)}deg)`;

                if (legendEl) {
                  legendEl.innerHTML = bands
                    .map((b) => `<span><i class="legend-dot" style="background:${b.color}"></i>${b.label}</span>`)
                    .join('');
                }

                if (descEl && result) {
                  descEl.textContent = `BMI ${result.bmi} kg/m², category ${result.categoryLabel}. ${result.summaryText}`;
                }
              }

              window.SmartBmiGauge = { renderGauge };
            })();
            """;

    private static final String PDF_SCRIPT = """
            (function () {
              function drawGaugeSnapshotDataUrl(record) {
                const canvas = document.createElement('canvas');
                canvas.width = 560;
                canvas.height = 290;
                const ctx = canvas.getContext('2d');
                if (!ctx) return null;

                ctx.fillStyle = '#ffffff';
                ctx.fillRect(0, 0, canvas.width, canvas.height);

                const cx = 280;
                const cy = 235;
                const r = 175;
                const isWho = record.ageGroup === 'CHILD_0_TO_5' || record.ageGroup === 'CHILD_5_TO_19';
                const isGap = record.ageGroup === 'ADOLESCENT_19_GAP';

                let bands;
                let minVal;
                let maxVal;
                let val;

                if (isWho && record.whoZScore != null) {
                  minVal = -4;
                  maxVal = 4;
                  val = record.whoZScore;
                  bands = record.ageGroup === 'CHILD_0_TO_5'
                    ? [
                        { min: -4, max: -3, color: '#0ea5e9' },
                        { min: -3, max: -2, color: '#38bdf8' },
                        { min: -2, max: 1, color: '#84cc16' },
                        { min: 1, max: 2, color: '#eab308' },
                        { min: 2, max: 3, color: '#f97316' },
                        { min: 3, max: 4, color: '#ef4444' }
                      ]
                    : [
                        { min: -4, max: -3, color: '#0ea5e9' },
                        { min: -3, max: -2, color: '#38bdf8' },
                        { min: -2, max: 1, color: '#84cc16' },
                        { min: 1, max: 2, color: '#f97316' },
                        { min: 2, max: 4, color: '#ef4444' }
                      ];
                } else if (isGap) {
                  bands = [{ min: 0, max: 1, color: '#cbd5e1' }];
                  minVal = 0;
                  maxVal = 1;
                  val = 0.5;
                } else {
                  minVal = 12;
                  maxVal = 40;
                  val = record.bmi;
                  bands = [
                    { min: 12, max: 18.5, color: '#38bdf8' },
                    { min: 18.5, max: 25, color: '#84cc16' },
                    { min: 25, max: 30, color: '#f97316' },
                    { min: 30, max: 40, color: '#ef4444' }
                  ];
                }

                ctx.lineWidth = 30;
                bands.forEach((b) => {
                  const startAngle = Math.PI + ((b.min - minVal) / (maxVal - minVal)) * Math.PI;
                  const endAngle = Math.PI + ((b.max - minVal) / (maxVal - minVal)) * Math.PI;
                  ctx.beginPath();
                  ctx.strokeStyle = b.color;
                  ctx.arc(cx, cy, r, startAngle, endAngle);
                  ctx.stroke();
                });

                if (!isGap) {
                  const clamped = Math.max(minVal, Math.min(maxVal, val));
                  const theta = Math.PI + ((clamped - minVal) / (maxVal - minVal)) * Math.PI;
                  const tipX = cx + (r - 22) * Math.cos(theta);
                  const tipY = cy + (r - 22) * Math.sin(theta);

                  ctx.beginPath();
                  ctx.strokeStyle = '#0f172a';
                  ctx.lineWidth = 6;
                  ctx.lineCap = 'round';
                  ctx.moveTo(cx, cy);
                  ctx.lineTo(tipX, tipY);
                  ctx.stroke();
                }

                ctx.beginPath();
                ctx.fillStyle = '#0f172a';
                ctx.arc(cx, cy, 11, 0, Math.PI * 2);
                ctx.fill();

                ctx.fillStyle = '#0f172a';
                ctx.font = 'bold 40px sans-serif';
                ctx.textAlign = 'center';
                ctx.fillText(`${Number(record.bmi).toFixed(1)} kg/m²`, cx, cy - 45);

                ctx.fillStyle = '#475569';
                ctx.font = 'bold 18px sans-serif';
                ctx.fillText(record.categoryLabel || '', cx, cy + 36);

                return canvas.toDataURL('image/png');
              }

              function downloadPdfReport(record) {
                if (!window.jspdf || !window.jspdf.jsPDF) {
                  window.SmartBmiUI?.showToast('PDF library unavailable; opening print dialog instead.');
                  window.print();
                  return;
                }

                const { jsPDF } = window.jspdf;
                const doc = new jsPDF({ unit: 'pt', format: 'a4' });
                const pageWidth = doc.internal.pageSize.getWidth();
                const margin = 44;
                const contentWidth = pageWidth - margin * 2;

                doc.setFillColor(18, 22, 33);
                doc.rect(0, 0, pageWidth, 82, 'F');
                doc.setTextColor(163, 230, 53);
                doc.setFont('helvetica', 'bold');
                doc.setFontSize(20);
                doc.text('Smart BMI Calculator — Screening Report', margin, 38);
                doc.setTextColor(226, 232, 240);
                doc.setFont('helvetica', 'normal');
                doc.setFontSize(10.5);
                const reportDate = record.calculatedAt || record.savedAt || new Date().toISOString();
                doc.text(`Generated: ${new Date(reportDate).toLocaleString()}`, margin, 60);

                let y = 108;
                const gaugeImg = drawGaugeSnapshotDataUrl(record);
                if (gaugeImg) {
                  const imgWidth = 280;
                  const imgHeight = 145;
                  doc.addImage(gaugeImg, 'PNG', (pageWidth - imgWidth) / 2, y, imgWidth, imgHeight);
                  y += imgHeight + 16;
                }

                doc.setDrawColor(203, 213, 225);
                doc.setFillColor(248, 250, 252);
                doc.roundedRect(margin, y, contentWidth, 132, 8, 8, 'FD');

                doc.setTextColor(15, 23, 42);
                doc.setFont('helvetica', 'bold');
                doc.setFontSize(12);
                doc.text('Measurement & Result Summary', margin + 16, y + 24);

                doc.setFont('helvetica', 'normal');
                doc.setFontSize(10.5);
                const ageText = `${record.ageYears}y ${record.ageMonths || 0}m (${record.ageGroupLabel || record.ageGroup})`;
                const weightText = `${Number(record.normalizedWeightKg).toFixed(2)} kg${record.inputWeightDisplay ? ` (${record.inputWeightDisplay})` : ''}`;
                const heightText = `${Number(record.normalizedHeightM).toFixed(3)} m / ${Number(record.normalizedHeightCm).toFixed(1)} cm${record.inputHeightDisplay ? ` (${record.inputHeightDisplay})` : ''}`;

                const rows = [
                  ['Age & Framework:', ageText],
                  ['Sex:', record.sexLabel || record.sex || 'Not specified'],
                  ['Height (Normalized):', heightText],
                  ['Weight (Normalized):', weightText],
                  ['Calculated BMI:', `${Number(record.bmi).toFixed(1)} kg/m² — ${record.categoryLabel}`]
                ];

                let rowY = y + 46;
                rows.forEach(([k, v]) => {
                  doc.setFont('helvetica', 'bold');
                  doc.text(k, margin + 16, rowY);
                  doc.setFont('helvetica', 'normal');
                  doc.text(String(v), margin + 150, rowY);
                  rowY += 18;
                });

                y += 152;
                doc.setFont('helvetica', 'bold');
                doc.setFontSize(11.5);
                doc.text('Reference Range & Interpretation', margin, y);
                y += 16;

                doc.setFont('helvetica', 'normal');
                doc.setFontSize(10.5);
                const details = [];
                if (record.healthyWeightMinKg != null && record.healthyWeightMaxKg != null) {
                  details.push(`Healthy Reference Weight Range: ${record.healthyWeightMinKg} kg – ${record.healthyWeightMaxKg} kg (${record.healthyRangeLabel || ''})`);
                } else if (record.healthyRangeLabel) {
                  details.push(record.healthyRangeLabel);
                }
                if (record.whoDataAvailable && record.whoZScore != null) {
                  details.push(`WHO BMI-for-Age Z-Score: ${record.whoZScore >= 0 ? '+' : ''}${Number(record.whoZScore).toFixed(2)} SD (${Number(record.whoPercentile).toFixed(1)}th percentile)`);
                  if (record.whoStandardName) details.push(`Standard: ${record.whoStandardName}`);
                }
                if (record.summaryText) details.push(record.summaryText);
                if (record.methodologyNote) details.push(record.methodologyNote);
                if (record.whoCutoffsExplanation) details.push(record.whoCutoffsExplanation);

                details.forEach((paragraph) => {
                  const wrapped = doc.splitTextToSize(paragraph, contentWidth);
                  doc.text(wrapped, margin, y);
                  y += wrapped.length * 14 + 6;
                });

                const disclaimerText =
                  record.disclaimer ||
                  'Disclaimer: BMI is a screening measure, not a diagnosis, and may not reflect body composition or individual health.';
                const wrappedDisclaimer = doc.splitTextToSize(disclaimerText, contentWidth - 24);
                const boxHeight = wrappedDisclaimer.length * 13 + 26;
                const boxY = Math.max(y + 12, 700);

                doc.setFillColor(241, 245, 249);
                doc.setDrawColor(203, 213, 225);
                doc.roundedRect(margin, boxY, contentWidth, boxHeight, 6, 6, 'FD');
                doc.setFont('helvetica', 'bold');
                doc.setFontSize(9.5);
                doc.setTextColor(51, 65, 85);
                doc.text('Educational & Screening Disclaimer', margin + 12, boxY + 17);
                doc.setFont('helvetica', 'normal');
                doc.setFontSize(9);
                doc.text(wrappedDisclaimer, margin + 12, boxY + 32);

                const fileDate = String(reportDate).slice(0, 10) || 'report';
                doc.save(`SmartBMI-Report-${fileDate}.pdf`);
                window.SmartBmiUI?.showToast('Downloaded PDF report.');
              }

              window.SmartBmiPdf = { downloadPdfReport };
            })();
            """;

    private static final String CALCULATOR_SCRIPT = """
            (function () {
              const API_CALCULATE_URL = '/api/bmi/calculate';
              const API_CONVERT_URL = '/api/bmi/convert';

              let currentResult = null;
              let lastSavedSignature = null;
              let previousHeightUnit = 'cm';
              let previousWeightUnit = 'kg';
              let debounceTimer = null;
              let previewTimer = null;
              let activeController = null;
              let inputEditSeq = 0;

              const form = document.getElementById('bmi-form');
              const ageYearsInput = document.getElementById('age-years');
              const ageMonthsInput = document.getElementById('age-months');
              const heightPrimaryInput = document.getElementById('height-primary');
              const heightInchesInput = document.getElementById('height-inches');
              const heightInchesWrap = document.getElementById('height-inches-wrap');
              const heightUnitSelect = document.getElementById('height-unit');
              const weightInput = document.getElementById('weight-value');
              const weightUnitSelect = document.getElementById('weight-unit');

              const presetMetricBtn = document.getElementById('preset-metric');
              const presetImperialBtn = document.getElementById('preset-imperial');
              const sexRequirementTag = document.getElementById('sex-requirement-tag');
              const sexUnspecifiedRadio = document.getElementById('sex-unspecified-radio');
              const sexUnspecifiedPill = document.getElementById('sex-unspecified-pill');

              const normalizedPreviewEl = document.getElementById('normalized-preview');
              const apiErrorBanner = document.getElementById('api-error-banner');
              const resultPanel = document.getElementById('result-panel');
              const realtimeToggle = document.getElementById('realtime-toggle');

              const saveBtn = document.getElementById('save-history-btn');
              const pdfBtn = document.getElementById('download-pdf-btn');
              const printBtn = document.getElementById('print-report-btn');
              const resetBtn = document.getElementById('reset-btn');
              const recalcBtn = document.getElementById('recalculate-btn');

              const announcer = document.createElement('div');
              announcer.setAttribute('aria-live', 'polite');
              announcer.className = 'visually-hidden';
              document.body.appendChild(announcer);

              function getSelectedSex() {
                const checked = form.querySelector('input[name="sex"]:checked');
                return checked ? checked.value : 'unspecified';
              }

              function applyHeightUnitLayout(newUnit) {
                const isFtIn = newUnit === 'ft_in';
                heightInchesWrap.hidden = !isFtIn;
                heightInchesInput.disabled = !isFtIn;
                heightPrimaryInput.placeholder = isFtIn ? 'ft' : `e.g. ${newUnit === 'm' ? '1.75' : '175'}`;
                if (isFtIn) {
                  heightPrimaryInput.step = '1';
                  heightPrimaryInput.min = '0';
                } else {
                  heightPrimaryInput.step = 'any';
                  heightPrimaryInput.min = '0.01';
                }
                previousHeightUnit = newUnit;
                updatePresetButtons();
              }

              async function convertViaJavaApi(fromHeightUnit, toHeightUnit, fromWeightUnit, toWeightUnit, applyToInputs) {
                const hPrimary = parseFloat(heightPrimaryInput.value);
                const hInches = parseFloat(heightInchesInput.value);
                const wVal = parseFloat(weightInput.value);
                const seqAtStart = inputEditSeq;

                try {
                  const response = await fetch(API_CONVERT_URL, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                      heightPrimary: Number.isFinite(hPrimary) ? hPrimary : null,
                      heightInches: Number.isFinite(hInches) ? hInches : 0,
                      fromHeightUnit,
                      toHeightUnit,
                      weightValue: Number.isFinite(wVal) ? wVal : null,
                      fromWeightUnit,
                      toWeightUnit
                    })
                  });
                  if (!response.ok) return;
                  const data = await response.json();

                  if (applyToInputs && seqAtStart === inputEditSeq) {
                    if (data.convertedHeightPrimary != null) {
                      heightPrimaryInput.value = data.convertedHeightPrimary;
                      if (toHeightUnit === 'ft_in') {
                        heightInchesInput.value = data.convertedHeightInches ?? 0;
                      }
                    }
                    if (data.convertedWeightValue != null) {
                      weightInput.value = data.convertedWeightValue;
                    }
                  }

                  const wStr = data.normalizedWeightKg != null ? `${Number(data.normalizedWeightKg).toFixed(2)} kg` : '— kg';
                  const hStr = data.normalizedHeightM != null
                    ? `${Number(data.normalizedHeightM).toFixed(3)} m (${Number(data.normalizedHeightCm).toFixed(1)} cm)`
                    : '— m';
                  normalizedPreviewEl.textContent = `${wStr} • ${hStr}`;
                } catch {}
              }

              function schedulePreviewViaJava() {
                clearTimeout(previewTimer);
                previewTimer = setTimeout(() => {
                  convertViaJavaApi(
                    heightUnitSelect.value,
                    heightUnitSelect.value,
                    weightUnitSelect.value,
                    weightUnitSelect.value,
                    false
                  );
                }, 120);
              }

              function updatePresetButtons() {
                const isMetric = (heightUnitSelect.value === 'cm' || heightUnitSelect.value === 'm')
                  && (weightUnitSelect.value === 'kg' || weightUnitSelect.value === 'g');
                const isImperial = (heightUnitSelect.value === 'ft_in' || heightUnitSelect.value === 'ft' || heightUnitSelect.value === 'in')
                  && weightUnitSelect.value === 'lb';
                presetMetricBtn.setAttribute('aria-pressed', String(isMetric));
                presetImperialBtn.setAttribute('aria-pressed', String(isImperial));
              }

              function syncAgeAndSexRules() {
                const years = parseInt(ageYearsInput.value, 10);
                const isMinor = Number.isFinite(years) && years < 20;

                if (isMinor) {
                  sexRequirementTag.textContent = '(Required under 20 for WHO LMS tables)';
                  sexUnspecifiedRadio.disabled = true;
                  sexUnspecifiedPill.style.opacity = '0.5';
                  if (getSelectedSex() === 'unspecified') {
                    const femaleRadio = form.querySelector('input[name="sex"][value="female"]');
                    if (femaleRadio) femaleRadio.checked = true;
                  }
                } else {
                  sexRequirementTag.textContent = '(Optional for adults 20+)';
                  sexUnspecifiedRadio.disabled = false;
                  sexUnspecifiedPill.style.opacity = '1';
                }
              }

              function clearFieldErrors() {
                apiErrorBanner.hidden = true;
                apiErrorBanner.textContent = '';

                [ageYearsInput, ageMonthsInput, heightPrimaryInput, heightInchesInput, weightInput].forEach((el) => {
                  el.classList.remove('is-field-invalid');
                  el.setAttribute('aria-invalid', 'false');
                });
                ['age-years-error', 'age-months-error', 'sex-error', 'height-error', 'weight-error'].forEach((id) => {
                  const el = document.getElementById(id);
                  if (el) el.classList.remove('is-visible');
                });
              }

              function applyFieldErrors(fieldErrors, generalMessage) {
                clearFieldErrors();
                const map = fieldErrors || {};
                let firstInvalidEl = null;

                if (map.ageYears) {
                  ageYearsInput.classList.add('is-field-invalid');
                  ageYearsInput.setAttribute('aria-invalid', 'true');
                  const err = document.getElementById('age-years-error');
                  err.textContent = map.ageYears;
                  err.classList.add('is-visible');
                  firstInvalidEl = firstInvalidEl || ageYearsInput;
                }
                if (map.ageMonths) {
                  ageMonthsInput.classList.add('is-field-invalid');
                  ageMonthsInput.setAttribute('aria-invalid', 'true');
                  const err = document.getElementById('age-months-error');
                  err.textContent = map.ageMonths;
                  err.classList.add('is-visible');
                  firstInvalidEl = firstInvalidEl || ageMonthsInput;
                }
                if (map.sex) {
                  const err = document.getElementById('sex-error');
                  err.textContent = map.sex;
                  err.classList.add('is-visible');
                }
                if (map.heightPrimary || map.heightInches || map.heightUnit) {
                  const target = map.heightInches ? heightInchesInput : heightPrimaryInput;
                  target.classList.add('is-field-invalid');
                  target.setAttribute('aria-invalid', 'true');
                  const err = document.getElementById('height-error');
                  err.textContent = map.heightPrimary || map.heightInches || map.heightUnit;
                  err.classList.add('is-visible');
                  firstInvalidEl = firstInvalidEl || target;
                }
                if (map.weightValue || map.weightUnit) {
                  weightInput.classList.add('is-field-invalid');
                  weightInput.setAttribute('aria-invalid', 'true');
                  const err = document.getElementById('weight-error');
                  err.textContent = map.weightValue || map.weightUnit;
                  err.classList.add('is-visible');
                  firstInvalidEl = firstInvalidEl || weightInput;
                }

                if (generalMessage) {
                  apiErrorBanner.textContent = generalMessage;
                  apiErrorBanner.hidden = false;
                  announcer.textContent = generalMessage;
                }

                return firstInvalidEl;
              }

              function buildPayload() {
                const parseOptNum = (el) => {
                  const raw = el.value.trim();
                  if (raw === '') return null;
                  const num = Number(raw);
                  return Number.isFinite(num) ? num : NaN;
                };

                const ageYears = parseOptNum(ageYearsInput);
                const ageMonths = ageMonthsInput.value.trim() === '' ? 0 : parseOptNum(ageMonthsInput);
                const heightPrimary = parseOptNum(heightPrimaryInput);
                const heightInches = heightUnitSelect.value === 'ft_in'
                  ? (heightInchesInput.value.trim() === '' ? 0 : parseOptNum(heightInchesInput))
                  : null;
                const weightValue = parseOptNum(weightInput);

                return {
                  ageYears,
                  ageMonths,
                  sex: getSelectedSex(),
                  heightPrimary,
                  heightInches,
                  heightUnit: heightUnitSelect.value,
                  weightValue,
                  weightUnit: weightUnitSelect.value
                };
              }

              function formatInputDisplays() {
                const hUnit = heightUnitSelect.value;
                const wUnit = weightUnitSelect.value;
                const inputHeightDisplay = hUnit === 'ft_in'
                  ? `${heightPrimaryInput.value || 0} ft ${heightInchesInput.value || 0} in`
                  : `${heightPrimaryInput.value} ${hUnit}`;
                const inputWeightDisplay = `${weightInput.value} ${wUnit}`;
                return { inputHeightDisplay, inputWeightDisplay };
              }

              function renderResult(result) {
                currentResult = result;
                const frameworkLabel = document.getElementById('result-framework-label');
                const badgeEl = document.getElementById('result-category-badge');
                const bmiNumberEl = document.getElementById('result-bmi-value');
                const summaryEl = document.getElementById('result-summary');
                const healthyTitleEl = document.getElementById('healthy-range-title');
                const healthyWeightEl = document.getElementById('result-healthy-weight');
                const healthyBmiSubEl = document.getElementById('result-healthy-bmi-sub');
                const normalizedSiEl = document.getElementById('result-normalized-si');
                const ageSexSubEl = document.getElementById('result-age-sex-sub');
                const whoBox = document.getElementById('who-details-box');
                const whoStandardTitle = document.getElementById('who-standard-title');
                const whoZPercentile = document.getElementById('who-z-percentile');
                const whoCutoffsText = document.getElementById('who-cutoffs-text');
                const disclaimerEl = document.getElementById('result-disclaimer');

                frameworkLabel.textContent = result.ageGroupLabel;
                badgeEl.textContent = result.categoryLabel;
                badgeEl.setAttribute('data-tone', result.categoryColorKey || 'neutral');
                bmiNumberEl.textContent = Number(result.bmi).toFixed(1);
                summaryEl.textContent = result.summaryText;

                normalizedPreviewEl.textContent = `${Number(result.normalizedWeightKg).toFixed(2)} kg • ${Number(result.normalizedHeightM).toFixed(3)} m (${Number(result.normalizedHeightCm).toFixed(1)} cm)`;

                if (result.healthyWeightMinPreferred != null && result.healthyWeightMaxPreferred != null) {
                  const unitLabel = result.preferredWeightUnit || 'kg';
                  healthyTitleEl.textContent = result.ageGroup === 'ADULT' ? 'Healthy Adult Weight Range' : 'WHO Normal Weight Range';
                  healthyWeightEl.textContent = `${Number(result.healthyWeightMinPreferred).toFixed(1)} ${unitLabel} – ${Number(result.healthyWeightMaxPreferred).toFixed(1)} ${unitLabel}`;
                  healthyBmiSubEl.textContent = result.healthyRangeLabel;
                } else {
                  healthyTitleEl.textContent = 'Reference Range';
                  healthyWeightEl.textContent = 'Not applicable';
                  healthyBmiSubEl.textContent = result.healthyRangeLabel;
                }

                normalizedSiEl.textContent = `${Number(result.normalizedWeightKg).toFixed(2)} kg • ${Number(result.normalizedHeightM).toFixed(2)} m`;
                ageSexSubEl.textContent = `Age ${result.ageYears}y ${result.ageMonths}m • ${result.sexLabel}`;

                if (result.ageGroup !== 'ADULT') {
                  whoBox.hidden = false;
                  whoStandardTitle.textContent = result.whoStandardName || 'WHO BMI-for-Age Standard';
                  if (result.whoDataAvailable && result.whoZScore != null) {
                    const sign = result.whoZScore >= 0 ? '+' : '';
                    whoZPercentile.textContent = `Z-score: ${sign}${Number(result.whoZScore).toFixed(2)} SD • ${Number(result.whoPercentile).toFixed(1)}th pct`;
                  } else {
                    whoZPercentile.textContent = 'No fabricated score';
                  }
                  whoCutoffsText.textContent = result.whoCutoffsExplanation || result.methodologyNote;
                } else {
                  whoBox.hidden = true;
                }

                disclaimerEl.textContent = result.disclaimer;
                window.SmartBmiGauge.renderGauge(result);

                saveBtn.disabled = false;
                pdfBtn.disabled = false;
                printBtn.disabled = false;
              }

              async function calculateViaApi(focusOnError) {
                const payload = buildPayload();
                if (
                  payload.ageYears === null ||
                  payload.heightPrimary === null ||
                  payload.weightValue === null ||
                  Number.isNaN(payload.ageYears) ||
                  Number.isNaN(payload.ageMonths) ||
                  Number.isNaN(payload.heightPrimary) ||
                  (payload.heightInches !== null && Number.isNaN(payload.heightInches)) ||
                  Number.isNaN(payload.weightValue)
                ) {
                  if (focusOnError) {
                    const firstEl = applyFieldErrors(
                      {
                        ...(payload.ageYears === null || Number.isNaN(payload.ageYears) ? { ageYears: 'Please enter age in years (0 to 120).' } : {}),
                        ...(Number.isNaN(payload.ageMonths) ? { ageMonths: 'Additional months must be between 0 and 11.' } : {}),
                        ...(payload.heightPrimary === null || Number.isNaN(payload.heightPrimary) ? { heightPrimary: 'Please enter a valid height.' } : {}),
                        ...(payload.weightValue === null || Number.isNaN(payload.weightValue) ? { weightValue: 'Please enter a valid weight.' } : {})
                      },
                      'Please fill in all required measurement fields.'
                    );
                    firstEl?.focus();
                  }
                  return;
                }

                if (activeController) {
                  activeController.abort();
                }
                activeController = new AbortController();
                resultPanel.classList.add('is-loading');

                try {
                  const response = await fetch(API_CALCULATE_URL, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload),
                    signal: activeController.signal
                  });
                  const data = await response.json();

                  if (!response.ok) {
                    const firstEl = applyFieldErrors(data.fieldErrors, data.error || 'Invalid input.');
                    if (focusOnError) firstEl?.focus();
                    return;
                  }

                  clearFieldErrors();
                  renderResult(data);
                } catch (err) {
                  if (err.name === 'AbortError') return;
                  apiErrorBanner.textContent = 'Could not reach the Java calculation server. Make sure MainServer is running locally.';
                  apiErrorBanner.hidden = false;
                } finally {
                  resultPanel.classList.remove('is-loading');
                }
              }

              function scheduleRealtimeCalc() {
                schedulePreviewViaJava();
                if (!realtimeToggle.checked) return;
                clearTimeout(debounceTimer);
                debounceTimer = setTimeout(() => {
                  calculateViaApi(false);
                }, 260);
              }

              function handleSaveToHistory() {
                if (!currentResult || !window.SmartBmiStorage) return;
                const { inputHeightDisplay, inputWeightDisplay } = formatInputDisplays();
                const today = new Date().toISOString().slice(0, 10);

                const recordPayload = {
                  ...currentResult,
                  recordedDate: today,
                  inputHeightDisplay,
                  inputWeightDisplay,
                  note: ''
                };

                const currentSig = `${recordPayload.ageYears}|${recordPayload.ageMonths}|${recordPayload.sex}|${recordPayload.normalizedWeightKg}|${recordPayload.normalizedHeightM}|${today}`;
                if (lastSavedSignature === currentSig) {
                  window.SmartBmiUI?.showToast('This exact result is already saved for today.');
                  return;
                }

                const res = window.SmartBmiStorage.saveRecord(recordPayload);
                if (!res.saved && res.reason === 'duplicate') {
                  lastSavedSignature = currentSig;
                  window.SmartBmiUI?.showToast('Duplicate entry avoided — already in your history.');
                  return;
                }

                lastSavedSignature = currentSig;
                window.SmartBmiUI?.showToast('Saved BMI record to LocalStorage history.');
              }

              function resetForm() {
                form.reset();
                ageYearsInput.value = '25';
                ageMonthsInput.value = '0';
                heightUnitSelect.value = 'cm';
                weightUnitSelect.value = 'kg';
                heightPrimaryInput.value = '175';
                heightInchesInput.value = '9';
                weightInput.value = '70';
                previousHeightUnit = 'cm';
                previousWeightUnit = 'kg';
                lastSavedSignature = null;
                clearFieldErrors();
                syncAgeAndSexRules();
                applyHeightUnitLayout('cm');
                updatePresetButtons();
                calculateViaApi(false);
                window.SmartBmiUI?.showToast('Calculator reset to default values.');
              }

              function bindEvents() {
                presetMetricBtn.addEventListener('click', async () => {
                  const fromH = previousHeightUnit;
                  const fromW = previousWeightUnit;
                  heightUnitSelect.value = 'cm';
                  weightUnitSelect.value = 'kg';
                  applyHeightUnitLayout('cm');
                  previousWeightUnit = 'kg';
                  updatePresetButtons();
                  await convertViaJavaApi(fromH, 'cm', fromW, 'kg', true);
                  scheduleRealtimeCalc();
                });

                presetImperialBtn.addEventListener('click', async () => {
                  const fromH = previousHeightUnit;
                  const fromW = previousWeightUnit;
                  heightUnitSelect.value = 'ft_in';
                  weightUnitSelect.value = 'lb';
                  applyHeightUnitLayout('ft_in');
                  previousWeightUnit = 'lb';
                  updatePresetButtons();
                  await convertViaJavaApi(fromH, 'ft_in', fromW, 'lb', true);
                  scheduleRealtimeCalc();
                });

                heightUnitSelect.addEventListener('change', async () => {
                  const fromH = previousHeightUnit;
                  const toH = heightUnitSelect.value;
                  applyHeightUnitLayout(toH);
                  await convertViaJavaApi(fromH, toH, weightUnitSelect.value, weightUnitSelect.value, true);
                  scheduleRealtimeCalc();
                });

                weightUnitSelect.addEventListener('change', async () => {
                  const fromW = previousWeightUnit;
                  const toW = weightUnitSelect.value;
                  previousWeightUnit = toW;
                  updatePresetButtons();
                  await convertViaJavaApi(heightUnitSelect.value, heightUnitSelect.value, fromW, toW, true);
                  scheduleRealtimeCalc();
                });

                ageYearsInput.addEventListener('input', () => {
                  inputEditSeq++;
                  syncAgeAndSexRules();
                  scheduleRealtimeCalc();
                });

                ageMonthsInput.addEventListener('input', () => { inputEditSeq++; scheduleRealtimeCalc(); });
                heightPrimaryInput.addEventListener('input', () => { inputEditSeq++; scheduleRealtimeCalc(); });
                heightInchesInput.addEventListener('input', () => { inputEditSeq++; scheduleRealtimeCalc(); });
                weightInput.addEventListener('input', () => { inputEditSeq++; scheduleRealtimeCalc(); });

                form.querySelectorAll('input[name="sex"]').forEach((radio) => {
                  radio.addEventListener('change', () => { inputEditSeq++; scheduleRealtimeCalc(); });
                });

                form.addEventListener('submit', (event) => {
                  event.preventDefault();
                  inputEditSeq++;
                  calculateViaApi(true);
                });

                recalcBtn.addEventListener('click', () => { inputEditSeq++; calculateViaApi(true); });
                resetBtn.addEventListener('click', resetForm);
                saveBtn.addEventListener('click', handleSaveToHistory);

                pdfBtn.addEventListener('click', () => {
                  if (!currentResult) return;
                  const { inputHeightDisplay, inputWeightDisplay } = formatInputDisplays();
                  window.SmartBmiPdf?.downloadPdfReport({
                    ...currentResult,
                    inputHeightDisplay,
                    inputWeightDisplay
                  });
                });

                printBtn.addEventListener('click', () => window.print());
              }

              document.addEventListener('DOMContentLoaded', () => {
                syncAgeAndSexRules();
                applyHeightUnitLayout('cm');
                updatePresetButtons();
                bindEvents();
                calculateViaApi(false);
              });
            })();
            """;

    private static final String HISTORY_SCRIPT = """
            (function () {
              const API_CALCULATE_URL = '/api/bmi/calculate';
              const API_ANALYZE_URL = '/api/history/analyze';

              let chartInstance = null;
              let chartMode = 'both';
              let pendingDeleteId = null;
              let pendingEditRecord = null;
              let lastChronological = [];

              const kpiTotal = document.getElementById('kpi-total');
              const kpiLatestBmi = document.getElementById('kpi-latest-bmi');
              const kpiWeightDelta = document.getElementById('kpi-weight-delta');
              const kpiLatestCat = document.getElementById('kpi-latest-cat');

              const clearHistoryBtn = document.getElementById('clear-history-btn');
              const chartSection = document.getElementById('chart-section');
              const chartModeBothBtn = document.getElementById('chart-mode-both');
              const chartModeBmiBtn = document.getElementById('chart-mode-bmi');

              const filterQuery = document.getElementById('filter-query');
              const filterAgeGroup = document.getElementById('filter-age-group');
              const filterCategory = document.getElementById('filter-category');
              const filterSort = document.getElementById('filter-sort');

              const tableWrap = document.getElementById('history-table-wrap');
              const tableBody = document.getElementById('history-table-body');
              const emptyState = document.getElementById('history-empty-state');
              const emptyTitle = document.getElementById('empty-state-title');
              const emptyDesc = document.getElementById('empty-state-desc');
              const emptyCta = document.getElementById('empty-state-cta');

              const deleteDialog = document.getElementById('delete-dialog');
              const clearDialog = document.getElementById('clear-dialog');
              const editDialog = document.getElementById('edit-dialog');
              const editForm = document.getElementById('edit-record-form');
              const editDate = document.getElementById('edit-date');
              const editAgeYears = document.getElementById('edit-age-years');
              const editAgeMonths = document.getElementById('edit-age-months');
              const editHeightCm = document.getElementById('edit-height-cm');
              const editWeightKg = document.getElementById('edit-weight-kg');
              const editNote = document.getElementById('edit-note');
              const editErrorBox = document.getElementById('edit-error-box');
              const editCloseX = document.getElementById('edit-close-x');
              const editCancelBtn = document.getElementById('edit-cancel-btn');

              function setupClosedByFallback() {
                if ('closedBy' in HTMLDialogElement.prototype) return;
                const outside = (e, dialog) => {
                  const r = dialog.getBoundingClientRect();
                  return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
                };
                document.querySelectorAll('dialog[closedby="any"]').forEach((dialog) => {
                  let pressedOutside = false;
                  dialog.addEventListener('pointerdown', (e) => { pressedOutside = outside(e, dialog); });
                  dialog.addEventListener('pointerup', (e) => { if (pressedOutside && outside(e, dialog)) dialog.close(); });
                });
              }

              function updateKpis(kpis) {
                const total = kpis.totalCount || 0;
                kpiTotal.textContent = String(total);
                clearHistoryBtn.disabled = total === 0;

                if (total === 0 || kpis.latestBmi == null) {
                  kpiLatestBmi.textContent = '—';
                  kpiWeightDelta.textContent = '—';
                  kpiLatestCat.textContent = '—';
                  return;
                }

                kpiLatestBmi.textContent = `${Number(kpis.latestBmi).toFixed(1)} kg/m²`;
                kpiLatestCat.innerHTML = `<span class="badge" data-tone="${escapeHtml(kpis.latestCategoryColorKey || 'neutral')}">${escapeHtml(kpis.latestCategoryLabel)}</span>`;
                kpiWeightDelta.textContent = kpis.weightDeltaText || '—';
              }

              function renderChart(chronological) {
                lastChronological = chronological || [];
                const canvas = document.getElementById('history-trend-chart');
                if (!canvas || typeof window.Chart === 'undefined') return;

                if (lastChronological.length === 0) {
                  chartSection.hidden = true;
                  if (chartInstance) {
                    chartInstance.destroy();
                    chartInstance = null;
                  }
                  return;
                }

                chartSection.hidden = false;
                const labels = lastChronological.map((r) => r.recordedDate || String(r.savedAt).slice(0, 10));
                const bmiData = lastChronological.map((r) => Number(r.bmi));
                const weightData = lastChronological.map((r) => Number(r.normalizedWeightKg));

                const styles = getComputedStyle(document.documentElement);
                const primaryColor = styles.getPropertyValue('--brand-primary').trim() || '#a3e635';
                const secondaryColor = styles.getPropertyValue('--brand-secondary').trim() || '#a855f7';
                const gridColor = styles.getPropertyValue('--chart-grid').trim() || 'rgba(255,255,255,0.08)';
                const tickColor = styles.getPropertyValue('--chart-tick').trim() || '#cbd5e1';

                const datasets = [
                  {
                    label: 'BMI (kg/m²)',
                    data: bmiData,
                    borderColor: primaryColor,
                    backgroundColor: primaryColor + '22',
                    borderWidth: 2.5,
                    pointRadius: 4.5,
                    pointHoverRadius: 6,
                    tension: 0.28,
                    fill: chartMode === 'bmi',
                    yAxisID: 'y'
                  }
                ];

                if (chartMode === 'both') {
                  datasets.push({
                    label: 'Weight (kg)',
                    data: weightData,
                    borderColor: secondaryColor,
                    backgroundColor: secondaryColor + '22',
                    borderWidth: 2.2,
                    borderDash: [5, 4],
                    pointRadius: 4,
                    pointHoverRadius: 6,
                    tension: 0.28,
                    yAxisID: 'y1'
                  });
                }

                if (chartInstance) {
                  chartInstance.destroy();
                }

                chartInstance = new window.Chart(canvas, {
                  type: 'line',
                  data: { labels, datasets },
                  options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    interaction: { mode: 'index', intersect: false },
                    plugins: {
                      legend: { labels: { color: tickColor, font: { weight: '600' } } },
                      tooltip: {
                        callbacks: {
                          afterBody: (items) => {
                            const idx = items[0]?.dataIndex;
                            if (idx == null) return '';
                            const rec = lastChronological[idx];
                            return rec ? `Category: ${rec.categoryLabel}` : '';
                          }
                        }
                      }
                    },
                    scales: {
                      x: { grid: { color: gridColor }, ticks: { color: tickColor } },
                      y: {
                        type: 'linear',
                        position: 'left',
                        title: { display: true, text: 'BMI (kg/m²)', color: tickColor },
                        grid: { color: gridColor },
                        ticks: { color: tickColor }
                      },
                      ...(chartMode === 'both'
                        ? {
                            y1: {
                              type: 'linear',
                              position: 'right',
                              title: { display: true, text: 'Weight (kg)', color: tickColor },
                              grid: { drawOnChartArea: false },
                              ticks: { color: tickColor }
                            }
                          }
                        : {})
                    }
                  }
                });
              }

              function renderTable(totalCount, filtered) {
                tableBody.innerHTML = '';

                if (totalCount === 0) {
                  tableWrap.hidden = true;
                  emptyState.hidden = false;
                  emptyTitle.textContent = 'No saved BMI records yet';
                  emptyDesc.textContent = 'Calculate your BMI and click "Save to History" to start tracking changes over time.';
                  emptyCta.hidden = false;
                  return;
                }

                if (filtered.length === 0) {
                  tableWrap.hidden = true;
                  emptyState.hidden = false;
                  emptyTitle.textContent = 'No matching records';
                  emptyDesc.textContent = 'Try clearing your search query or adjusting the category and age group filters.';
                  emptyCta.hidden = true;
                  return;
                }

                tableWrap.hidden = false;
                emptyState.hidden = true;

                filtered.forEach((rec) => {
                  const tr = document.createElement('tr');
                  const dateStr = rec.recordedDate || String(rec.savedAt).slice(0, 10);
                  const ageStr = `${rec.ageYears}y ${rec.ageMonths || 0}m`;
                  const sexShort = rec.sexLabel || rec.sex || '—';
                  const heightStr = `${Number(rec.normalizedHeightCm).toFixed(1)} cm`;
                  const weightStr = `${Number(rec.normalizedWeightKg).toFixed(1)} kg`;
                  const noteHtml = rec.note ? `<div class="hint">${escapeHtml(rec.note)}</div>` : '';
                  const zHtml = rec.whoDataAvailable && rec.whoZScore != null
                    ? `<div class="hint">Z: ${rec.whoZScore >= 0 ? '+' : ''}${Number(rec.whoZScore).toFixed(2)} (${Number(rec.whoPercentile).toFixed(1)}%)</div>`
                    : '';

                  tr.innerHTML = `
                    <td class="tabular-nums"><strong>${escapeHtml(dateStr)}</strong>${noteHtml}</td>
                    <td>${escapeHtml(ageStr)}<div class="hint">${escapeHtml(sexShort)}</div></td>
                    <td class="tabular-nums">${escapeHtml(heightStr)}</td>
                    <td class="tabular-nums">${escapeHtml(weightStr)}</td>
                    <td class="tabular-nums"><strong>${Number(rec.bmi).toFixed(1)}</strong>${zHtml}</td>
                    <td><span class="badge" data-tone="${escapeHtml(rec.categoryColorKey || 'neutral')}">${escapeHtml(rec.categoryLabel)}</span></td>
                    <td>
                      <div class="table-actions">
                        <button type="button" class="btn btn-secondary btn-sm" data-action="edit" data-id="${escapeHtml(rec.id)}">Edit</button>
                        <button type="button" class="btn btn-ghost btn-sm" data-action="pdf" data-id="${escapeHtml(rec.id)}">PDF</button>
                        <button type="button" class="btn btn-ghost btn-sm" data-action="delete" data-id="${escapeHtml(rec.id)}" style="color:var(--cat-danger);">Delete</button>
                      </div>
                    </td>
                  `;
                  tableBody.appendChild(tr);
                });
              }

              async function refreshAll() {
                const records = window.SmartBmiStorage.getRecords();
                try {
                  const response = await fetch(API_ANALYZE_URL, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                      records,
                      query: filterQuery.value,
                      ageGroup: filterAgeGroup.value,
                      category: filterCategory.value,
                      sort: filterSort.value
                    })
                  });
                  if (!response.ok) return;
                  const data = await response.json();
                  updateKpis(data.kpis);
                  renderTable(data.kpis.totalCount || 0, data.filtered || []);
                  renderChart(data.chronological || []);
                } catch {}
              }

              function openEditDialog(record) {
                pendingEditRecord = record;
                editErrorBox.hidden = true;
                editErrorBox.textContent = '';
                editDate.value = record.recordedDate || String(record.savedAt).slice(0, 10);
                editAgeYears.value = record.ageYears;
                editAgeMonths.value = record.ageMonths || 0;
                editHeightCm.value = Number(record.normalizedHeightCm).toFixed(1);
                editWeightKg.value = Number(record.normalizedWeightKg).toFixed(1);
                editNote.value = record.note || '';
                editDialog.showModal();
              }

              async function handleEditSubmit(event) {
                event.preventDefault();
                if (!pendingEditRecord) return;

                const payload = {
                  ageYears: parseInt(editAgeYears.value, 10),
                  ageMonths: parseInt(editAgeMonths.value || '0', 10),
                  sex: pendingEditRecord.sex || 'unspecified',
                  heightPrimary: parseFloat(editHeightCm.value),
                  heightInches: null,
                  heightUnit: 'cm',
                  weightValue: parseFloat(editWeightKg.value),
                  weightUnit: 'kg'
                };

                try {
                  const response = await fetch(API_CALCULATE_URL, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                  });
                  const data = await response.json();
                  if (!response.ok) {
                    editErrorBox.textContent = data.error || 'Please check the edited values.';
                    editErrorBox.hidden = false;
                    return;
                  }

                  window.SmartBmiStorage.updateRecord(pendingEditRecord.id, {
                    ...data,
                    recordedDate: editDate.value,
                    note: editNote.value.trim(),
                    inputHeightDisplay: `${Number(data.normalizedHeightCm).toFixed(1)} cm`,
                    inputWeightDisplay: `${Number(data.normalizedWeightKg).toFixed(1)} kg`
                  });

                  editDialog.close();
                  pendingEditRecord = null;
                  await refreshAll();
                  window.SmartBmiUI?.showToast('Updated and recalculated record.');
                } catch {
                  editErrorBox.textContent = 'Could not reach the Java calculation server.';
                  editErrorBox.hidden = false;
                }
              }

              function escapeHtml(str) {
                return String(str ?? '')
                  .replace(/&/g, '&amp;')
                  .replace(/</g, '&lt;')
                  .replace(/>/g, '&gt;')
                  .replace(/"/g, '&quot;');
              }

              function bindEvents() {
                [filterQuery, filterAgeGroup, filterCategory, filterSort].forEach((el) => {
                  el.addEventListener('input', refreshAll);
                  el.addEventListener('change', refreshAll);
                });

                chartModeBothBtn.addEventListener('click', () => {
                  chartMode = 'both';
                  chartModeBothBtn.setAttribute('aria-pressed', 'true');
                  chartModeBmiBtn.setAttribute('aria-pressed', 'false');
                  renderChart(lastChronological);
                });

                chartModeBmiBtn.addEventListener('click', () => {
                  chartMode = 'bmi';
                  chartModeBothBtn.setAttribute('aria-pressed', 'false');
                  chartModeBmiBtn.setAttribute('aria-pressed', 'true');
                  renderChart(lastChronological);
                });

                tableBody.addEventListener('click', (event) => {
                  const btn = event.target.closest('button[data-action]');
                  if (!btn) return;
                  const action = btn.dataset.action;
                  const id = btn.dataset.id;
                  const record = window.SmartBmiStorage.getRecords().find((r) => r.id === id);
                  if (!record) return;

                  if (action === 'delete') {
                    pendingDeleteId = id;
                    deleteDialog.returnValue = '';
                    deleteDialog.showModal();
                  } else if (action === 'edit') {
                    openEditDialog(record);
                  } else if (action === 'pdf') {
                    window.SmartBmiPdf?.downloadPdfReport(record);
                  }
                });

                deleteDialog.addEventListener('close', async () => {
                  const choice = deleteDialog.returnValue;
                  deleteDialog.returnValue = '';
                  if (choice === 'confirm' && pendingDeleteId) {
                    window.SmartBmiStorage.deleteRecord(pendingDeleteId);
                    await refreshAll();
                    window.SmartBmiUI?.showToast('Record deleted.');
                  }
                  pendingDeleteId = null;
                });

                clearHistoryBtn.addEventListener('click', () => {
                  clearDialog.returnValue = '';
                  clearDialog.showModal();
                });

                clearDialog.addEventListener('close', async () => {
                  const choice = clearDialog.returnValue;
                  clearDialog.returnValue = '';
                  if (choice === 'confirm') {
                    window.SmartBmiStorage.clearHistory();
                    await refreshAll();
                    window.SmartBmiUI?.showToast('History cleared.');
                  }
                });

                editForm.addEventListener('submit', handleEditSubmit);
                editCloseX.addEventListener('click', () => editDialog.close());
                editCancelBtn.addEventListener('click', () => editDialog.close());

                window.addEventListener('smartbmi:themechange', () => {
                  renderChart(lastChronological);
                });
              }

              document.addEventListener('DOMContentLoaded', () => {
                setupClosedByFallback();
                bindEvents();
                refreshAll();
              });
            })();
            """;
}
