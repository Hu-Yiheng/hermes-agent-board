import { createRouter, createWebHistory } from "vue-router";
import DashboardLayout from "../layouts/DashboardLayout.vue";
import LoginView from "../views/LoginView.vue";
import OverviewView from "../views/OverviewView.vue";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: "/login",
      component: LoginView
    },
    {
      path: "/",
      component: DashboardLayout,
      children: [
        {
          path: "",
          redirect: "/overview"
        },
        {
          path: "overview",
          component: OverviewView
        },
        {
          path: "board",
          component: () => import("../views/BoardView.vue")
        },
        {
          path: "runs",
          component: () => import("../views/RunsView.vue")
        },
        {
          path: "runs/:runId",
          component: () => import("../views/RunDetailView.vue")
        },
        {
          path: "review",
          component: () => import("../views/ReviewView.vue")
        },
        {
          path: "memory",
          component: () => import("../views/MemoryView.vue")
        },
        {
          path: "analytics",
          component: () => import("../views/AnalyticsView.vue")
        },
        {
          path: "nodes",
          component: () => import("../views/NodesView.vue")
        },
        {
          path: "settings",
          component: () => import("../views/SettingsView.vue")
        }
      ]
    }
  ]
});

export default router;
