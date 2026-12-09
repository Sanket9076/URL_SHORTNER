import { createRoute, lazyRouteComponent } from "@tanstack/react-router";
import { rootRoute } from "./routeTree";

export const homePageRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/",
  component: lazyRouteComponent(() => import("../pages/HomePage")),
});
