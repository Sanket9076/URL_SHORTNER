import { createRoute, lazyRouteComponent } from "@tanstack/react-router";
import { rootRoute } from "./routeTree";
import { checkAuth } from "../utils/helper";

export const linksRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: "/links",
  component: lazyRouteComponent(() => import("../pages/LinksPage")),
  beforeLoad: checkAuth,
});
