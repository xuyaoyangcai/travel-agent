import html2canvas from 'html2canvas';
import jsPDF from 'jspdf';

/**
 * 将评测报告数据导出为 PDF 文件
 *
 * @param {Object} meta    - 任务概览 { taskName, agentVersion, datasetName, startedTime, finishedTime }
 * @param {Array}  results - 评测结果列表，每项含 { caseId, inputQuery, outputPlan, faithfulness, relevancy, success, feedback }
 */
export async function exportEvalPdf(meta, results) {
  const rows = normalize(results);

  const html = buildReportHtml(meta, rows);

  // 将报告渲染到一个离屏容器中
  const container = document.createElement('div');
  container.style.position = 'fixed';
  container.style.left = '-9999px';
  container.style.top = '0';
  container.style.width = '794px'; // A4 宽度 @96dpi
  container.style.background = '#ffffff';
  container.style.color = '#1e293b';
  container.style.fontFamily = '"Microsoft YaHei", "PingFang SC", "Helvetica Neue", sans-serif';
  container.innerHTML = html;
  document.body.appendChild(container);

  try {
    // 等待字体/图片加载
    await new Promise((r) => setTimeout(r, 300));

    const canvas = await html2canvas(container, {
      scale: 2,
      useCORS: true,
      backgroundColor: '#ffffff',
      logging: false
    });

    const imgWidth = 210; // A4 宽 (mm)
    const pageHeight = 297; // A4 高 (mm)
    const imgHeight = (canvas.height * imgWidth) / canvas.width;

    const pdf = new jsPDF('p', 'mm', 'a4');
    let heightLeft = imgHeight;
    let position = 0;

    pdf.addImage(canvas.toDataURL('image/png'), 'PNG', 0, position, imgWidth, imgHeight);
    heightLeft -= pageHeight;

    // 多页处理
    while (heightLeft > 0) {
      position = -(imgHeight - heightLeft);
      pdf.addPage();
      pdf.addImage(canvas.toDataURL('image/png'), 'PNG', 0, position, imgWidth, imgHeight);
      heightLeft -= pageHeight;
    }

    const taskName = (meta?.taskName || 'eval-report').replace(/[\\/:*?"<>|]/g, '_');
    pdf.save(`${taskName}.pdf`);
  } finally {
    document.body.removeChild(container);
  }
}

function normalize(results) {
  if (!Array.isArray(results)) return [];
  return results.map((r, idx) => ({
    caseId: r.caseId ?? r.case_id ?? idx + 1,
    inputQuery: String(r.inputQuery ?? r.input_query ?? '—'),
    outputPlan: truncate(String(r.outputPlan ?? r.output_plan ?? '—'), 300),
    faithfulness: pickNum(r.ragasFaithfulness ?? r.ragas_faithfulness),
    relevancy: pickNum(r.ragasRelevancy ?? r.ragas_relevancy),
    success: r.success,
    feedback: String(r.ragasFeedback ?? r.ragas_feedback ?? '').trim()
  }));
}

function pickNum(v) {
  if (v == null || v === '') return null;
  const n = Number(v);
  return Number.isFinite(n) ? n : null;
}

function truncate(s, max) {
  if (!s || s.length <= max) return s;
  return s.slice(0, max) + '…';
}

function avg(arr, key) {
  const vals = arr.map((r) => r[key]).filter((v) => v != null && Number.isFinite(v));
  if (!vals.length) return null;
  return vals.reduce((a, b) => a + b, 0) / vals.length;
}

function fmtScore(v) {
  if (v == null || !Number.isFinite(v)) return '—';
  return v.toFixed(4);
}

function fmtPct(v) {
  if (v == null || !Number.isFinite(v)) return '—';
  return (v * 100).toFixed(1) + '%';
}

function fmtTime(v) {
  if (!v) return '—';
  const d = v instanceof Date ? v : new Date(v);
  if (Number.isNaN(d.getTime())) return String(v);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}

function scoreColor(v) {
  if (v == null) return '#94a3b8';
  if (v >= 0.8) return '#16a34a';
  if (v >= 0.5) return '#d97706';
  return '#dc2626';
}

function barHtml(v) {
  if (v == null) return '<span style="color:#94a3b8">—</span>';
  const pct = Math.max(0, Math.min(100, Math.round(v * 1000) / 10));
  const color = scoreColor(v);
  return `
    <div style="display:flex;align-items:center;gap:8px">
      <div style="flex:1;height:10px;background:#e2e8f0;border-radius:5px;overflow:hidden">
        <div style="width:${pct}%;height:100%;background:${color};border-radius:5px"></div>
      </div>
      <span style="font-size:12px;font-weight:700;min-width:44px;color:${color}">${v.toFixed(3)}</span>
    </div>`;
}

function buildReportHtml(meta, rows) {
  const avgFaith = avg(rows, 'faithfulness');
  const avgRelev = avg(rows, 'relevancy');
  const successCount = rows.filter((r) => r.success === true || r.success === 'true').length;
  const st = meta?.startedTime ?? meta?.started_time;
  const ft = meta?.finishedTime ?? meta?.finished_time;
  const duration = (st && ft) ? ((new Date(ft) - new Date(st)) / 1000).toFixed(2) + ' 秒' : '—';

  // 构建用例对比行
  let caseRows = '';
  if (rows.length > 0) {
    rows.forEach((r, i) => {
      const bg = i % 2 === 0 ? '#f8fafc' : '#ffffff';
      caseRows += `
        <tr style="background:${bg}">
          <td style="padding:8px 10px;border-bottom:1px solid #e2e8f0;font-size:12px;color:#334155;max-width:220px">${esc(r.inputQuery)}</td>
          <td style="padding:8px 10px;border-bottom:1px solid #e2e8f0;font-size:12px;color:#64748b;max-width:280px">${esc(r.outputPlan)}</td>
          <td style="padding:8px 10px;border-bottom:1px solid #e2e8f0;font-size:12px;font-weight:700;color:${scoreColor(r.faithfulness)}">${fmtScore(r.faithfulness)}</td>
          <td style="padding:8px 10px;border-bottom:1px solid #e2e8f0;font-size:12px;font-weight:700;color:${scoreColor(r.relevancy)}">${fmtScore(r.relevancy)}</td>
        </tr>`;
    });
  }

  return `
    <div style="padding:32px 40px;min-height:800px">
      <!-- 标题 -->
      <div style="border-bottom:3px solid #4f46e5;padding-bottom:16px;margin-bottom:24px">
        <h1 style="margin:0;font-size:26px;font-weight:800;color:#0f172a">旅行规划 Agent 评测报告</h1>
        <p style="margin:8px 0 0;font-size:13px;color:#64748b">生成时间: ${fmtTime(new Date())}</p>
      </div>

      <!-- 概览卡片 -->
      <div style="display:flex;flex-wrap:wrap;gap:16px;margin-bottom:24px">
        <div style="flex:1;min-width:140px;border-radius:10px;background:#f1f5f9;padding:14px 16px">
          <div style="font-size:11px;color:#64748b;font-weight:600;margin-bottom:4px">任务名称</div>
          <div style="font-size:16px;font-weight:700;color:#0f172a">${esc(meta?.taskName || '—')}</div>
        </div>
        <div style="flex:1;min-width:120px;border-radius:10px;background:#f1f5f9;padding:14px 16px">
          <div style="font-size:11px;color:#64748b;font-weight:600;margin-bottom:4px">Agent 版本</div>
          <div style="font-size:14px;font-weight:700;color:#4f46e5;font-family:monospace">${esc(meta?.agentVersion || '—')}</div>
        </div>
        <div style="flex:1;min-width:120px;border-radius:10px;background:#f1f5f9;padding:14px 16px">
          <div style="font-size:11px;color:#64748b;font-weight:600;margin-bottom:4px">数据集</div>
          <div style="font-size:14px;font-weight:700;color:#0f172a">${esc(meta?.datasetName || '—')}</div>
        </div>
      </div>

      <!-- 指标概览 -->
      <div style="display:flex;flex-wrap:wrap;gap:16px;margin-bottom:24px">
        <div style="flex:1;min-width:160px;border-radius:10px;border:2px solid #4f46e5;padding:16px;text-align:center">
          <div style="font-size:11px;color:#64748b;font-weight:600;margin-bottom:6px">平均 Faithfulness</div>
          <div style="font-size:32px;font-weight:800;color:${scoreColor(avgFaith)}">${fmtScore(avgFaith)}</div>
        </div>
        <div style="flex:1;min-width:160px;border-radius:10px;border:2px solid #a855f7;padding:16px;text-align:center">
          <div style="font-size:11px;color:#64748b;font-weight:600;margin-bottom:6px">平均 Relevancy</div>
          <div style="font-size:32px;font-weight:800;color:${scoreColor(avgRelev)}">${fmtScore(avgRelev)}</div>
        </div>
        <div style="flex:1;min-width:120px;border-radius:10px;background:#f1f5f9;padding:16px;text-align:center">
          <div style="font-size:11px;color:#64748b;font-weight:600;margin-bottom:6px">用例成功率</div>
          <div style="font-size:24px;font-weight:700;color:#0f172a">${successCount} / ${rows.length}</div>
        </div>
        <div style="flex:1;min-width:120px;border-radius:10px;background:#f1f5f9;padding:16px;text-align:center">
          <div style="font-size:11px;color:#64748b;font-weight:600;margin-bottom:6px">推理总耗时</div>
          <div style="font-size:18px;font-weight:700;color:#0f172a">${duration}</div>
        </div>
      </div>

      <!-- 用例得分对比 -->
      <h2 style="font-size:18px;font-weight:700;color:#0f172a;margin:24px 0 12px;border-left:4px solid #4f46e5;padding-left:12px">用例得分对比</h2>
      ${rows.map((r) => `
        <div style="margin-bottom:12px;padding:10px 14px;border-radius:8px;background:#f8fafc;border:1px solid #e2e8f0">
          <div style="font-size:13px;font-weight:700;color:#334155;margin-bottom:6px">Case #${r.caseId} ${r.success === true ? '✓' : r.success === false ? '✗' : ''}</div>
          <div style="font-size:12px;color:#64748b;margin-bottom:8px">${esc(truncate(r.inputQuery, 120))}</div>
          <div style="display:flex;gap:24px">
            <div style="flex:1"><span style="font-size:11px;color:#64748b">Faithfulness</span> ${barHtml(r.faithfulness)}</div>
            <div style="flex:1"><span style="font-size:11px;color:#64748b">Relevancy</span> ${barHtml(r.relevancy)}</div>
          </div>
        </div>
      `).join('')}

      <!-- 结果对比表 -->
      <h2 style="font-size:18px;font-weight:700;color:#0f172a;margin:28px 0 12px;border-left:4px solid #4f46e5;padding-left:12px">详细结果表</h2>
      <table style="width:100%;border-collapse:collapse;font-size:12px">
        <thead>
          <tr style="background:#1e293b;color:#f1f5f9">
            <th style="padding:10px 12px;text-align:left;font-weight:700">Case</th>
            <th style="padding:10px 12px;text-align:left;font-weight:700">输入问题</th>
            <th style="padding:10px 12px;text-align:center;font-weight:700;width:100px">Faithfulness</th>
            <th style="padding:10px 12px;text-align:center;font-weight:700;width:100px">Relevancy</th>
          </tr>
        </thead>
        <tbody>
          ${caseRows || '<tr><td colspan="4" style="padding:24px;text-align:center;color:#94a3b8">暂无数据</td></tr>'}
        </tbody>
      </table>

      <!-- 页脚 -->
      <div style="margin-top:32px;padding-top:16px;border-top:1px solid #e2e8f0;text-align:center;font-size:11px;color:#94a3b8">
        由旅行规划 Agent 评测平台自动生成 · ${fmtTime(new Date())}
      </div>
    </div>`;
}

function esc(s) {
  if (!s) return '';
  return String(s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}
