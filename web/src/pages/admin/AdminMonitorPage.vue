<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import VChart from 'vue-echarts';
import { use } from 'echarts/core';
import { CanvasRenderer } from 'echarts/renderers';
import { LineChart } from 'echarts/charts';
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components';
import { monitorApi } from '@/api/services';
import type {
  MonitorComponentHealth,
  MonitorHealthState,
  MonitorOverview,
  TraceEvent,
  TraceSummary,
} from '@/types/models';
import { formatDateTime, formatNumber } from '@/utils/format';

use([CanvasRenderer, LineChart, GridComponent, LegendComponent, TooltipComponent]);

const emptyOverview = (): MonitorOverview => ({
  available: false,
  message: '正在连接 Elasticsearch',
  clusterStatus: 'unknown',
  windowMinutes: 5,
  generatedAt: '',
  http: {
    requests: 0,
    failures: 0,
    failureRate: 0,
    averageDurationMs: 0,
    p95DurationMs: 0,
  },
  components: [],
  trend: [],
});

const overview = ref<MonitorOverview>(emptyOverview());
const traces = ref<TraceSummary[]>([]);
const traceTotal = ref(0);
const loading = ref(false);
const traceLoading = ref(false);
const detailLoading = ref(false);
const detailVisible = ref(false);
const selectedTraceId = ref('');
const traceEvents = ref<TraceEvent[]>([]);
const windowMinutes = ref(5);
const routeFilter = ref('');
const statusFilter = ref('');
const minDurationMs = ref<number | undefined>();
let refreshTimer: ReturnType<typeof setInterval> | undefined;

const componentMeta: Record<string, { title: string; short: string; color: string; description: string }> = {
  REDIS: { title: 'Redis', short: 'R', color: '#b8860b', description: '缓存、排行榜与秒杀 Lua' },
  MYSQL: { title: 'MySQL', short: 'M', color: '#2e6f95', description: 'Mapper 查询与事务写入' },
  RABBITMQ: { title: 'RabbitMQ', short: 'Q', color: '#b85c38', description: '消息发布、排队与异步消费' },
};

const healthMeta: Record<MonitorHealthState, { label: string; className: string }> = {
  HEALTHY: { label: '运行正常', className: 'is-healthy' },
  DEGRADED: { label: '性能下降', className: 'is-degraded' },
  UNHEALTHY: { label: '调用异常', className: 'is-unhealthy' },
  UNKNOWN: { label: '暂无调用', className: 'is-unknown' },
};

const componentCards = computed(() => {
  const healthMap = new Map(overview.value.components.map((item) => [item.component, item]));
  return ['REDIS', 'MYSQL', 'RABBITMQ'].map((component) =>
    healthMap.get(component as MonitorComponentHealth['component']) || {
      component: component as MonitorComponentHealth['component'],
      state: 'UNKNOWN' as MonitorHealthState,
      calls: 0,
      failures: 0,
      failureRate: 0,
      averageDurationMs: 0,
      p95DurationMs: 0,
    },
  );
});

const chartOption = computed(() => ({
  animationDuration: 380,
  color: ['#2e6f95', '#b85c38'],
  tooltip: {
    trigger: 'axis',
    backgroundColor: 'rgba(26, 26, 26, 0.92)',
    borderWidth: 0,
    textStyle: { color: '#fff' },
  },
  legend: {
    right: 8,
    top: 0,
    itemWidth: 18,
    textStyle: { color: '#6b6b6b' },
    data: ['请求量', '平均耗时'],
  },
  grid: { left: 12, right: 18, top: 46, bottom: 8, containLabel: true },
  xAxis: {
    type: 'category',
    boundaryGap: false,
    data: overview.value.trend.map((item) => formatTrendTime(item.time)),
    axisLine: { lineStyle: { color: '#e8e4df' } },
    axisTick: { show: false },
    axisLabel: { color: '#777', hideOverlap: true },
  },
  yAxis: [
    {
      type: 'value',
      name: '请求',
      minInterval: 1,
      splitLine: { lineStyle: { color: 'rgba(232, 228, 223, 0.65)' } },
      axisLabel: { color: '#777' },
    },
    {
      type: 'value',
      name: 'ms',
      splitLine: { show: false },
      axisLabel: { color: '#777' },
    },
  ],
  series: [
    {
      name: '请求量',
      type: 'line',
      smooth: 0.28,
      symbol: 'circle',
      symbolSize: 6,
      lineStyle: { width: 2 },
      areaStyle: { color: 'rgba(46, 111, 149, 0.10)' },
      data: overview.value.trend.map((item) => item.requests),
    },
    {
      name: '平均耗时',
      type: 'line',
      yAxisIndex: 1,
      smooth: 0.28,
      symbol: 'none',
      lineStyle: { width: 2 },
      data: overview.value.trend.map((item) => item.averageDurationMs),
    },
  ],
}));

const detailRows = computed(() => {
  const byId = new Map(traceEvents.value.map((item) => [item.spanId, item]));
  const maxDuration = Math.max(1, ...traceEvents.value.map((item) => item.durationMs || 0));
  return traceEvents.value.map((event) => {
    let depth = 0;
    let parentId = event.parentSpanId;
    const visited = new Set<string>();
    while (parentId && byId.has(parentId) && !visited.has(parentId) && depth < 4) {
      visited.add(parentId);
      depth += 1;
      parentId = byId.get(parentId)?.parentSpanId;
    }
    return {
      ...event,
      depth,
      width: Math.max(5, Math.round(((event.durationMs || 0) / maxDuration) * 100)),
    };
  });
});

async function loadOverview() {
  overview.value = await monitorApi.getOverview(windowMinutes.value);
}

async function loadTraces() {
  traceLoading.value = true;
  try {
    const result = await monitorApi.listTraces({
      minutes: windowMinutes.value,
      size: 50,
      status: statusFilter.value || undefined,
      route: routeFilter.value.trim() || undefined,
      minDurationMs: minDurationMs.value || undefined,
    });
    traces.value = result.records;
    traceTotal.value = result.total;
  } catch {
    traces.value = [];
    traceTotal.value = 0;
  } finally {
    traceLoading.value = false;
  }
}

async function refreshAll() {
  if (loading.value) return;
  loading.value = true;
  try {
    await Promise.all([loadOverview(), loadTraces()]);
  } finally {
    loading.value = false;
  }
}

async function openTrace(row: TraceSummary) {
  selectedTraceId.value = row.traceId;
  detailVisible.value = true;
  detailLoading.value = true;
  traceEvents.value = [];
  try {
    traceEvents.value = await monitorApi.getTraceDetail(row.traceId);
  } finally {
    detailLoading.value = false;
  }
}

function resetFilters() {
  routeFilter.value = '';
  statusFilter.value = '';
  minDurationMs.value = undefined;
  loadTraces();
}

function statusInfo(state: string) {
  return healthMeta[state as MonitorHealthState] || healthMeta.UNKNOWN;
}

function formatDuration(value?: number) {
  if (!value) return '0 ms';
  if (value >= 1000) return `${(value / 1000).toFixed(2)} s`;
  return `${value.toFixed(value < 10 ? 2 : 0)} ms`;
}

function formatTrendTime(value: string) {
  if (!value) return '';
  return new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    second: windowMinutes.value <= 5 ? '2-digit' : undefined,
    hour12: false,
  }).format(new Date(value));
}

function componentLabel(component: string) {
  return componentMeta[component]?.title || component;
}

function eventStatusClass(status: string) {
  return status === 'FAILED' ? 'is-failed' : 'is-success';
}

function startAutoRefresh() {
  refreshTimer = setInterval(() => {
    if (document.visibilityState === 'visible' && !detailVisible.value) refreshAll();
  }, 10_000);
}

onMounted(async () => {
  await refreshAll();
  startAutoRefresh();
});

onBeforeUnmount(() => {
  if (refreshTimer) clearInterval(refreshTimer);
});
</script>

<template>
  <div class="dashboard-page monitor-page">
    <section class="surface monitor-hero">
      <div>
        <div class="section-eyebrow">Trace observatory</div>
        <h1 class="dashboard-hero__title">链路监控</h1>
        <p class="dashboard-hero__copy">
          从真实请求日志观察 HTTP、Redis、MySQL 与 RabbitMQ，沿同一个 TraceId 还原每一步耗时。
        </p>
      </div>

      <div class="monitor-hero__controls">
        <div class="monitor-live" :class="{ 'is-offline': !overview.available }">
          <span class="monitor-live__dot" aria-hidden="true" />
          <div>
            <strong>{{ overview.available ? 'Elasticsearch 已连接' : '数据源未连接' }}</strong>
            <small>{{ overview.message }}</small>
          </div>
        </div>
        <el-radio-group v-model="windowMinutes" size="large" @change="refreshAll">
          <el-radio-button :value="5">近 5 分钟</el-radio-button>
          <el-radio-button :value="15">近 15 分钟</el-radio-button>
          <el-radio-button :value="60">近 1 小时</el-radio-button>
        </el-radio-group>
        <el-button type="primary" :loading="loading" @click="refreshAll">刷新观测</el-button>
      </div>
    </section>

    <el-alert
      v-if="!overview.available"
      class="monitor-alert"
      type="warning"
      :closable="false"
      show-icon
      title="链路日志暂不可查询"
      :description="overview.message"
    />

    <section class="monitor-stat-grid">
      <article class="surface monitor-stat">
        <span>HTTP 请求</span>
        <strong>{{ formatNumber(overview.http.requests) }}</strong>
        <small>当前时间窗口内的根链路</small>
      </article>
      <article class="surface monitor-stat">
        <span>请求失败率</span>
        <strong :class="{ 'is-danger': overview.http.failureRate >= 5 }">{{ overview.http.failureRate }}%</strong>
        <small>{{ formatNumber(overview.http.failures) }} 次失败</small>
      </article>
      <article class="surface monitor-stat">
        <span>平均响应</span>
        <strong>{{ formatDuration(overview.http.averageDurationMs) }}</strong>
        <small>全部 HTTP 根链路平均值</small>
      </article>
      <article class="surface monitor-stat monitor-stat--accent">
        <span>P95 响应</span>
        <strong>{{ formatDuration(overview.http.p95DurationMs) }}</strong>
        <small>95% 请求低于该耗时</small>
      </article>
    </section>

    <section class="monitor-components">
      <article
        v-for="item in componentCards"
        :key="item.component"
        class="surface monitor-component"
        :style="{ '--component-color': componentMeta[item.component].color }"
      >
        <header>
          <div class="monitor-component__identity">
            <span class="monitor-component__mark">{{ componentMeta[item.component].short }}</span>
            <div>
              <h2>{{ componentMeta[item.component].title }}</h2>
              <p>{{ componentMeta[item.component].description }}</p>
            </div>
          </div>
          <span class="monitor-health" :class="statusInfo(item.state).className">
            {{ statusInfo(item.state).label }}
          </span>
        </header>
        <div class="monitor-component__metrics">
          <div><span>调用</span><strong>{{ formatNumber(item.calls) }}</strong></div>
          <div><span>失败率</span><strong>{{ item.failureRate }}%</strong></div>
          <div><span>平均</span><strong>{{ formatDuration(item.averageDurationMs) }}</strong></div>
          <div><span>P95</span><strong>{{ formatDuration(item.p95DurationMs) }}</strong></div>
        </div>
        <footer>
          {{ item.lastSeenAt ? `最后调用 ${formatDateTime(item.lastSeenAt)}` : '时间窗口内没有真实调用，状态保持未知' }}
        </footer>
      </article>
    </section>

    <section class="surface dashboard-panel monitor-chart-panel">
      <div class="dashboard-panel__head">
        <div>
          <div class="section-eyebrow">Request pulse</div>
          <h3>请求量与响应耗时</h3>
          <p>趋势来自 HTTP 根链路日志，监控查询接口自身不会计入统计。</p>
        </div>
        <span class="monitor-cluster">ES 集群 · {{ overview.clusterStatus || 'unknown' }}</span>
      </div>
      <v-chart v-if="overview.trend.length" class="monitor-chart" :option="chartOption" autoresize />
      <el-empty v-else :image-size="96" description="当前窗口暂无趋势数据" />
    </section>

    <section class="surface dashboard-panel">
      <div class="dashboard-panel__head monitor-trace-head">
        <div>
          <div class="section-eyebrow">Trace ledger</div>
          <h3>最近请求链路</h3>
          <p>点击请求查看 Redis、MySQL 和 RabbitMQ 的完整步骤时间线。</p>
        </div>
        <span class="monitor-trace-count">{{ formatNumber(traceTotal) }} 条根链路</span>
      </div>

      <div class="monitor-filter-bar">
        <el-input v-model="routeFilter" clearable placeholder="筛选接口，例如 couponOrder" @keyup.enter="loadTraces" />
        <el-select v-model="statusFilter" clearable placeholder="全部状态">
          <el-option label="成功" value="SUCCESS" />
          <el-option label="失败" value="FAILED" />
        </el-select>
        <el-input-number
          v-model="minDurationMs"
          :min="0"
          :step="100"
          controls-position="right"
          placeholder="最小耗时 ms"
        />
        <el-button type="primary" plain @click="loadTraces">查询链路</el-button>
        <el-button text @click="resetFilters">重置</el-button>
      </div>

      <el-table :data="traces" v-loading="traceLoading" empty-text="暂无符合条件的链路">
        <el-table-column label="时间" width="172">
          <template #default="{ row }">{{ formatDateTime(row.timestamp) }}</template>
        </el-table-column>
        <el-table-column label="接口" min-width="250">
          <template #default="{ row }">
            <div class="monitor-route">
              <span>{{ row.httpMethod }}</span>
              <strong>{{ row.route }}</strong>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="TraceId" min-width="220">
          <template #default="{ row }"><code>{{ row.traceId }}</code></template>
        </el-table-column>
        <el-table-column label="耗时" width="110">
          <template #default="{ row }"><strong>{{ formatDuration(row.durationMs) }}</strong></template>
        </el-table-column>
        <el-table-column label="状态" width="104">
          <template #default="{ row }">
            <span class="monitor-event-status" :class="eventStatusClass(row.status)">
              {{ row.status === 'FAILED' ? '失败' : '成功' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column width="92" align="right">
          <template #default="{ row }"><el-button text @click="openTrace(row)">查看</el-button></template>
        </el-table-column>
      </el-table>
    </section>

    <el-drawer v-model="detailVisible" size="min(760px, 94vw)" class="monitor-drawer">
      <template #header>
        <div class="monitor-drawer__title">
          <span>TRACE DETAIL</span>
          <h2>链路步骤</h2>
          <code>{{ selectedTraceId }}</code>
        </div>
      </template>

      <div v-loading="detailLoading" class="monitor-timeline">
        <el-empty v-if="!detailLoading && !detailRows.length" description="没有找到该 Trace 的步骤" />
        <article
          v-for="event in detailRows"
          v-else
          :key="event.spanId"
          class="monitor-step"
          :class="eventStatusClass(event.status)"
          :style="{ marginLeft: `${event.depth * 22}px` }"
        >
          <div class="monitor-step__rail"><span /></div>
          <div class="monitor-step__body">
            <header>
              <div>
                <span class="monitor-step__component">{{ componentLabel(event.component) }}</span>
                <strong>{{ event.operation }}</strong>
              </div>
              <b>{{ formatDuration(event.durationMs) }}</b>
            </header>
            <div class="monitor-step__bar"><span :style="{ width: `${event.width}%` }" /></div>
            <footer>
              <span>{{ formatDateTime(event.timestamp) }}</span>
              <span v-if="event.queueWaitMs != null">排队 {{ formatDuration(event.queueWaitMs) }}</span>
              <span v-if="event.messageId">消息 {{ event.messageId }}</span>
              <span v-if="event.httpStatus">HTTP {{ event.httpStatus }}</span>
            </footer>
            <p v-if="event.errorType || event.errorMessage" class="monitor-step__error">
              {{ event.errorType }}{{ event.errorMessage ? `：${event.errorMessage}` : '' }}
            </p>
          </div>
        </article>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped lang="scss">
.monitor-page {
  --monitor-ink: #1a1a1a;
  --monitor-rule: #e8e4df;
  --monitor-gold: #b8860b;
}

.monitor-hero {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 32px;
  align-items: center;
  padding: 30px;
  border-top: 2px solid var(--monitor-gold);
}

.monitor-hero__controls {
  display: grid;
  justify-items: end;
  gap: 14px;
}

.monitor-live {
  display: flex;
  align-items: center;
  gap: 11px;
  max-width: 420px;
  text-align: right;
}

.monitor-live__dot {
  width: 9px;
  height: 9px;
  flex: 0 0 auto;
  border-radius: 50%;
  background: #23856d;
  box-shadow: 0 0 0 5px rgba(35, 133, 109, 0.11);
}

.monitor-live.is-offline .monitor-live__dot {
  background: #c56d2d;
  box-shadow: 0 0 0 5px rgba(197, 109, 45, 0.11);
}

.monitor-live strong,
.monitor-live small {
  display: block;
}

.monitor-live strong {
  color: var(--monitor-ink);
}

.monitor-live small {
  margin-top: 4px;
  color: var(--color-muted);
  line-height: 1.45;
}

.monitor-alert {
  border-radius: 10px;
}

.monitor-stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.monitor-stat {
  position: relative;
  overflow: hidden;
  padding: 22px;
  border-top: 1px solid var(--monitor-rule);
}

.monitor-stat::after {
  position: absolute;
  right: 18px;
  bottom: -28px;
  width: 78px;
  height: 78px;
  border: 1px solid rgba(184, 134, 11, 0.12);
  border-radius: 50%;
  content: '';
}

.monitor-stat--accent {
  border-top-color: var(--monitor-gold);
  background: linear-gradient(140deg, #fff 45%, rgba(184, 134, 11, 0.065));
}

.monitor-stat span,
.monitor-stat small {
  display: block;
  color: var(--color-muted);
}

.monitor-stat strong {
  display: block;
  margin: 12px 0 9px;
  color: var(--monitor-ink);
  font-family: var(--font-display);
  font-size: clamp(27px, 2.6vw, 38px);
  font-weight: 600;
  letter-spacing: -0.02em;
}

.monitor-stat strong.is-danger {
  color: #b5473e;
}

.monitor-components {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.monitor-component {
  padding: 22px;
  border-top: 2px solid var(--component-color);
}

.monitor-component > header,
.monitor-component__identity,
.monitor-component__metrics,
.monitor-step header,
.monitor-step footer,
.monitor-route {
  display: flex;
}

.monitor-component > header {
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
}

.monitor-component__identity {
  gap: 12px;
  min-width: 0;
}

.monitor-component__mark {
  display: grid;
  width: 38px;
  height: 38px;
  flex: 0 0 auto;
  place-items: center;
  border: 1px solid color-mix(in srgb, var(--component-color), white 64%);
  border-radius: 7px;
  color: var(--component-color);
  font-family: ui-monospace, monospace;
  font-weight: 700;
}

.monitor-component h2 {
  margin: 0;
  color: var(--monitor-ink);
  font-family: var(--font-display);
  font-size: 22px;
}

.monitor-component p {
  margin: 5px 0 0;
  color: var(--color-muted);
  font-size: 12px;
}

.monitor-health,
.monitor-event-status {
  display: inline-flex;
  align-items: center;
  min-height: 26px;
  padding: 3px 9px;
  border-radius: 5px;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

.monitor-health.is-healthy,
.monitor-event-status.is-success {
  color: #176b59;
  background: #e9f5f1;
}

.monitor-health.is-degraded {
  color: #8a5a00;
  background: #fff4d5;
}

.monitor-health.is-unhealthy,
.monitor-event-status.is-failed {
  color: #a43f38;
  background: #fdecea;
}

.monitor-health.is-unknown {
  color: #6b6b6b;
  background: #f1efec;
}

.monitor-component__metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
  margin-top: 24px;
  padding-top: 18px;
  border-top: 1px solid var(--monitor-rule);
}

.monitor-component__metrics span,
.monitor-component__metrics strong {
  display: block;
}

.monitor-component__metrics span {
  color: var(--color-muted);
  font-size: 11px;
  letter-spacing: 0.04em;
}

.monitor-component__metrics strong {
  margin-top: 7px;
  color: var(--monitor-ink);
  font-size: 15px;
}

.monitor-component > footer {
  margin-top: 17px;
  color: var(--color-muted);
  font-size: 12px;
  line-height: 1.5;
}

.monitor-chart-panel {
  min-height: 390px;
}

.monitor-chart {
  height: 285px;
}

.monitor-cluster,
.monitor-trace-count {
  padding: 7px 11px;
  border: 1px solid var(--monitor-rule);
  border-radius: 6px;
  color: var(--color-body);
  background: #fafaf8;
  font-size: 12px;
  text-transform: uppercase;
  letter-spacing: 0.08em;
}

.monitor-filter-bar {
  display: grid;
  grid-template-columns: minmax(220px, 1fr) 160px 170px auto auto;
  gap: 10px;
  align-items: center;
  margin-bottom: 18px;
  padding: 14px;
  border: 1px solid var(--monitor-rule);
  border-radius: 10px;
  background: #fafaf8;
}

.monitor-route {
  gap: 10px;
  align-items: center;
}

.monitor-route span {
  min-width: 42px;
  color: #2e6f95;
  font-family: ui-monospace, monospace;
  font-size: 11px;
  font-weight: 700;
}

.monitor-route strong {
  color: var(--monitor-ink);
}

code {
  color: #5d554d;
  font-family: 'IBM Plex Mono', ui-monospace, monospace;
  font-size: 12px;
  overflow-wrap: anywhere;
}

.monitor-drawer__title span {
  color: var(--monitor-gold);
  font-family: ui-monospace, monospace;
  font-size: 11px;
  letter-spacing: 0.16em;
}

.monitor-drawer__title h2 {
  margin: 7px 0;
  color: var(--monitor-ink);
  font-family: var(--font-display);
  font-size: 26px;
}

.monitor-timeline {
  min-height: 220px;
  padding: 4px 4px 40px;
}

.monitor-step {
  display: grid;
  grid-template-columns: 18px minmax(0, 1fr);
  gap: 10px;
  transition: background-color 0.2s ease;
}

.monitor-step__rail {
  position: relative;
  display: flex;
  justify-content: center;
}

.monitor-step__rail::after {
  position: absolute;
  top: 18px;
  bottom: -10px;
  width: 1px;
  background: var(--monitor-rule);
  content: '';
}

.monitor-step:last-child .monitor-step__rail::after {
  display: none;
}

.monitor-step__rail span {
  position: relative;
  z-index: 1;
  width: 9px;
  height: 9px;
  margin-top: 5px;
  border: 2px solid white;
  border-radius: 50%;
  background: #23856d;
  box-shadow: 0 0 0 1px #23856d;
}

.monitor-step.is-failed .monitor-step__rail span {
  background: #b5473e;
  box-shadow: 0 0 0 1px #b5473e;
}

.monitor-step__body {
  min-width: 0;
  margin-bottom: 12px;
  padding: 14px 15px;
  border: 1px solid var(--monitor-rule);
  border-radius: 8px;
  background: white;
}

.monitor-step.is-failed .monitor-step__body {
  border-color: rgba(181, 71, 62, 0.28);
  background: #fffafa;
}

.monitor-step header {
  justify-content: space-between;
  gap: 14px;
}

.monitor-step header strong,
.monitor-step__component {
  display: block;
}

.monitor-step header strong {
  margin-top: 4px;
  color: var(--monitor-ink);
  font-size: 14px;
}

.monitor-step header b {
  color: var(--monitor-ink);
  font-family: var(--font-display);
  white-space: nowrap;
}

.monitor-step__component {
  color: var(--monitor-gold);
  font-family: ui-monospace, monospace;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.1em;
  text-transform: uppercase;
}

.monitor-step__bar {
  height: 3px;
  margin: 13px 0;
  overflow: hidden;
  border-radius: 999px;
  background: #f0eeeb;
}

.monitor-step__bar span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #2e6f95, #b8860b);
}

.monitor-step.is-failed .monitor-step__bar span {
  background: #b5473e;
}

.monitor-step footer {
  flex-wrap: wrap;
  gap: 7px 14px;
  color: var(--color-muted);
  font-size: 11px;
}

.monitor-step__error {
  margin: 12px 0 0;
  padding: 9px 10px;
  border-left: 2px solid #b5473e;
  color: #8f352f;
  background: #fdecea;
  font-size: 12px;
  line-height: 1.55;
}

@media (max-width: 1180px) {
  .monitor-hero,
  .monitor-components {
    grid-template-columns: 1fr;
  }

  .monitor-hero__controls {
    justify-items: start;
  }

  .monitor-live {
    text-align: left;
  }

  .monitor-stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .monitor-filter-bar {
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 680px) {
  .monitor-hero {
    padding: 22px;
  }

  .monitor-stat-grid,
  .monitor-filter-bar {
    grid-template-columns: 1fr;
  }

  .monitor-component__metrics {
    grid-template-columns: repeat(2, 1fr);
    gap: 16px;
  }

  .monitor-trace-head {
    flex-direction: column;
  }
}
</style>
