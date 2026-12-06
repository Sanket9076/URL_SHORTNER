import { redirect } from "@tanstack/react-router";
import { getCurrentUser } from "../api/user.api";
import { login, logout } from "../store/slice/authSlice";

export const checkAuth = async ({ context }) => {
  const { queryClient, store } = context;
  try {
    const data = await queryClient.ensureQueryData({
      queryKey: ["currentUser"],
      queryFn: getCurrentUser,
      retry: false,
    });
    const user = data?.user || data;
    if (!user || !user.email) {
      store.dispatch(logout());
      return redirect({ to: "/auth" });
    }
    store.dispatch(login(user));
    return true;
  } catch {
    store.dispatch(logout());
    return redirect({ to: "/auth" });
  }
};
