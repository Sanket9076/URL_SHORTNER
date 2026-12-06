import React, { useEffect } from "react";
import { Link, useNavigate } from "@tanstack/react-router";
import { useDispatch, useSelector } from "react-redux";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Zap, User, LogOut, Link2 } from "lucide-react";
import { getCurrentUser, logoutUser } from "../api/user.api";
import { login, logout } from "../store/slice/authSlice";

const Navbar = () => {
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { isAuthenticated, user } = useSelector((state) => state.auth);

  const { data } = useQuery({
    queryKey: ["currentUser"],
    queryFn: getCurrentUser,
    retry: false,
    staleTime: 60_000,
  });

  useEffect(() => {
    const current = data?.user || null;
    if (current && !isAuthenticated) {
      dispatch(login(current));
    }
  }, [data, isAuthenticated, dispatch]);

  const handleLogout = async () => {
    try {
      await logoutUser();
    } catch {
      // Clear client state even if session already expired
    } finally {
      dispatch(logout());
      queryClient.removeQueries({ queryKey: ["currentUser"] });
      queryClient.removeQueries({ queryKey: ["userUrls"] });
      navigate({ to: "/auth" });
    }
  };

  return (
    <nav
      style={{
        padding: "1.25rem 1.5rem",
        display: "flex",
        justifyContent: "space-between",
        alignItems: "center",
        borderBottom: "1px solid rgba(255,255,255,0.05)",
        backgroundColor: "rgba(15, 17, 26, 0.55)",
        backdropFilter: "blur(10px)",
      }}
    >
      <Link
        to="/"
        style={{
          display: "flex",
          alignItems: "center",
          gap: "0.5rem",
          textDecoration: "none",
          color: "white",
        }}
      >
        <Zap color="#9d4edd" size={28} style={{ fill: "#9d4edd" }} />
        <span style={{ fontSize: "1.25rem", fontWeight: 800, letterSpacing: "2px" }}>
          URL SHORTENER
        </span>
      </Link>

      <div style={{ display: "flex", gap: "0.75rem", alignItems: "center" }}>
        {isAuthenticated ? (
          <>
            <Link
              to="/links"
              style={{
                display: "flex",
                alignItems: "center",
                gap: "0.4rem",
                backgroundColor: "rgba(255,255,255,0.05)",
                padding: "0.5rem 0.9rem",
                borderRadius: "8px",
                textDecoration: "none",
                color: "#a0a5ba",
                border: "1px solid rgba(255,255,255,0.08)",
                fontWeight: 600,
                fontSize: "0.85rem",
                letterSpacing: "1px",
              }}
            >
              <Link2 size={16} />
              <span>LINKS</span>
            </Link>
            <Link
              to="/dashboard"
              style={{
                display: "flex",
                alignItems: "center",
                gap: "0.5rem",
                backgroundColor: "rgba(255,255,255,0.05)",
                padding: "0.5rem 1rem",
                borderRadius: "8px",
                textDecoration: "none",
                color: "white",
                border: "1px solid rgba(255,255,255,0.1)",
                fontWeight: 600,
                fontSize: "0.85rem",
                letterSpacing: "1px",
              }}
            >
              <span>{user?.name ? user.name.toUpperCase() : "DASHBOARD"}</span>
              <User size={16} />
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              title="Logout"
              style={{
                display: "flex",
                alignItems: "center",
                gap: "0.4rem",
                backgroundColor: "rgba(255, 77, 77, 0.12)",
                padding: "0.5rem 0.8rem",
                borderRadius: "8px",
                color: "#ff6b6b",
                border: "1px solid rgba(255, 77, 77, 0.25)",
                fontWeight: 600,
                fontSize: "0.8rem",
                letterSpacing: "1px",
                cursor: "pointer",
              }}
            >
              <LogOut size={15} />
              <span>LOGOUT</span>
            </button>
          </>
        ) : (
          <Link
            to="/auth"
            style={{
              color: "white",
              backgroundColor: "rgba(157, 78, 221, 0.2)",
              border: "1px solid rgba(157, 78, 221, 0.4)",
              padding: "0.5rem 1rem",
              borderRadius: "8px",
              textDecoration: "none",
              fontSize: "0.85rem",
              fontWeight: 600,
              letterSpacing: "1px",
            }}
          >
            LOGIN
          </Link>
        )}
      </div>
    </nav>
  );
};

export default Navbar;
