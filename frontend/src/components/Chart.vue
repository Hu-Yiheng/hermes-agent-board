<template>
  <div ref="chartRoot" class="hermes-chart" :style="{ height: heightPx }"></div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from "vue";
import * as echarts from "echarts/core";
import {
  LineChart,
  BarChart,
  PieChart
} from "echarts/charts";
import {
  TitleComponent,
  TooltipComponent,
  LegendComponent,
  GridComponent,
  DatasetComponent
} from "echarts/components";
import { CanvasRenderer } from "echarts/renderers";

echarts.use([
  LineChart,
  BarChart,
  PieChart,
  TitleComponent,
  TooltipComponent,
  LegendComponent,
  GridComponent,
  DatasetComponent,
  CanvasRenderer
]);

const props = withDefaults(
  defineProps<{
    option: Record<string, unknown>;
    height?: number;
  }>(),
  { height: 220 }
);

const chartRoot = ref<HTMLDivElement | null>(null);
let chart: echarts.ECharts | null = null;
let resizeObserver: ResizeObserver | null = null;

const heightPx = `${props.height}px`;

const ensureChart = () => {
  if (!chart && chartRoot.value) {
    chart = echarts.init(chartRoot.value);
    resizeObserver = new ResizeObserver(() => chart?.resize());
    resizeObserver.observe(chartRoot.value);
  }
  return chart;
};

const render = () => {
  const instance = ensureChart();
  instance?.setOption(props.option, { notMerge: true });
};

onMounted(render);
watch(() => props.option, render, { deep: true });
onBeforeUnmount(() => {
  resizeObserver?.disconnect();
  chart?.dispose();
  chart = null;
});
</script>

<style scoped>
.hermes-chart {
  width: 100%;
}
</style>
