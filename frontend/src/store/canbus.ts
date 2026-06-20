import { defineStore } from 'pinia';
import { ref, computed } from 'vue';
import type { CanFrame, DbcMessage, BusStats, MaintenanceRecord, MaintenanceReport, SignalStats, SignalComparison, DbcSignal } from '../types';
import { parseDbc, decodeCanFrame, DEFAULT_DBC_CONTENT } from '../utils/dbc-parser';

let frameIdCounter = 0;

export const useCanBusStore = defineStore('canbus', () => {
  const frames = ref<CanFrame[]>([]);
  const signals = ref<Map<string, { name: string; data: { time: number; value: number }[] }>>(new Map());
  const dbcMessages = ref<Map<number, DbcMessage>>(new Map());
  const filterId = ref('');
  const filterText = ref('');
  const isCapturing = ref(false);
  const pollInterval = ref<number | null>(null);

  const maintenanceRecords = ref<MaintenanceRecord[]>([]);
  const maintenanceReports = ref<MaintenanceReport[]>([]);
  const captureStartTime = ref<number | null>(null);

  const busStats = ref<BusStats>({
    totalFrames: 0,
    rxCount: 0,
    txCount: 0,
    errorCount: 0,
    busLoad: 0,
    lastUpdate: Date.now()
  });

  const filteredFrames = computed(() => {
    let result = frames.value;

    if (filterId.value.trim()) {
      const idFilter = filterId.value.trim().toLowerCase().replace(/^0x/, '');
      result = result.filter(f =>
        f.arbitrationId.toString(16).toLowerCase().includes(idFilter)
      );
    }

    if (filterText.value.trim()) {
      const textFilter = filterText.value.trim().toLowerCase();
      result = result.filter(f => {
        if (f.arbitrationId.toString(16).toLowerCase().includes(textFilter)) return true;
        if (f.data.toLowerCase().includes(textFilter)) return true;
        for (const key of Object.keys(f.decoded)) {
          if (key.toLowerCase().includes(textFilter)) return true;
        }
        return false;
      });
    }

    return result;
  });

  const busLoadPercent = computed(() => {
    return busStats.value.busLoad.toFixed(1);
  });

  function addFrame(frame: CanFrame) {
    frames.value.push(frame);
    if (frames.value.length > 500) {
      frames.value = frames.value.slice(-500);
    }

    busStats.value.totalFrames++;
    if (frame.direction === 'RX') busStats.value.rxCount++;
    else busStats.value.txCount++;
    busStats.value.lastUpdate = Date.now();

    // Update signal history
    const msgDef = dbcMessages.value.get(frame.arbitrationId);
    if (msgDef) {
      const decoded = decodeCanFrame(frame, msgDef);
      frame.decoded = decoded;
      for (const [name, value] of Object.entries(decoded)) {
        if (!signals.value.has(name)) {
          signals.value.set(name, { name, data: [] });
        }
        const sig = signals.value.get(name)!;
        sig.data.push({ time: frame.timestamp, value });
        if (sig.data.length > 100) {
          sig.data = sig.data.slice(-100);
        }
      }
    }

    // Simulate bus load (random 15-45%)
    busStats.value.busLoad = 15 + Math.random() * 30;
  }

  function clearFrames() {
    frames.value = [];
    signals.value = new Map();
    busStats.value = {
      totalFrames: 0,
      rxCount: 0,
      txCount: 0,
      errorCount: 0,
      busLoad: 0,
      lastUpdate: Date.now()
    };
    captureStartTime.value = null;
    frameIdCounter = 0;
  }

  function loadMockDbc() {
    parseAndLoadDbc(DEFAULT_DBC_CONTENT);
  }

  function parseAndLoadDbc(text: string) {
    dbcMessages.value = parseDbc(text);
  }

  function generateMockFrame(): CanFrame {
    const messageIds = Array.from(dbcMessages.value.keys());
    const arbId = messageIds.length > 0
      ? messageIds[Math.floor(Math.random() * messageIds.length)]
      : 0x7DF;

    const msgDef = dbcMessages.value.get(arbId);

    // Generate realistic OBD-II values
    const rpm = Math.floor(800 + Math.random() * 5200);
    const speed = Math.floor(Math.random() * 120);
    const temp = Math.floor(70 + Math.random() * 35);
    const throttle = Math.floor(Math.random() * 100);
    const load = Math.floor(Math.random() * 100);

    // Encode values into bytes (simplified encoding for display)
    const rpmRaw = Math.round(rpm / 0.25);
    const rpmLow = rpmRaw & 0xFF;
    const rpmHigh = (rpmRaw >> 8) & 0xFF;
    const speedByte = speed & 0xFF;
    const tempByte = (temp + 40) & 0xFF;
    const throttleByte = Math.round(throttle / 0.392) & 0xFF;
    const loadByte = Math.round(load / 0.392) & 0xFF;

    const dataBytes = [rpmLow, rpmHigh, speedByte, tempByte, throttleByte, loadByte, 0x00, 0x00];
    const dataHex = dataBytes.map(b => b.toString(16).padStart(2, '0').toUpperCase()).join(' ');

    const frame: CanFrame = {
      id: `frame-${++frameIdCounter}`,
      timestamp: Date.now(),
      arbitrationId: arbId,
      dlc: 8,
      data: dataHex,
      decoded: {},
      direction: Math.random() > 0.3 ? 'RX' : 'TX'
    };

    if (msgDef) {
      frame.decoded = {
        EngineRPM: rpm,
        VehicleSpeed: speed,
        CoolantTemp: temp,
        ThrottlePosition: throttle,
        EngineLoad: load
      };
    }

    return frame;
  }

  function startCapture() {
    if (isCapturing.value) return;
    isCapturing.value = true;
    captureStartTime.value = Date.now();

    // Load mock DBC if not loaded
    if (dbcMessages.value.size === 0) {
      loadMockDbc();
    }

    pollInterval.value = window.setInterval(() => {
      const frame = generateMockFrame();
      addFrame(frame);
    }, 200);
  }

  function stopCapture() {
    isCapturing.value = false;
    if (pollInterval.value !== null) {
      clearInterval(pollInterval.value);
      pollInterval.value = null;
    }
  }

  function decodeFrame(frame: CanFrame): Record<string, number> {
    const msgDef = dbcMessages.value.get(frame.arbitrationId);
    if (!msgDef) return {};
    return decodeCanFrame(frame, msgDef);
  }

  function exportFrames(): string {
    const header = 'Timestamp,Direction,CAN_ID,DLC,Data,Decoded\n';
    const rows = frames.value.map(f => {
      const decodedStr = Object.entries(f.decoded)
        .map(([k, v]) => `${k}=${v}`)
        .join('; ');
      return `${f.timestamp},${f.direction},0x${f.arbitrationId.toString(16).toUpperCase()},${f.dlc},"${f.data}","${decodedStr}"`;
    }).join('\n');
    return header + rows;
  }

  function getSignalNormalRange(signalName: string): { min: number; max: number; unit: string } | null {
    const normalRanges: Record<string, { min: number; max: number; unit: string }> = {
      EngineRPM: { min: 600, max: 6000, unit: 'rpm' },
      VehicleSpeed: { min: 0, max: 180, unit: 'km/h' },
      CoolantTemp: { min: 70, max: 105, unit: 'degC' },
      ThrottlePosition: { min: 0, max: 100, unit: '%' },
      EngineLoad: { min: 0, max: 85, unit: '%' }
    };
    return normalRanges[signalName] || null;
  }

  function isSignalAbnormal(signalName: string, value: number): boolean {
    const range = getSignalNormalRange(signalName);
    if (!range) return false;
    return value < range.min || value > range.max;
  }

  function calculateSignalStats(): SignalStats[] {
    const stats: SignalStats[] = [];

    for (const [name, sigData] of signals.value.entries()) {
      if (sigData.data.length === 0) continue;

      const values = sigData.data.map(d => d.value);
      const avgValue = values.reduce((a, b) => a + b, 0) / values.length;
      const minValue = Math.min(...values);
      const maxValue = Math.max(...values);
      const latestValue = values[values.length - 1];
      const abnormalCount = values.filter(v => isSignalAbnormal(name, v)).length;
      const abnormalRate = values.length > 0 ? abnormalCount / values.length : 0;

      const range = getSignalNormalRange(name);

      stats.push({
        name,
        unit: range?.unit || '',
        avgValue: Math.round(avgValue * 100) / 100,
        minValue: Math.round(minValue * 100) / 100,
        maxValue: Math.round(maxValue * 100) / 100,
        latestValue: Math.round(latestValue * 100) / 100,
        sampleCount: values.length,
        abnormalCount,
        abnormalRate: Math.round(abnormalRate * 10000) / 100
      });
    }

    return stats;
  }

  function createMaintenanceSnapshot(name: string, description: string, type: 'before' | 'after'): MaintenanceRecord {
    const now = Date.now();
    const record: MaintenanceRecord = {
      id: `maint-${now}-${Math.random().toString(36).substr(2, 9)}`,
      name,
      description,
      timestamp: now,
      type,
      signalStats: calculateSignalStats(),
      frameCount: frames.value.length,
      duration: captureStartTime.value ? now - captureStartTime.value : 0
    };

    maintenanceRecords.value.push(record);
    return record;
  }

  function deleteMaintenanceRecord(recordId: string) {
    const index = maintenanceRecords.value.findIndex(r => r.id === recordId);
    if (index !== -1) {
      maintenanceRecords.value.splice(index, 1);
    }
  }

  function generateComparisonReport(
    beforeRecord: MaintenanceRecord,
    afterRecord: MaintenanceRecord,
    reportName: string
  ): MaintenanceReport {
    const signalComparisons: SignalComparison[] = [];
    const resolvedAnomalies: string[] = [];
    const improvedSignals: string[] = [];
    const worsenedSignals: string[] = [];
    const stableSignals: string[] = [];
    const attentionNeeded: { signal: string; issue: string; severity: 'low' | 'medium' | 'high' }[] = [];
    const recommendations: string[] = [];

    const beforeStatsMap = new Map(beforeRecord.signalStats.map(s => [s.name, s]));
    const afterStatsMap = new Map(afterRecord.signalStats.map(s => [s.name, s]));

    for (const [name, afterStats] of afterStatsMap.entries()) {
      const beforeStats = beforeStatsMap.get(name);
      if (!beforeStats) continue;

      const beforeAvg = beforeStats.avgValue;
      const afterAvg = afterStats.avgValue;
      const changePercent = beforeAvg !== 0 ? ((afterAvg - beforeAvg) / Math.abs(beforeAvg)) * 100 : 0;

      let status: 'improved' | 'worsened' | 'stable' | 'resolved' = 'stable';
      let description = '';

      const beforeHadAnomaly = beforeStats.abnormalRate > 0;
      const afterHasAnomaly = afterStats.abnormalRate > 0;

      if (beforeHadAnomaly && !afterHasAnomaly) {
        status = 'resolved';
        description = `${name} 异常已完全消除，异常率从 ${beforeStats.abnormalRate}% 降至 0%`;
        resolvedAnomalies.push(name);
      } else if (beforeHadAnomaly && afterHasAnomaly) {
        if (afterStats.abnormalRate < beforeStats.abnormalRate * 0.7) {
          status = 'improved';
          description = `${name} 异常情况改善，异常率从 ${beforeStats.abnormalRate}% 降至 ${afterStats.abnormalRate}%`;
          improvedSignals.push(name);
        } else if (afterStats.abnormalRate > beforeStats.abnormalRate * 1.3) {
          status = 'worsened';
          description = `${name} 异常情况恶化，异常率从 ${beforeStats.abnormalRate}% 升至 ${afterStats.abnormalRate}%`;
          worsenedSignals.push(name);
        }
      } else if (!beforeHadAnomaly && afterHasAnomaly) {
        status = 'worsened';
        description = `${name} 出现新异常，异常率 ${afterStats.abnormalRate}%`;
        worsenedSignals.push(name);
      } else {
        const absChange = Math.abs(changePercent);
        if (absChange > 15) {
          status = changePercent < 0 ? 'improved' : 'worsened';
          description = `${name} ${changePercent > 0 ? '上升' : '下降'} ${absChange.toFixed(1)}%`;
          if (changePercent > 0) worsenedSignals.push(name);
          else improvedSignals.push(name);
        } else {
          description = `${name} 保持稳定，变化 ${changePercent.toFixed(1)}%`;
          stableSignals.push(name);
        }
      }

      if (afterHasAnomaly) {
        const range = getSignalNormalRange(name);
        let severity: 'low' | 'medium' | 'high' = 'low';
        let issue = '';

        if (range) {
          if (afterStats.maxValue > range.max * 1.2 || afterStats.minValue < range.min * 0.8) {
            severity = 'high';
            issue = `${name} 严重超出正常范围 [${range.min}-${range.max} ${range.unit}]，实测 ${afterStats.minValue}-${afterStats.maxValue} ${afterStats.unit}`;
          } else if (afterStats.abnormalRate > 20) {
            severity = 'high';
            issue = `${name} 异常率高达 ${afterStats.abnormalRate}%，需重点关注`;
          } else if (afterStats.abnormalRate > 5) {
            severity = 'medium';
            issue = `${name} 存在偶发异常，异常率 ${afterStats.abnormalRate}%`;
          } else {
            severity = 'low';
            issue = `${name} 轻微异常，建议持续观察`;
          }
        } else {
          issue = `${name} 异常率 ${afterStats.abnormalRate}%`;
        }

        attentionNeeded.push({ signal: name, issue, severity });
      }

      signalComparisons.push({
        name,
        unit: afterStats.unit,
        beforeAvg: beforeStats.avgValue,
        afterAvg: afterStats.avgValue,
        changePercent: Math.round(changePercent * 100) / 100,
        beforeAbnormalRate: beforeStats.abnormalRate,
        afterAbnormalRate: afterStats.abnormalRate,
        status,
        description
      });
    }

    if (worsenedSignals.length > 0) {
      recommendations.push(`建议对以下信号进行进一步检查：${worsenedSignals.join('、')}`);
    }
    if (attentionNeeded.some(a => a.severity === 'high')) {
      recommendations.push('存在高优先级异常信号，建议立即进行专业诊断');
    }
    if (resolvedAnomalies.length > 0) {
      recommendations.push(`保养效果良好，以下异常已解决：${resolvedAnomalies.join('、')}`);
    }
    if (improvedSignals.length > 0) {
      recommendations.push(`以下信号有所改善，继续保持观察：${improvedSignals.join('、')}`);
    }
    if (stableSignals.length === signalComparisons.length) {
      recommendations.push('所有信号运行稳定，车辆状态良好');
    }

    let overallAssessment = '';
    const totalSignals = signalComparisons.length;
    const resolvedRate = totalSignals > 0 ? resolvedAnomalies.length / totalSignals : 0;
    const improvedRate = totalSignals > 0 ? improvedSignals.length / totalSignals : 0;
    const worsenedRate = totalSignals > 0 ? worsenedSignals.length / totalSignals : 0;
    const highSeverityCount = attentionNeeded.filter(a => a.severity === 'high').length;

    if (highSeverityCount > 0) {
      overallAssessment = '保养后仍存在严重异常，建议立即进行专业检修';
    } else if (worsenedRate > 0.3) {
      overallAssessment = '保养效果未达预期，多项指标出现恶化，需要进一步检查';
    } else if (resolvedRate + improvedRate > 0.5) {
      overallAssessment = '保养效果显著，多项异常已解决或改善，车辆状态良好';
    } else if (worsenedRate === 0) {
      overallAssessment = '保养效果稳定，所有信号正常运行';
    } else {
      overallAssessment = '保养有一定效果，但仍有部分信号需要关注';
    }

    const report: MaintenanceReport = {
      id: `report-${Date.now()}-${Math.random().toString(36).substr(2, 9)}`,
      name: reportName,
      createdAt: Date.now(),
      beforeRecord,
      afterRecord,
      signalComparisons,
      resolvedAnomalies,
      improvedSignals,
      worsenedSignals,
      stableSignals,
      attentionNeeded,
      overallAssessment,
      recommendations
    };

    maintenanceReports.value.push(report);
    return report;
  }

  function deleteMaintenanceReport(reportId: string) {
    const index = maintenanceReports.value.findIndex(r => r.id === reportId);
    if (index !== -1) {
      maintenanceReports.value.splice(index, 1);
    }
  }

  function exportMaintenanceReport(report: MaintenanceReport): string {
    const formatDate = (ts: number) => new Date(ts).toLocaleString('zh-CN');

    let csv = `保养对比报告: ${report.name}\n`;
    csv += `生成时间: ${formatDate(report.createdAt)}\n\n`;
    csv += `整体评估: ${report.overallAssessment}\n\n`;

    csv += `=== 保养前数据 (${report.beforeRecord.name}) ===\n`;
    csv += `记录时间: ${formatDate(report.beforeRecord.timestamp)}\n`;
    csv += `数据帧数: ${report.beforeRecord.frameCount}\n\n`;
    csv += `信号,单位,平均值,最小值,最大值,异常率\n`;
    for (const s of report.beforeRecord.signalStats) {
      csv += `${s.name},${s.unit},${s.avgValue},${s.minValue},${s.maxValue},${s.abnormalRate}%\n`;
    }

    csv += `\n=== 保养后数据 (${report.afterRecord.name}) ===\n`;
    csv += `记录时间: ${formatDate(report.afterRecord.timestamp)}\n`;
    csv += `数据帧数: ${report.afterRecord.frameCount}\n\n`;
    csv += `信号,单位,平均值,最小值,最大值,异常率\n`;
    for (const s of report.afterRecord.signalStats) {
      csv += `${s.name},${s.unit},${s.avgValue},${s.minValue},${s.maxValue},${s.abnormalRate}%\n`;
    }

    csv += `\n=== 信号对比分析 ===\n`;
    csv += `信号,状态,保养前均值,保养后均值,变化率,保养前异常率,保养后异常率\n`;
    for (const c of report.signalComparisons) {
      csv += `${c.name},${c.status},${c.beforeAvg},${c.afterAvg},${c.changePercent}%,${c.beforeAbnormalRate}%,${c.afterAbnormalRate}%\n`;
    }

    csv += `\n=== 摘要 ===\n`;
    csv += `已解决异常: ${report.resolvedAnomalies.length > 0 ? report.resolvedAnomalies.join('、') : '无'}\n`;
    csv += `改善信号: ${report.improvedSignals.length > 0 ? report.improvedSignals.join('、') : '无'}\n`;
    csv += `恶化信号: ${report.worsenedSignals.length > 0 ? report.worsenedSignals.join('、') : '无'}\n`;
    csv += `稳定信号: ${report.stableSignals.length > 0 ? report.stableSignals.join('、') : '无'}\n\n`;

    csv += `=== 需要关注的问题 ===\n`;
    if (report.attentionNeeded.length === 0) {
      csv += `无\n`;
    } else {
      csv += `信号,严重程度,问题描述\n`;
      for (const a of report.attentionNeeded) {
        csv += `${a.signal},${a.severity},"${a.issue}"\n`;
      }
    }

    csv += `\n=== 建议 ===\n`;
    for (const rec of report.recommendations) {
      csv += `- ${rec}\n`;
    }

    return csv;
  }

  return {
    frames,
    signals,
    dbcMessages,
    filterId,
    filterText,
    busStats,
    isCapturing,
    filteredFrames,
    busLoadPercent,
    maintenanceRecords,
    maintenanceReports,
    captureStartTime,
    addFrame,
    clearFrames,
    loadMockDbc,
    parseAndLoadDbc,
    startCapture,
    stopCapture,
    decodeFrame,
    exportFrames,
    calculateSignalStats,
    createMaintenanceSnapshot,
    deleteMaintenanceRecord,
    generateComparisonReport,
    deleteMaintenanceReport,
    exportMaintenanceReport,
    isSignalAbnormal,
    getSignalNormalRange
  };
});
