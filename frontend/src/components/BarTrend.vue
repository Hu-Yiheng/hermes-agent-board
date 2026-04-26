<template>
  <div v-if="points.length" class="bar-trend">
    <div v-for="point in normalisedPoints" :key="point.date" class="bar-trend-item" :title="`${point.date}: ${point.label}`">
      <div class="bar-trend-fill" :style="{ height: `${point.heightPercent}%` }"></div>
      <span class="bar-trend-label">{{ point.shortDate }}</span>
    </div>
  </div>
  <el-empty v-else description="No data points yet." :image-size="80" />
</template>

<script setup lang="ts">
import { computed } from "vue";

const props = defineProps<{
  points: Array<{ date: string; value: number | string }>;
  prefix?: string;
  suffix?: string;
}>();

const normalisedPoints = computed(() => {
  if (!props.points.length) {
    return [];
  }

  const numeric = props.points.map((point) => Number(point.value ?? 0));
  const max = Math.max(...numeric, 1);

  return props.points.map((point, index) => {
    const value = numeric[index];
    return {
      date: point.date,
      shortDate: point.date.slice(5),
      label: `${props.prefix ?? ""}${value.toFixed(2)}${props.suffix ?? ""}`,
      heightPercent: Math.max(8, Math.round((value / max) * 100))
    };
  });
});
</script>

<style scoped>
.bar-trend {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 6px;
  height: 160px;
  padding: 12px 4px 4px;
}

.bar-trend-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  flex: 1;
  min-width: 24px;
}

.bar-trend-fill {
  width: 100%;
  border-radius: 8px 8px 4px 4px;
  background: linear-gradient(180deg, #38bdf8, #2563eb);
  transition: height 0.3s ease;
}

.bar-trend-label {
  margin-top: 6px;
  color: #64748b;
  font-size: 11px;
}
</style>
