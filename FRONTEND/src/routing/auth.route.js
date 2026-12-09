import { createRoute, lazyRouteComponent } from "@tanstack/react-router";
import { rootRoute } from "./routeTree";

export const authRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/auth",
  component: lazyRouteComponent(() => import("../pages/AuthPage")),
});
