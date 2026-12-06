import React, { useState } from "react";
import { motion } from "framer-motion";
import { AtSign, Lock, User } from "lucide-react";
import { useNavigate } from "@tanstack/react-router";
import { useDispatch } from "react-redux";
import { useQueryClient } from "@tanstack/react-query";
import { loginUser, registerUser } from "../api/user.api";
import { login } from "../store/slice/authSlice";

const AuthPage = () => {
  const [isLogin, setIsLogin] = useState(true);
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const navigate = useNavigate();
  const dispatch = useDispatch();
  const queryClient = useQueryClient();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");

    if (!isLogin && password.length < 6) {
      setError("Password must be at least 6 characters long");
      return;
    }

    setLoading(true);
    try {
      const data = isLogin
        ? await loginUser(email, password)
        : await registerUser(name, email, password);

      if (data?.user) {
        dispatch(login(data.user));
        queryClient.setQueryData(["currentUser"], { user: data.user });
      }
      navigate({ to: "/dashboard" });
    } catch (err) {
      setError(err.message || "Authentication failed");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      style={{
        minHeight: "85vh",
        display: "flex",
        flexDirection: "column",
        alignItems: "center",
        justifyContent: "center",
        padding: "2rem",
      }}
    >
      <motion.div
        initial={{ opacity: 0, y: 20 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.5 }}
        style={{
          width: "100%",
          maxWidth: "440px",
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
        }}
      >
        <h1
          style={{
            fontSize: "3.5rem",
            fontWeight: 900,
            marginBottom: "0.5rem",
            letterSpacing: "-1px",
            textAlign: "center",
          }}
        >
          URL <span className="text-gradient">SHORTENER</span>
        </h1>
        <p
          style={{
            color: "var(--text-secondary)",
            fontSize: "0.8rem",
            letterSpacing: "2px",
            textTransform: "uppercase",
            marginBottom: "3rem",
            fontWeight: 600,
            textAlign: "center",
          }}
        >
          Precision data compression & routing
        </p>

        <div
          className="glass"
          style={{
            width: "100%",
            padding: "2.5rem",
            borderRadius: "16px",
            display: "flex",
            flexDirection: "column",
            gap: "2rem",
          }}
        >
          {/* Tabs */}
          <div
            style={{
              display: "flex",
              background: "rgba(0,0,0,0.3)",
              borderRadius: "8px",
              padding: "0.25rem",
            }}
          >
            <button
              type="button"
              onClick={() => {
                setIsLogin(true);
                setError("");
              }}
              style={{
                flex: 1,
                padding: "0.75rem",
                borderRadius: "6px",
                border: "none",
                background: isLogin ? "rgba(255,255,255,0.1)" : "transparent",
                color: isLogin ? "white" : "var(--text-secondary)",
                fontWeight: 600,
                fontSize: "0.85rem",
                letterSpacing: "1px",
                cursor: "pointer",
                transition: "all 0.2s",
              }}
            >
              LOGIN
            </button>
            <button
              type="button"
              onClick={() => {
                setIsLogin(false);
                setError("");
              }}
              style={{
                flex: 1,
                padding: "0.75rem",
                borderRadius: "6px",
                border: "none",
                background: !isLogin ? "rgba(255,255,255,0.1)" : "transparent",
                color: !isLogin ? "white" : "var(--text-secondary)",
                fontWeight: 600,
                fontSize: "0.85rem",
                letterSpacing: "1px",
                cursor: "pointer",
                transition: "all 0.2s",
              }}
            >
              SIGNUP
            </button>
          </div>

          <form
            onSubmit={handleSubmit}
            style={{ display: "flex", flexDirection: "column", gap: "1.5rem" }}
          >
            {error && (
              <div
                style={{
                  color: "#ff4d4d",
                  fontSize: "0.85rem",
                  textAlign: "center",
                  background: "rgba(255, 0, 0, 0.1)",
                  padding: "0.65rem",
                  borderRadius: "6px",
                }}
              >
                {error}
              </div>
            )}

            {!isLogin && (
              <div style={{ display: "flex", flexDirection: "column", gap: "0.5rem" }}>
                <label
                  htmlFor="auth-name"
                  style={{
                    fontSize: "0.75rem",
                    fontWeight: 700,
                    color: "#9d4edd",
                    letterSpacing: "1px",
                  }}
                >
                  DESIGNATION (NAME)
                </label>
                <div
                  style={{
                    display: "flex",
                    alignItems: "center",
                    background: "rgba(0,0,0,0.3)",
                    border: "1px solid rgba(255,255,255,0.05)",
                    borderRadius: "8px",
                    padding: "0.75rem 1rem",
                  }}
                >
                  <input
                    id="auth-name"
                    type="text"
                    placeholder="Your Name"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    required={!isLogin}
                    className="input-glow"
                    style={{
                      flex: 1,
                      background: "transparent",
                      border: "none",
                      color: "white",
                      fontSize: "1rem",
                      outline: "none",
                    }}
                  />
                  <User color="var(--text-secondary)" size={18} />
                </div>
              </div>
            )}

            <div style={{ display: "flex", flexDirection: "column", gap: "0.5rem" }}>
              <label
                htmlFor="auth-email"
                style={{
                  fontSize: "0.75rem",
                  fontWeight: 700,
                  color: "#9d4edd",
                  letterSpacing: "1px",
                }}
              >
                IDENTITY ACCESS
              </label>
              <div
                style={{
                  display: "flex",
                  alignItems: "center",
                  background: "rgba(0,0,0,0.3)",
                  border: "1px solid rgba(255,255,255,0.05)",
                  borderRadius: "8px",
                  padding: "0.75rem 1rem",
                }}
              >
                <input
                  id="auth-email"
                  type="email"
                  placeholder="email@example.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  required
                  className="input-glow"
                  style={{
                    flex: 1,
                    background: "transparent",
                    border: "none",
                    color: "white",
                    fontSize: "1rem",
                    outline: "none",
                  }}
                />
                <AtSign color="var(--text-secondary)" size={18} />
              </div>
            </div>

            <div style={{ display: "flex", flexDirection: "column", gap: "0.5rem" }}>
              <label
                htmlFor="auth-password"
                style={{
                  fontSize: "0.75rem",
                  fontWeight: 700,
                  color: "#9d4edd",
                  letterSpacing: "1px",
                }}
              >
                CODED KEY
              </label>
              <div
                style={{
                  display: "flex",
                  alignItems: "center",
                  background: "rgba(0,0,0,0.3)",
                  border: "1px solid rgba(255,255,255,0.05)",
                  borderRadius: "8px",
                  padding: "0.75rem 1rem",
                }}
              >
                <input
                  id="auth-password"
                  type="password"
                  placeholder="••••••••"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  minLength={6}
                  className="input-glow"
                  style={{
                    flex: 1,
                    background: "transparent",
                    border: "none",
                    color: "white",
                    fontSize: "1rem",
                    outline: "none",
                    letterSpacing: "4px",
                  }}
                />
                <Lock color="var(--text-secondary)" size={18} />
              </div>
            </div>

            <button
              type="submit"
              disabled={loading}
              className="btn-primary"
              style={{
                marginTop: "0.5rem",
                padding: "1rem",
                borderRadius: "8px",
                fontSize: "0.9rem",
                letterSpacing: "1px",
                opacity: loading ? 0.7 : 1,
                cursor: loading ? "not-allowed" : "pointer",
              }}
            >
              {loading
                ? isLogin
                  ? "AUTHENTICATING..."
                  : "CREATING ACCOUNT..."
                : isLogin
                  ? "INITIALIZE SESSION"
                  : "CREATE CONDUIT"}
            </button>
          </form>
        </div>

        <p
          style={{
            marginTop: "3rem",
            fontSize: "0.7rem",
            color: "var(--text-secondary)",
            letterSpacing: "3px",
            fontWeight: 600,
            textAlign: "center",
            textTransform: "uppercase",
          }}
        >
          JWT SECURED • SPRING BOOT BACKEND
        </p>
      </motion.div>
    </div>
  );
};

export default AuthPage;
