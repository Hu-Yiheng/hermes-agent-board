import type { TrendPoint } from "../services/overview";
import type { AnalyticsDailyPoint, AnalyticsErrorCategory } from "../services/analytics";

const ACCENT = "#2563eb";
const ACCENT_SOFT = "rgba(37, 99, 235, 0.15)";
const SUCCESS = "#10b981";
const SUCCESS_SOFT = "rgba(16, 185, 129, 0.15)";
const COST = "#f97316";
const PALETTE = ["#2563eb", "#10b981", "#f97316", "#a855f7", "#ec4899", "#0ea5e9", "#facc15", "#475569"];

const sharedTooltip = {
  trigger: "axis",
  backgroundColor: "rgba(15, 23, 42, 0.92)",
  borderColor: "transparent",
  textStyle: { color: "#f8fafc", fontSize: 12 },
  axisPointer: { type: "line", lineStyle: { color: "rgba(148, 163, 184, 0.4)" } }
};

const baseGrid = { left: 36, right: 12, top: 24, bottom: 28, containLabel: false };

const formatDateLabel = (raw: string) => raw.slice(5);

export const trendLineOption = (points: TrendPoint[], options: { yLabel?: string; valueFormatter?: (value: number) => string } = {}) => {
  const dates = points.map((p) => formatDateLabel(p.date));
  const values = points.map((p) => Number(p.value ?? 0));

  return {
    grid: baseGrid,
    tooltip: {
      ...sharedTooltip,
      valueFormatter: options.valueFormatter ?? ((value: number) => value.toFixed(2))
    },
    xAxis: {
      type: "category",
      data: dates,
      axisLine: { lineStyle: { color: "#cbd5f5" } },
      axisLabel: { color: "#64748b", fontSize: 11 },
      boundaryGap: false
    },
    yAxis: {
      type: "value",
      name: options.yLabel,
      nameTextStyle: { color: "#94a3b8" },
      axisLabel: { color: "#64748b", fontSize: 11 },
      splitLine: { lineStyle: { color: "rgba(148, 163, 184, 0.18)" } }
    },
    series: [
      {
        type: "line",
        smooth: true,
        symbol: "circle",
        symbolSize: 6,
        lineStyle: { width: 2.5, color: ACCENT },
        itemStyle: { color: ACCENT },
        areaStyle: { color: ACCENT_SOFT },
        data: values
      }
    ]
  };
};

export const successTrendOption = (points: TrendPoint[]) =>
  trendLineOption(points, {
    yLabel: "%",
    valueFormatter: (value) => `${Number(value).toFixed(1)}%`
  });

export const dailyVolumeOption = (points: AnalyticsDailyPoint[]) => {
  const dates = points.map((p) => formatDateLabel(p.date));
  return {
    grid: baseGrid,
    tooltip: { ...sharedTooltip },
    legend: {
      data: ["Runs", "Cost (USD)"],
      textStyle: { color: "#475569" },
      top: 0
    },
    xAxis: {
      type: "category",
      data: dates,
      axisLine: { lineStyle: { color: "#cbd5f5" } },
      axisLabel: { color: "#64748b", fontSize: 11 }
    },
    yAxis: [
      {
        type: "value",
        name: "Runs",
        nameTextStyle: { color: "#94a3b8" },
        axisLabel: { color: "#64748b", fontSize: 11 },
        splitLine: { lineStyle: { color: "rgba(148, 163, 184, 0.18)" } }
      },
      {
        type: "value",
        name: "Cost",
        nameTextStyle: { color: "#94a3b8" },
        axisLabel: { color: "#64748b", fontSize: 11, formatter: (v: number) => `$${v.toFixed(0)}` },
        splitLine: { show: false }
      }
    ],
    series: [
      {
        name: "Runs",
        type: "bar",
        barWidth: 16,
        itemStyle: { color: ACCENT, borderRadius: [6, 6, 0, 0] },
        data: points.map((p) => p.runCount)
      },
      {
        name: "Cost (USD)",
        type: "line",
        smooth: true,
        yAxisIndex: 1,
        lineStyle: { width: 2, color: COST },
        itemStyle: { color: COST },
        data: points.map((p) => Number(p.costUsd ?? 0))
      }
    ]
  };
};

export const dailySuccessOption = (points: AnalyticsDailyPoint[]) => {
  const dates = points.map((p) => formatDateLabel(p.date));
  return {
    grid: baseGrid,
    tooltip: {
      ...sharedTooltip,
      valueFormatter: (value: number) => `${Number(value).toFixed(1)}%`
    },
    xAxis: {
      type: "category",
      data: dates,
      axisLine: { lineStyle: { color: "#cbd5f5" } },
      axisLabel: { color: "#64748b", fontSize: 11 },
      boundaryGap: false
    },
    yAxis: {
      type: "value",
      max: 100,
      axisLabel: { color: "#64748b", fontSize: 11, formatter: "{value}%" },
      splitLine: { lineStyle: { color: "rgba(148, 163, 184, 0.18)" } }
    },
    series: [
      {
        type: "line",
        smooth: true,
        symbol: "circle",
        symbolSize: 6,
        lineStyle: { width: 2.5, color: SUCCESS },
        itemStyle: { color: SUCCESS },
        areaStyle: { color: SUCCESS_SOFT },
        data: points.map((p) => Number(p.successRate ?? 0))
      }
    ]
  };
};

export const errorCategoryOption = (categories: AnalyticsErrorCategory[]) => ({
  tooltip: {
    trigger: "item",
    backgroundColor: "rgba(15, 23, 42, 0.92)",
    borderColor: "transparent",
    textStyle: { color: "#f8fafc", fontSize: 12 }
  },
  legend: {
    orient: "vertical",
    right: 0,
    top: "center",
    textStyle: { color: "#475569" }
  },
  series: [
    {
      type: "pie",
      radius: ["48%", "78%"],
      center: ["38%", "50%"],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: "#fff", borderWidth: 2, borderRadius: 6 },
      label: { show: false },
      data: categories.map((c, idx) => ({
        name: c.category,
        value: c.count,
        itemStyle: { color: PALETTE[idx % PALETTE.length] }
      }))
    }
  ]
});
