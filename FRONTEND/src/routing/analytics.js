import { createRoute, lazyRouteComponent } from "@tanstack/react-router";
import { rootRoute } from "./routeTree";
import { checkAuth } from "../utils/helper";

export const analyticsRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/links/$id/analytics",
  component: lazyRouteComponent(() => import("../pages/AnalyticsPage")),
  beforeLoad: checkAuth,
});
