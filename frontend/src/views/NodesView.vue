<template>
  <section class="page-card">
    <h2>Nodes / Profiles</h2>
    <p>Node access, connectivity, and profile inventory are now wired to the backend.</p>

    <div class="nodes-toolbar">
      <el-button type="primary" @click="openCreateDrawer">Add Node</el-button>
      <el-button @click="loadNodes">Refresh</el-button>
    </div>

    <el-table :data="nodes" stripe empty-text="No nodes connected yet.">
      <el-table-column prop="name" label="Node" min-width="180" />
      <el-table-column prop="baseUrl" label="Base URL" min-width="220" />
      <el-table-column prop="status" label="Status" width="120">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ONLINE' ? 'success' : row.status === 'OFFLINE' ? 'danger' : 'info'">
            {{ row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="maskedAccessToken" label="Token" width="120" />
      <el-table-column prop="lastPingAt" label="Last Ping" min-width="180" />
      <el-table-column prop="lastError" label="Last Error" min-width="200" />
      <el-table-column label="Actions" width="280" fixed="right">
        <template #default="{ row }">
          <el-button text type="primary" @click="openEditDrawer(row)">Edit</el-button>
          <el-button text @click="runPing(row)">Ping</el-button>
          <el-button text type="success" @click="runProfileSync(row)">Sync Profiles</el-button>
          <el-button text @click="openDetail(row)">Details</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-drawer v-model="drawerOpen" :title="editingNodeId ? 'Edit Node' : 'Add Node'" size="480px">
      <el-form label-position="top">
        <el-form-item label="Name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="Description">
          <el-input v-model="form.description" type="textarea" />
        </el-form-item>
        <el-form-item label="Base URL">
          <el-input v-model="form.baseUrl" placeholder="http://127.0.0.1:9001" />
        </el-form-item>
        <el-form-item label="Access Token">
          <el-input v-model="form.accessToken" placeholder="Leave blank to keep existing token on edit" />
        </el-form-item>
        <el-form-item label="Connector Type">
          <el-select v-model="form.connectorType">
            <el-option label="Hermes Dashboard" value="HERMES_DASHBOARD" />
          </el-select>
        </el-form-item>
        <el-form-item label="Connector Config">
          <el-input
            v-model="form.connectorConfig"
            type="textarea"
            :rows="5"
            placeholder='Optional JSON, e.g. {"statusPaths":["/custom/status"],"profilePaths":["/custom/profiles"]}'
          />
        </el-form-item>
        <el-form-item label="Enabled">
          <el-switch v-model="form.enabled" />
        </el-form-item>
      </el-form>

      <template #footer>
        <div class="drawer-actions">
          <el-button @click="drawerOpen = false">Cancel</el-button>
          <el-button type="primary" :loading="saving" @click="saveNode">Save</el-button>
        </div>
      </template>
    </el-drawer>

    <el-drawer v-model="detailOpen" title="Node Details" size="520px">
      <template v-if="selectedNode">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="Name">{{ selectedNode.name }}</el-descriptions-item>
          <el-descriptions-item label="Description">{{ selectedNode.description || "-" }}</el-descriptions-item>
          <el-descriptions-item label="Base URL">{{ selectedNode.baseUrl }}</el-descriptions-item>
          <el-descriptions-item label="Status">{{ selectedNode.status }}</el-descriptions-item>
          <el-descriptions-item label="Profiles">{{ selectedNode.profiles.length }}</el-descriptions-item>
          <el-descriptions-item label="Connector Config">{{ selectedNode.connectorConfig || "-" }}</el-descriptions-item>
        </el-descriptions>

        <el-table :data="selectedNode.profiles" style="margin-top: 20px" empty-text="No profiles synced yet.">
          <el-table-column prop="profileKey" label="Profile Key" />
          <el-table-column prop="displayName" label="Display Name" />
          <el-table-column prop="status" label="Status" width="120" />
        </el-table>
      </template>
    </el-drawer>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import {
  createNode,
  fetchNodeDetail,
  fetchNodes,
  pingNode,
  syncNodeProfiles,
  updateNode,
  type NodeItem
} from "../services/nodes";

const nodes = ref<NodeItem[]>([]);
const drawerOpen = ref(false);
const detailOpen = ref(false);
const saving = ref(false);
const editingNodeId = ref<number | null>(null);
const selectedNode = ref<NodeItem | null>(null);

  const emptyForm = () => ({
  name: "",
  description: "",
  baseUrl: "",
  accessToken: "",
  enabled: true,
  connectorType: "HERMES_DASHBOARD",
  connectorConfig: ""
});

const form = reactive(emptyForm());

const resetForm = () => {
  Object.assign(form, emptyForm());
  editingNodeId.value = null;
};

const loadNodes = async () => {
  nodes.value = await fetchNodes();
};

const openCreateDrawer = () => {
  resetForm();
  drawerOpen.value = true;
};

const openEditDrawer = (node: NodeItem) => {
  editingNodeId.value = node.id;
  Object.assign(form, {
    name: node.name,
    description: node.description ?? "",
    baseUrl: node.baseUrl,
    accessToken: "",
    enabled: node.enabled,
    connectorType: node.connectorType,
    connectorConfig: node.connectorConfig ?? ""
  });
  drawerOpen.value = true;
};

const openDetail = async (node: NodeItem) => {
  selectedNode.value = await fetchNodeDetail(node.id);
  detailOpen.value = true;
};

const saveNode = async () => {
  saving.value = true;
  try {
    if (editingNodeId.value) {
      await updateNode(editingNodeId.value, { ...form });
      ElMessage.success("Node updated");
    } else {
      await createNode({ ...form });
      ElMessage.success("Node created");
    }

    drawerOpen.value = false;
    await loadNodes();
  } catch {
    ElMessage.error("Failed to save node");
  } finally {
    saving.value = false;
  }
};

const runPing = async (node: NodeItem) => {
  try {
    const result = await pingNode(node.id);
    ElMessage.success(result.message || "Ping completed");
    await loadNodes();
  } catch {
    ElMessage.error("Ping failed");
  }
};

const runProfileSync = async (node: NodeItem) => {
  try {
    const result = await syncNodeProfiles(node.id);
    ElMessage.success(`Synced ${result.syncedProfiles} profiles`);
    await loadNodes();
  } catch {
    ElMessage.error("Profile sync failed");
  }
};

onMounted(loadNodes);
</script>
