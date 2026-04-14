import { createRouter, createWebHistory } from "vue-router";
import DashboardLayout from "../layouts/DashboardLayout.vue";
import { useAuthStore } from "../stores/auth";
import pinia from "../stores/pinia";
import LoginView from "../views/LoginView.vue";
import OverviewView from "../views/OverviewView.vue";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: "/login",
      component: LoginView,
      meta: {
        public: true
      }
    },
    {
      path: "/",
      component: DashboardLayout,
      meta: {
        requiresAuth: true
      },
      children: [
        {
          path: "",
          redirect: "/overview"
        },
        {
          path: "overview",
          component: OverviewView,
          meta: {
            roles: ["ADMIN", "OPERATOR", "REVIEWER"]
          }
        },
        {
          path: "board",
          component: () => import("../views/BoardView.vue"),
          meta: {
            roles: ["ADMIN", "OPERATOR", "REVIEWER"]
          }
        },
        {
          path: "runs",
          component: () => import("../views/RunsView.vue"),
          meta: {
            roles: ["ADMIN", "OPERATOR", "REVIEWER"]
          }
        },
        {
          path: "runs/:runId",
          component: () => import("../views/RunDetailView.vue"),
          meta: {
            roles: ["ADMIN", "OPERATOR", "REVIEWER"]
          }
        },
        {
          path: "review",
          component: () => import("../views/ReviewView.vue"),
          meta: {
            roles: ["ADMIN", "REVIEWER"]
          }
        },
        {
          path: "memory",
          component: () => import("../views/MemoryView.vue"),
          meta: {
            roles: ["ADMIN", "REVIEWER"]
          }
        },
        {
          path: "analytics",
          component: () => import("../views/AnalyticsView.vue"),
          meta: {
            roles: ["ADMIN", "OPERATOR", "REVIEWER"]
          }
        },
        {
          path: "nodes",
          component: () => import("../views/NodesView.vue"),
          meta: {
            roles: ["ADMIN", "OPERATOR"]
          }
        },
        {
          path: "settings",
          component: () => import("../views/SettingsView.vue"),
          meta: {
            roles: ["ADMIN"]
          }
        }
      ]
    }
  ]
});

const defaultRouteByRole = {
  ADMIN: "/overview",
  OPERATOR: "/nodes",
  REVIEWER: "/review"
} as const;

router.beforeEach((to) => {
  const authStore = useAuthStore(pinia);
  if (!authStore.initialized) {
    authStore.hydrate();
  }

  if (to.meta.public) {
    if (authStore.isAuthenticated && authStore.role) {
      return defaultRouteByRole[authStore.role];
    }
    return true;
  }

  if (!authStore.isAuthenticated) {
    return { path: "/login", query: { redirect: to.fullPath } };
  }

  const allowedRoles = to.meta.roles as string[] | undefined;
  if (allowedRoles && authStore.role && !allowedRoles.includes(authStore.role)) {
    return defaultRouteByRole[authStore.role];
  }

  return true;
});

export default router;
