<script setup lang="ts">
import { ref, computed } from 'vue';
import { useCanBusStore } from '../store/canbus';
import type { MaintenanceRecord, MaintenanceReport } from '../types';

const store = useCanBusStore();

const showSnapshotDialog = ref(false);
const snapshotType = ref<'before' | 'after'>('before');
const snapshotName = ref('');
const snapshotDescription = ref('');

const showReportDialog = ref(false);
const selectedBeforeId = ref('');
const selectedAfterId = ref('');
const reportName = ref('');

const selectedReport = ref<MaintenanceReport | null>(null);

const beforeRecords = computed(() =>
  store.maintenanceRecords.filter(r => r.type === 'before')
);

const afterRecords = computed(() =>
  store.maintenanceRecords.filter(r => r.type === 'after')
);

function formatDate(ts: number): string {
  return new Date(ts).toLocaleString('zh-CN');
}

function formatDuration(ms: number): string {
  const seconds = Math.floor(ms / 1000);
  const minutes = Math.floor(seconds / 60);
  const remainingSeconds = seconds % 60;
  if (minutes > 0) {
    return `${minutes}分${remainingSeconds}秒`;
  }
  return `${remainingSeconds}秒`;
}

function openSnapshotDialog(type: 'before' | 'after') {
  if (store.signals.size === 0) {
    alert('请先开始捕获数据，确保有信号数据后再创建快照');
    return;
  }
  snapshotType.value = type;
  snapshotName.value = type === 'before' ? '保养前检测' : '保养后检测';
  snapshotDescription.value = '';
  showSnapshotDialog.value = true;
}

function createSnapshot() {
  if (!snapshotName.value.trim()) {
    alert('请输入快照名称');
    return;
  }
  store.createMaintenanceSnapshot(
    snapshotName.value.trim(),
    snapshotDescription.value.trim(),
    snapshotType.value
  );
  showSnapshotDialog.value = false;
}

function deleteRecord(recordId: string) {
  if (confirm('确定要删除这条保养记录吗？')) {
    store.deleteMaintenanceRecord(recordId);
  }
}

function openReportDialog() {
  if (beforeRecords.value.length === 0 || afterRecords.value.length === 0) {
    alert('请先创建保养前和保养后的快照记录');
    return;
  }
  selectedBeforeId.value = beforeRecords.value[0]?.id || '';
  selectedAfterId.value = afterRecords.value[0]?.id || '';
  reportName.value = `保养对比报告-${new Date().toLocaleDateString('zh-CN')}`;
  showReportDialog.value = true;
}

function generateReport() {
  const beforeRecord = store.maintenanceRecords.find(r => r.id === selectedBeforeId.value);
  const afterRecord = store.maintenanceRecords.find(r => r.id === selectedAfterId.value);

  if (!beforeRecord || !afterRecord) {
    alert('请选择有效的保养记录');
    return;
  }

  const report = store.generateComparisonReport(
    beforeRecord,
    afterRecord,
    reportName.value.trim() || '保养对比报告'
  );
  showReportDialog.value = false;
  selectedReport.value = report;
}

function viewReport(report: MaintenanceReport) {
  selectedReport.value = report;
}

function closeReport() {
  selectedReport.value = null;
}

function deleteReport(reportId: string) {
  if (confirm('确定要删除这份报告吗？')) {
    store.deleteMaintenanceReport(reportId);
  }
}

function exportReport(report: MaintenanceReport) {
  const csv = store.exportMaintenanceReport(report);
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `maintenance_report_${report.name.replace(/\s/g, '_')}_${Date.now()}.csv`;
  a.click();
  URL.revokeObjectURL(url);
}

function getStatusColor(status: string): string {
  switch (status) {
    case 'resolved': return 'text-green-400';
    case 'improved': return 'text-cyan-400';
    case 'worsened': return 'text-red-400';
    default: return 'text-gray-400';
  }
}

function getStatusText(status: string): string {
  switch (status) {
    case 'resolved': return '已解决';
    case 'improved': return '已改善';
    case 'worsened': return '已恶化';
    default: return '稳定';
  }
}

function getSeverityColor(severity: string): string {
  switch (severity) {
    case 'high': return 'bg-red-900/30 border-red-500 text-red-300';
    case 'medium': return 'bg-yellow-900/30 border-yellow-500 text-yellow-300';
    default: return 'bg-blue-900/30 border-blue-500 text-blue-300';
  }
}

function getSeverityText(severity: string): string {
  switch (severity) {
    case 'high': return '高';
    case 'medium': return '中';
    default: return '低';
  }
}
</script>

<template>
  <div class="h-full flex flex-col bg-gray-900 text-gray-100">
    <div v-if="!selectedReport" class="flex-1 flex flex-col overflow-hidden">
      <div class="px-4 py-3 bg-gray-800 border-b border-gray-700 flex items-center justify-between shrink-0">
        <h2 class="text-base font-semibold">保养对比报告</h2>
        <div class="flex gap-2">
          <button
            @click="openSnapshotDialog('before')"
            class="px-3 py-1.5 bg-orange-600 hover:bg-orange-700 text-white text-sm rounded transition-colors"
          >
            保养前快照
          </button>
          <button
            @click="openSnapshotDialog('after')"
            class="px-3 py-1.5 bg-green-600 hover:bg-green-700 text-white text-sm rounded transition-colors"
          >
            保养后快照
          </button>
          <button
            @click="openReportDialog"
            class="px-3 py-1.5 bg-cyan-600 hover:bg-cyan-700 text-white text-sm rounded transition-colors"
          >
            生成报告
          </button>
        </div>
      </div>

      <div class="flex-1 overflow-auto p-4 space-y-6">
        <div>
          <h3 class="text-sm font-medium text-gray-300 mb-3">保养记录</h3>
          <div class="grid grid-cols-2 gap-3">
            <div>
              <div class="text-xs text-orange-400 mb-2">保养前 ({{ beforeRecords.length }})</div>
              <div v-if="beforeRecords.length === 0" class="text-sm text-gray-500 bg-gray-800 rounded p-3 text-center">
                暂无记录
              </div>
              <div v-else class="space-y-2">
                <div
                  v-for="record in beforeRecords"
                  :key="record.id"
                  class="bg-gray-800 rounded p-3 border border-gray-700"
                >
                  <div class="flex justify-between items-start">
                    <div>
                      <div class="font-medium text-sm">{{ record.name }}</div>
                      <div class="text-xs text-gray-400 mt-1">{{ formatDate(record.timestamp) }}</div>
                      <div class="text-xs text-gray-500 mt-1">
                        {{ record.frameCount }} 帧 · 数据时长 {{ formatDuration(record.duration) }}
                      </div>
                    </div>
                    <button
                      @click="deleteRecord(record.id)"
                      class="text-gray-500 hover:text-red-400 transition-colors"
                    >
                      <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16" />
                      </svg>
                    </button>
                  </div>
                  <div v-if="record.description" class="text-xs text-gray-500 mt-2">
                    {{ record.description }}
                  </div>
                  <div class="mt-2 flex flex-wrap gap-1">
                    <span
                      v-for="stat in record.signalStats.slice(0, 3)"
                      :key="stat.name"
                      class="text-xs px-1.5 py-0.5 rounded"
                      :class="stat.abnormalRate > 0 ? 'bg-red-900/30 text-red-400' : 'bg-green-900/30 text-green-400'"
                    >
                      {{ stat.name }}: {{ stat.avgValue }}{{ stat.unit }}
                    </span>
                  </div>
                </div>
              </div>
            </div>

            <div>
              <div class="text-xs text-green-400 mb-2">保养后 ({{ afterRecords.length }})</div>
              <div v-if="afterRecords.length === 0" class="text-sm text-gray-500 bg-gray-800 rounded p-3 text-center">
                暂无记录
              </div>
              <div v-else class="space-y-2">
                <div
                  v-for="record in afterRecords"
                  :key="record.id"
                  class="bg-gray-800 rounded p-3 border border-gray-700"
                >
                  <div class="flex justify-between items-start">
                    <div>
                      <div class="font-medium text-sm">{{ record.name }}</div>
                      <div class="text-xs text-gray-400 mt-1">{{ formatDate(record.timestamp) }}</div>
                      <div class="text-xs text-gray-500 mt-1">
                        {{ record.frameCount }} 帧 · 数据时长 {{ formatDuration(record.duration) }}
                      </div>
                    </div>
                    <button
                      @click="deleteRecord(record.id)"
                      class="text-gray-500 hover:text-red-400 transition-colors"
                    >
                      <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16" />
                      </svg>
                    </button>
                  </div>
                  <div v-if="record.description" class="text-xs text-gray-500 mt-2">
                    {{ record.description }}
                  </div>
                  <div class="mt-2 flex flex-wrap gap-1">
                    <span
                      v-for="stat in record.signalStats.slice(0, 3)"
                      :key="stat.name"
                      class="text-xs px-1.5 py-0.5 rounded"
                      :class="stat.abnormalRate > 0 ? 'bg-red-900/30 text-red-400' : 'bg-green-900/30 text-green-400'"
                    >
                      {{ stat.name }}: {{ stat.avgValue }}{{ stat.unit }}
                    </span>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div>
          <h3 class="text-sm font-medium text-gray-300 mb-3">历史报告 ({{ store.maintenanceReports.length }})</h3>
          <div v-if="store.maintenanceReports.length === 0" class="text-sm text-gray-500 bg-gray-800 rounded p-4 text-center">
            暂无报告，请先创建保养前后快照，然后生成对比报告
          </div>
          <div v-else class="grid gap-2">
            <div
              v-for="report in store.maintenanceReports"
              :key="report.id"
              class="bg-gray-800 rounded p-3 border border-gray-700"
            >
              <div class="flex justify-between items-start">
                <div class="flex-1">
                  <div class="font-medium text-sm">{{ report.name }}</div>
                  <div class="text-xs text-gray-400 mt-1">{{ formatDate(report.createdAt) }}</div>
                  <div class="mt-2 flex flex-wrap gap-2">
                    <span class="text-xs px-2 py-0.5 rounded bg-green-900/30 text-green-400">
                      解决: {{ report.resolvedAnomalies.length }}
                    </span>
                    <span class="text-xs px-2 py-0.5 rounded bg-cyan-900/30 text-cyan-400">
                      改善: {{ report.improvedSignals.length }}
                    </span>
                    <span class="text-xs px-2 py-0.5 rounded bg-red-900/30 text-red-400">
                      恶化: {{ report.worsenedSignals.length }}
                    </span>
                    <span class="text-xs px-2 py-0.5 rounded bg-gray-700 text-gray-400">
                      稳定: {{ report.stableSignals.length }}
                    </span>
                  </div>
                  <div class="text-xs text-gray-500 mt-2 line-clamp-2">{{ report.overallAssessment }}</div>
                </div>
                <div class="flex gap-1 ml-3">
                  <button
                    @click="exportReport(report)"
                    class="p-1.5 text-gray-400 hover:text-cyan-400 transition-colors rounded"
                    title="导出报告"
                  >
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 16v1a3 3 0 003 3h10a3 3 0 003-3v-1m-4-4l-4 4m0 0l-4-4m4 4V4" />
                    </svg>
                  </button>
                  <button
                    @click="viewReport(report)"
                    class="p-1.5 text-gray-400 hover:text-blue-400 transition-colors rounded"
                    title="查看报告"
                  >
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z" />
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z" />
                    </svg>
                  </button>
                  <button
                    @click="deleteReport(report.id)"
                    class="p-1.5 text-gray-400 hover:text-red-400 transition-colors rounded"
                    title="删除报告"
                  >
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16" />
                    </svg>
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div v-else class="flex-1 flex flex-col overflow-hidden">
      <div class="px-4 py-3 bg-gray-800 border-b border-gray-700 flex items-center justify-between shrink-0">
        <div class="flex items-center gap-2">
          <button
            @click="closeReport"
            class="p-1.5 text-gray-400 hover:text-white transition-colors rounded"
          >
            <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 19l-7-7 7-7" />
            </svg>
          </button>
          <h2 class="text-base font-semibold">{{ selectedReport.name }}</h2>
        </div>
        <div class="flex gap-2">
          <button
            @click="exportReport(selectedReport)"
            class="px-3 py-1.5 bg-gray-700 hover:bg-gray-600 text-gray-200 text-sm rounded transition-colors border border-gray-600"
          >
            导出CSV
          </button>
        </div>
      </div>

      <div class="flex-1 overflow-auto p-4 space-y-4">
        <div class="bg-gray-800 rounded p-4 border border-gray-700">
          <div class="flex items-center gap-2 mb-3">
            <svg class="w-5 h-5 text-cyan-400" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
            </svg>
            <span class="font-medium">整体评估</span>
          </div>
          <p class="text-sm text-gray-300">{{ selectedReport.overallAssessment }}</p>
        </div>

        <div class="grid grid-cols-4 gap-3">
          <div class="bg-green-900/30 border border-green-700 rounded p-3 text-center">
            <div class="text-2xl font-bold text-green-400">{{ selectedReport.resolvedAnomalies.length }}</div>
            <div class="text-xs text-green-500">已解决异常</div>
          </div>
          <div class="bg-cyan-900/30 border border-cyan-700 rounded p-3 text-center">
            <div class="text-2xl font-bold text-cyan-400">{{ selectedReport.improvedSignals.length }}</div>
            <div class="text-xs text-cyan-500">改善信号</div>
          </div>
          <div class="bg-red-900/30 border border-red-700 rounded p-3 text-center">
            <div class="text-2xl font-bold text-red-400">{{ selectedReport.worsenedSignals.length }}</div>
            <div class="text-xs text-red-500">恶化信号</div>
          </div>
          <div class="bg-gray-700/50 border border-gray-600 rounded p-3 text-center">
            <div class="text-2xl font-bold text-gray-400">{{ selectedReport.stableSignals.length }}</div>
            <div class="text-xs text-gray-500">稳定信号</div>
          </div>
        </div>

        <div class="bg-gray-800 rounded border border-gray-700 overflow-hidden">
          <div class="px-4 py-3 bg-gray-750 border-b border-gray-700 font-medium text-sm">
            信号对比分析
          </div>
          <div class="overflow-x-auto">
            <table class="w-full text-sm">
              <thead class="bg-gray-750">
                <tr class="text-xs text-gray-400">
                  <th class="px-4 py-2 text-left font-medium">信号</th>
                  <th class="px-4 py-2 text-left font-medium">状态</th>
                  <th class="px-4 py-2 text-right font-medium">保养前均值</th>
                  <th class="px-4 py-2 text-right font-medium">保养后均值</th>
                  <th class="px-4 py-2 text-right font-medium">变化率</th>
                  <th class="px-4 py-2 text-right font-medium">保养前异常率</th>
                  <th class="px-4 py-2 text-right font-medium">保养后异常率</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-gray-700">
                <tr v-for="comp in selectedReport.signalComparisons" :key="comp.name" class="hover:bg-gray-750">
                  <td class="px-4 py-2 font-medium">{{ comp.name }}</td>
                  <td class="px-4 py-2">
                    <span class="text-xs px-2 py-0.5 rounded font-medium" :class="getStatusColor(comp.status)">
                      {{ getStatusText(comp.status) }}
                    </span>
                  </td>
                  <td class="px-4 py-2 text-right">{{ comp.beforeAvg }}{{ comp.unit }}</td>
                  <td class="px-4 py-2 text-right">{{ comp.afterAvg }}{{ comp.unit }}</td>
                  <td class="px-4 py-2 text-right" :class="comp.changePercent > 0 ? 'text-red-400' : comp.changePercent < 0 ? 'text-green-400' : 'text-gray-400'">
                    {{ comp.changePercent > 0 ? '+' : '' }}{{ comp.changePercent.toFixed(1) }}%
                  </td>
                  <td class="px-4 py-2 text-right" :class="comp.beforeAbnormalRate > 0 ? 'text-red-400' : 'text-green-400'">
                    {{ comp.beforeAbnormalRate }}%
                  </td>
                  <td class="px-4 py-2 text-right" :class="comp.afterAbnormalRate > 0 ? 'text-red-400' : 'text-green-400'">
                    {{ comp.afterAbnormalRate }}%
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>

        <div v-if="selectedReport.attentionNeeded.length > 0" class="bg-gray-800 rounded border border-gray-700 overflow-hidden">
          <div class="px-4 py-3 bg-gray-750 border-b border-gray-700 font-medium text-sm flex items-center gap-2">
            <svg class="w-4 h-4 text-yellow-400" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
            </svg>
            仍需关注的问题 ({{ selectedReport.attentionNeeded.length }})
          </div>
          <div class="p-4 space-y-2">
            <div
              v-for="item in selectedReport.attentionNeeded"
              :key="item.signal"
              class="p-3 rounded border-l-4"
              :class="getSeverityColor(item.severity)"
            >
              <div class="flex items-center gap-2 mb-1">
                <span class="font-medium">{{ item.signal }}</span>
                <span class="text-xs px-1.5 py-0.5 rounded bg-gray-800/50">
                  严重程度: {{ getSeverityText(item.severity) }}
                </span>
              </div>
              <p class="text-xs opacity-80">{{ item.issue }}</p>
            </div>
          </div>
        </div>

        <div class="bg-gray-800 rounded border border-gray-700 overflow-hidden">
          <div class="px-4 py-3 bg-gray-750 border-b border-gray-700 font-medium text-sm flex items-center gap-2">
            <svg class="w-4 h-4 text-cyan-400" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9.663 17h4.673M12 3v1m6.364 1.636l-.707.707M21 12h-1M4 12H3m3.343-5.657l-.707-.707m2.828 9.9a5 5 0 117.072 0l-.548.547A3.374 3.374 0 0014 18.469V19a2 2 0 11-4 0v-.531c0-.895-.356-1.754-.988-2.386l-.548-.547z" />
            </svg>
            建议
          </div>
          <div class="p-4">
            <ul class="space-y-2 text-sm text-gray-300">
              <li v-for="(rec, index) in selectedReport.recommendations" :key="index" class="flex items-start gap-2">
                <span class="text-cyan-400 mt-0.5">•</span>
                <span>{{ rec }}</span>
              </li>
            </ul>
          </div>
        </div>

        <div class="bg-gray-800 rounded border border-gray-700 overflow-hidden">
          <div class="px-4 py-3 bg-gray-750 border-b border-gray-700 font-medium text-sm">
            详细信息
          </div>
          <div class="p-4 text-xs text-gray-400 space-y-1">
            <p>报告生成时间: {{ formatDate(selectedReport.createdAt) }}</p>
            <p>保养前: {{ selectedReport.beforeRecord.name }} ({{ formatDate(selectedReport.beforeRecord.timestamp) }}, {{ selectedReport.beforeRecord.frameCount }} 帧)</p>
            <p>保养后: {{ selectedReport.afterRecord.name }} ({{ formatDate(selectedReport.afterRecord.timestamp) }}, {{ selectedReport.afterRecord.frameCount }} 帧)</p>
          </div>
        </div>
      </div>
    </div>

    <div v-if="showSnapshotDialog" class="fixed inset-0 bg-black/50 flex items-center justify-center z-50" @click.self="showSnapshotDialog = false">
      <div class="bg-gray-800 rounded-lg border border-gray-700 w-full max-w-md p-6">
        <h3 class="text-lg font-semibold mb-4">
          创建{{ snapshotType === 'before' ? '保养前' : '保养后' }}快照
        </h3>
        <div class="space-y-4">
          <div>
            <label class="block text-sm text-gray-400 mb-1">快照名称</label>
            <input
              v-model="snapshotName"
              type="text"
              class="w-full px-3 py-2 bg-gray-900 border border-gray-600 rounded text-sm focus:outline-none focus:border-cyan-500"
              placeholder="请输入快照名称"
            />
          </div>
          <div>
            <label class="block text-sm text-gray-400 mb-1">备注说明 (可选)</label>
            <textarea
              v-model="snapshotDescription"
              class="w-full px-3 py-2 bg-gray-900 border border-gray-600 rounded text-sm focus:outline-none focus:border-cyan-500 resize-none"
              rows="3"
              placeholder="记录当前里程、保养项目等信息"
            />
          </div>
          <div class="text-xs text-gray-500">
            将捕获当前 {{ store.signals.size }} 个信号的统计数据作为{{ snapshotType === 'before' ? '保养前' : '保养后' }}基准
          </div>
        </div>
        <div class="flex justify-end gap-2 mt-6">
          <button
            @click="showSnapshotDialog = false"
            class="px-4 py-2 bg-gray-700 hover:bg-gray-600 text-gray-200 text-sm rounded transition-colors"
          >
            取消
          </button>
          <button
            @click="createSnapshot"
            class="px-4 py-2 text-sm rounded transition-colors text-white"
            :class="snapshotType === 'before' ? 'bg-orange-600 hover:bg-orange-700' : 'bg-green-600 hover:bg-green-700'"
          >
            创建快照
          </button>
        </div>
      </div>
    </div>

    <div v-if="showReportDialog" class="fixed inset-0 bg-black/50 flex items-center justify-center z-50" @click.self="showReportDialog = false">
      <div class="bg-gray-800 rounded-lg border border-gray-700 w-full max-w-md p-6">
        <h3 class="text-lg font-semibold mb-4">生成保养对比报告</h3>
        <div class="space-y-4">
          <div>
            <label class="block text-sm text-gray-400 mb-1">报告名称</label>
            <input
              v-model="reportName"
              type="text"
              class="w-full px-3 py-2 bg-gray-900 border border-gray-600 rounded text-sm focus:outline-none focus:border-cyan-500"
              placeholder="请输入报告名称"
            />
          </div>
          <div>
            <label class="block text-sm text-gray-400 mb-1">保养前记录</label>
            <select
              v-model="selectedBeforeId"
              class="w-full px-3 py-2 bg-gray-900 border border-gray-600 rounded text-sm focus:outline-none focus:border-cyan-500"
            >
              <option v-for="record in beforeRecords" :key="record.id" :value="record.id">
                {{ record.name }} ({{ formatDate(record.timestamp) }})
              </option>
            </select>
          </div>
          <div>
            <label class="block text-sm text-gray-400 mb-1">保养后记录</label>
            <select
              v-model="selectedAfterId"
              class="w-full px-3 py-2 bg-gray-900 border border-gray-600 rounded text-sm focus:outline-none focus:border-cyan-500"
            >
              <option v-for="record in afterRecords" :key="record.id" :value="record.id">
                {{ record.name }} ({{ formatDate(record.timestamp) }})
              </option>
            </select>
          </div>
        </div>
        <div class="flex justify-end gap-2 mt-6">
          <button
            @click="showReportDialog = false"
            class="px-4 py-2 bg-gray-700 hover:bg-gray-600 text-gray-200 text-sm rounded transition-colors"
          >
            取消
          </button>
          <button
            @click="generateReport"
            class="px-4 py-2 bg-cyan-600 hover:bg-cyan-700 text-white text-sm rounded transition-colors"
          >
            生成报告
          </button>
        </div>
      </div>
    </div>
  </div>
</template>
