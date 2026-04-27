<template>
  <el-dialog
    :model-value="modelValue"
    :title="title"
    width="640px"
    :before-close="handleClose"
    @update:model-value="(value: boolean) => emit('update:modelValue', value)"
  >
    <div v-if="phase === 'compose'">
      <el-form label-position="top">
        <el-form-item label="Profile">
          <el-select v-model="form.profileId" placeholder="Select profile" style="width: 100%">
            <el-option
              v-for="profile in profiles"
              :key="profile.id"
              :label="`${profile.nodeName} · ${profile.displayName}`"
              :value="profile.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="Prompt">
          <el-input v-model="form.input" type="textarea" :rows="6" placeholder="Ask Hermes anything…" />
        </el-form-item>
        <el-form-item label="System instructions (optional)">
          <el-input v-model="form.instructions" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
    </div>

    <div v-else class="quick-run-stream">
      <div class="quick-run-meta">
        <el-tag :type="streamPhaseTag">{{ phase.toUpperCase() }}</el-tag>
        <span v-if="externalRunId" class="quick-run-runid">{{ externalRunId }}</span>
      </div>

      <div class="quick-run-output">
        <div v-if="liveText" class="quick-run-live">{{ liveText }}<span v-if="phase === 'streaming'" class="quick-run-cursor">▍</span></div>
        <div v-else class="quick-run-empty">Waiting for the first token…</div>
      </div>

      <el-collapse v-if="events.length" v-model="expandedPanels">
        <el-collapse-item title="Lifecycle events" name="events">
          <ul class="quick-run-events">
            <li v-for="(item, index) in events" :key="index">
              <el-tag size="small" :type="eventTagType(item.event)" effect="plain">{{ item.event }}</el-tag>
              <span class="quick-run-event-detail">{{ describe(item) }}</span>
            </li>
          </ul>
        </el-collapse-item>
      </el-collapse>

      <div v-if="errorMessage" class="quick-run-error">
        <el-alert :title="errorMessage" type="error" :closable="false" show-icon />
      </div>
    </div>

    <template #footer>
      <template v-if="phase === 'compose'">
        <el-button @click="cancel">Cancel</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">Run</el-button>
      </template>
      <template v-else>
        <el-button v-if="phase === 'streaming'" type="warning" @click="abort">Abort stream</el-button>
        <el-button @click="reset">New run</el-button>
        <el-button type="primary" @click="cancel">Close</el-button>
      </template>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from "vue";
import { ElMessage } from "element-plus";
import { useAuthStore } from "../stores/auth";
import { fetchNodes, type NodeItem, type NodeProfile } from "../services/nodes";
import { openRunStream, startRun, type RunStreamEvent, type RunStreamHandle } from "../services/runs";

const props = defineProps<{ modelValue: boolean; defaultProfileId?: number }>();
const emit = defineEmits<{ "update:modelValue": [value: boolean] }>();

type FlatProfile = NodeProfile & { nodeName: string };
type Phase = "compose" | "streaming" | "completed" | "error";

const profiles = ref<FlatProfile[]>([]);
const form = reactive({ profileId: 0, input: "", instructions: "" });
const submitting = ref(false);
const phase = ref<Phase>("compose");
const events = ref<RunStreamEvent[]>([]);
const liveText = ref("");
const externalRunId = ref("");
const errorMessage = ref("");
const expandedPanels = ref<string[]>(["events"]);
let handle: RunStreamHandle | null = null;
const authStore = useAuthStore();

const title = computed(() => {
  switch (phase.value) {
    case "streaming":
      return "Live Hermes run";
    case "completed":
      return "Run completed";
    case "error":
      return "Run failed";
    default:
      return "Quick Hermes run";
  }
});

const streamPhaseTag = computed(() => {
  switch (phase.value) {
    case "streaming":
      return "warning";
    case "completed":
      return "success";
    case "error":
      return "danger";
    default:
      return "info";
  }
});

const eventTagType = (eventName: string) => {
  if (eventName.startsWith("run.completed")) return "success";
  if (eventName.includes("error") || eventName.includes("failed")) return "danger";
  if (eventName.startsWith("message.delta")) return "info";
  return "warning";
};

const describe = (event: RunStreamEvent) => {
  if (event.event === "message.delta") return JSON.stringify(event.delta ?? "").slice(0, 80);
  if (event.event === "reasoning.available") return (event.text || "").slice(0, 120);
  if (event.event === "run.completed") return event.usage ? JSON.stringify(event.usage) : event.output ?? "";
  if (event.text) return String(event.text).slice(0, 120);
  return JSON.stringify(event).slice(0, 120);
};

const loadProfiles = async () => {
  if (profiles.value.length) {
    return;
  }
  const nodes: NodeItem[] = await fetchNodes();
  const flat: FlatProfile[] = [];
  for (const node of nodes) {
    for (const profile of node.profiles ?? []) {
      flat.push({ ...profile, nodeName: node.name });
    }
  }
  profiles.value = flat;
  if (!form.profileId) {
    form.profileId = props.defaultProfileId ?? flat[0]?.id ?? 0;
  }
};

watch(() => props.modelValue, async (open) => {
  if (open) {
    reset();
    await loadProfiles();
  } else {
    handle?.abort();
    handle = null;
  }
});

const reset = () => {
  phase.value = "compose";
  events.value = [];
  liveText.value = "";
  externalRunId.value = "";
  errorMessage.value = "";
};

const cancel = () => {
  handle?.abort();
  handle = null;
  emit("update:modelValue", false);
};

const handleClose = (done: () => void) => {
  handle?.abort();
  handle = null;
  done();
};

const abort = () => {
  handle?.abort();
  handle = null;
  phase.value = "completed";
};

const submit = async () => {
  if (!form.profileId) {
    ElMessage.warning("Select a profile first");
    return;
  }
  if (!form.input.trim()) {
    ElMessage.warning("Prompt cannot be empty");
    return;
  }
  submitting.value = true;
  try {
    const result = await startRun({
      profileId: form.profileId,
      input: form.input.trim(),
      instructions: form.instructions.trim() || undefined
    });
    externalRunId.value = result.externalRunId;
    phase.value = "streaming";
    handle = openRunStream(result.nodeId, result.externalRunId, authStore.accessToken, {
      onEvent: (event) => {
        events.value.push(event);
        if (event.event === "message.delta" && typeof event.delta === "string") {
          liveText.value += event.delta;
        }
        if (event.event === "run.completed") {
          if (typeof event.output === "string" && !liveText.value) {
            liveText.value = event.output;
          }
          phase.value = "completed";
        }
      },
      onError: (error) => {
        errorMessage.value = (error as Error)?.message || "Stream failed";
        phase.value = "error";
      },
      onClose: () => {
        if (phase.value === "streaming") {
          phase.value = "completed";
        }
      }
    });
  } catch (error: any) {
    const message = error?.response?.data?.message || error?.message || "Hermes refused the run";
    errorMessage.value = message;
    phase.value = "error";
    ElMessage.error(`Run failed: ${message}`);
  } finally {
    submitting.value = false;
  }
};
</script>

<style scoped>
.quick-run-stream {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.quick-run-meta {
  display: flex;
  align-items: center;
  gap: 12px;
}

.quick-run-runid {
  font-family: ui-monospace, monospace;
  font-size: 12px;
  color: #5f7287;
}

.quick-run-output {
  background: #0f172a;
  color: #e2e8f0;
  padding: 16px;
  border-radius: 12px;
  min-height: 160px;
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.5;
  font-size: 14px;
}

.quick-run-empty {
  color: #94a3b8;
}

.quick-run-cursor {
  display: inline-block;
  margin-left: 2px;
  animation: blink 0.8s infinite;
}

@keyframes blink {
  0%, 100% { opacity: 1; }
  50% { opacity: 0; }
}

.quick-run-events {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 200px;
  overflow-y: auto;
}

.quick-run-events li {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.quick-run-event-detail {
  color: #475569;
  font-family: ui-monospace, monospace;
}

.quick-run-error {
  margin-top: 4px;
}
</style>
