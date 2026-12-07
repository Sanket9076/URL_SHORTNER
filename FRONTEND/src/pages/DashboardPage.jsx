import React, { useMemo, useState } from "react";
import { motion } from "framer-motion";
import {
  Zap,
  TrendingUp,
  Code as CodeIcon,
  Globe,
  Copy,
  Check,
  BarChart2,
  LayoutGrid,
  Link2,
  Plus,
  Home,
} from "lucide-react";
import { LineChart, Line, BarChart, Bar, ResponsiveContainer } from "recharts";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useNavigate } from "@tanstack/react-router";
import { createShortUrl } from "../api/shortUrl.api";
import { getAllUserUrls } from "../api/user.api";
import { API_URL } from "../utils/axiosInstance";

const StatCard = ({ title, value, icon: Icon, chart: ChartComponent, color, delay }) => (
  <motion.div
    initial={{ opacity: 0, y: 20 }}
    animate={{ opacity: 1, y: 0 }}
    transition={{ duration: 0.5, delay }}
    className="glass"
    style={{
      padding: "1.25rem",
      borderRadius: "16px",
      display: "flex",
      flexDirection: "column",
      gap: "1rem",
      position: "relative",
      overflow: "hidden",
    }}
  >
    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
      <span
        style={{
          fontSize: "0.75rem",
          fontWeight: 800,
          letterSpacing: "1px",
          color: "var(--text-secondary)",
        }}
      >
        {title}
      </span>
      <Icon size={16} color={color} />
    </div>
    <div style={{ fontSize: "2rem", fontWeight: 800 }}>{value}</div>
    {ChartComponent && (
      <div style={{ height: "45px", width: "100%", marginTop: "auto" }}>{ChartComponent}</div>
    )}
  </motion.div>
);

const RecentActivityItem = ({ item, onCopy, copiedId }) => {
  const fullShort = `${API_URL}/${item.shortUrl}`;
  const isCopied = copiedId === item.id;

  return (
    <div
      className="glass"
      style={{
        padding: "1rem",
        borderRadius: "12px",
        display: "flex",
        alignItems: "center",
        gap: "1rem",
      }}
    >
      <div
        style={{
          width: "40px",
          height: "40px",
          borderRadius: "8px",
          background: "rgba(0,240,255,0.1)",
          display: "flex",
          alignItems: "center",
          justifyContent: "center",
          flexShrink: 0,
        }}
      >
        <Zap size={20} color="var(--accent-cyan)" />
      </div>
      <div
        style={{
          flex: 1,
          minWidth: 0,
          display: "flex",
          flexDirection: "column",
          gap: "0.25rem",
        }}
      >
        <a
          href={fullShort}
          target="_blank"
          rel="noopener noreferrer"
          style={{
            fontWeight: 700,
            color: "var(--accent-cyan)",
            fontSize: "0.95rem",
            textDecoration: "none",
            overflow: "hidden",
            textOverflow: "ellipsis",
            whiteSpace: "nowrap",
          }}
        >
          /{item.shortUrl}
        </a>
        <span
          style={{
            fontSize: "0.75rem",
            color: "var(--text-secondary)",
            overflow: "hidden",
            textOverflow: "ellipsis",
            whiteSpace: "nowrap",
          }}
        >
          {item.fullUrl}
        </span>
      </div>
      <div style={{ display: "flex", alignItems: "center", gap: "0.75rem", flexShrink: 0 }}>
        <div style={{ display: "flex", flexDirection: "column", alignItems: "flex-end" }}>
          <span style={{ fontSize: "0.7rem", color: "var(--text-secondary)", fontWeight: 700 }}>
            CLICKS
          </span>
          <span style={{ fontWeight: 800 }}>{item.clicks}</span>
        </div>
        <Link
          to="/links/$id/analytics"
          params={{ id: item.id }}
          title="View analytics"
          style={{
            background: "rgba(157, 78, 221, 0.12)",
            border: "none",
            padding: "0.5rem",
            borderRadius: "8px",
            cursor: "pointer",
            color: "var(--accent-purple)",
            display: "flex",
            alignItems: "center",
          }}
        >
          <BarChart2 size={14} />
        </Link>
        <button
          type="button"
          onClick={() => onCopy(fullShort, item.id)}
          title="Copy short link"
          style={{
            background: isCopied ? "rgba(0, 240, 255, 0.2)" : "rgba(255,255,255,0.05)",
            border: "none",
            padding: "0.5rem",
            borderRadius: "8px",
            cursor: "pointer",
            color: isCopied ? "var(--accent-cyan)" : "var(--text-secondary)",
          }}
        >
          {isCopied ? <Check size={14} /> : <Copy size={14} />}
        </button>
      </div>
    </div>
  );
};

export const BottomNav = ({ active = "dashboard", onFocusInput }) => {
  const navigate = useNavigate();

  return (
    <div
      style={{
        position: "fixed",
        bottom: 0,
        left: 0,
        right: 0,
        background: "rgba(15, 17, 26, 0.9)",
        backdropFilter: "blur(10px)",
        borderTop: "1px solid rgba(255,255,255,0.05)",
        padding: "0.6rem 1rem 1.1rem",
        display: "flex",
        justifyContent: "center",
        zIndex: 50,
      }}
    >
      <div
        style={{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          width: "100%",
          maxWidth: "400px",
          position: "relative",
        }}
      >
        <Link
          to="/dashboard"
          style={{
            display: "flex",
            flexDirection: "column",
            alignItems: "center",
            gap: "0.25rem",
            color: active === "dashboard" ? "var(--accent-purple)" : "var(--text-secondary)",
            textDecoration: "none",
          }}
        >
          <LayoutGrid size={20} />
          <span style={{ fontSize: "0.6rem", fontWeight: 800 }}>DASH</span>
        </Link>

        <button
          type="button"
          onClick={onFocusInput || (() => navigate({ to: "/dashboard" }))}
          title="Create new short URL"
          style={{
            transform: "translateY(-16px)",
            background: "var(--accent-purple)",
            padding: "0.9rem",
            borderRadius: "16px",
            color: "white",
            boxShadow: "0 8px 24px rgba(157,78,221,0.4)",
            cursor: "pointer",
            border: "none",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
          }}
        >
          <Plus size={22} />
        </button>

        <Link
          to="/links"
          style={{
            display: "flex",
            flexDirection: "column",
            alignItems: "center",
            gap: "0.25rem",
            color: active === "links" ? "var(--accent-purple)" : "var(--text-secondary)",
            textDecoration: "none",
          }}
        >
          <Link2 size={20} />
          <span style={{ fontSize: "0.6rem", fontWeight: 800 }}>LINKS</span>
        </Link>

        <Link
          to="/"
          style={{
            display: "flex",
            flexDirection: "column",
            alignItems: "center",
            gap: "0.25rem",
            color: "var(--text-secondary)",
            textDecoration: "none",
          }}
        >
          <Home size={20} />
          <span style={{ fontSize: "0.6rem", fontWeight: 800 }}>HOME</span>
        </Link>
      </div>
    </div>
  );
};

const DashboardPage = () => {
  const [url, setUrl] = useState("");
  const [slug, setSlug] = useState("");
  const [showAdvanced, setShowAdvanced] = useState(false);
  const [expiresAt, setExpiresAt] = useState("");
  const [maxClicks, setMaxClicks] = useState("");
  const [password, setPassword] = useState("");
  const [shortUrl, setShortUrl] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [copiedId, setCopiedId] = useState(null);
  const queryClient = useQueryClient();

  const { data } = useQuery({
    queryKey: ["userUrls"],
    queryFn: getAllUserUrls,
    refetchInterval: 30000,
  });

  const urls = useMemo(() => data?.urls || [], [data]);

  const totalClicks = useMemo(
    () => urls.reduce((sum, item) => sum + (item.clicks || 0), 0),
    [urls]
  );

  const topLink = useMemo(() => {
    if (urls.length === 0) return "None yet";
    const sorted = [...urls].sort((a, b) => (b.clicks || 0) - (a.clicks || 0));
    return `/${sorted[0].shortUrl} (${sorted[0].clicks} clicks)`;
  }, [urls]);

  const chartSeries = useMemo(() => {
    if (urls.length === 0) return [{ name: "Empty", clicks: 0 }];
    return [...urls]
      .slice(0, 7)
      .reverse()
      .map((item) => ({
        name: item.shortUrl,
        clicks: item.clicks || 0,
      }));
  }, [urls]);

  const handleShorten = async (e) => {
    e.preventDefault();
    if (!url.trim()) return;
    setLoading(true);
    setError("");
    setShortUrl("");
    try {
      const result = await createShortUrl(url, slug, {
        expiresAt: expiresAt || undefined,
        maxClicks: maxClicks || undefined,
        password: password || undefined,
      });
      setShortUrl(result.shortUrl);
      setUrl("");
      setSlug("");
      setExpiresAt("");
      setMaxClicks("");
      setPassword("");
      queryClient.invalidateQueries({ queryKey: ["userUrls"] });
    } catch (err) {
      setError(err.message || "Failed to shorten URL");
    } finally {
      setLoading(false);
    }
  };

  const handleCopy = (value, id) => {
    navigator.clipboard.writeText(value);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 2000);
  };

  return (
    <div
      style={{
        minHeight: "100vh",
        padding: "2rem 1rem 8rem",
        display: "flex",
        flexDirection: "column",
        alignItems: "center",
      }}
    >
      <div
        style={{
          width: "100%",
          maxWidth: "520px",
          display: "flex",
          flexDirection: "column",
          gap: "2rem",
        }}
      >
        {/* Header */}
        <div>
          <h1 style={{ fontSize: "2.5rem", fontWeight: 800, margin: 0, letterSpacing: "-1px" }}>
            Compress your <span style={{ color: "var(--accent-purple)" }}>reach.</span>
          </h1>
        </div>

        {/* Shortener Input */}
        <form
          onSubmit={handleShorten}
          style={{
            background: "rgba(0,0,0,0.4)",
            padding: "0.75rem",
            borderRadius: "12px",
            border: "1px solid rgba(255,255,255,0.05)",
            display: "flex",
            flexDirection: "column",
            gap: "0.6rem",
          }}
        >
          <div style={{ display: "flex", alignItems: "center", padding: "0.4rem 0.75rem", gap: "0.5rem" }}>
            <CodeIcon size={18} color="var(--text-secondary)" />
            <input
              id="dashboard-url-input"
              type="url"
              placeholder="Paste your long URL here..."
              value={url}
              onChange={(e) => setUrl(e.target.value)}
              required
              className="input-glow"
              style={{
                flex: 1,
                background: "transparent",
                border: "none",
                color: "white",
                outline: "none",
              }}
            />
          </div>

          <div
            style={{
              display: "flex",
              alignItems: "center",
              padding: "0.4rem 0.75rem",
              gap: "0.5rem",
              borderTop: "1px solid rgba(255,255,255,0.05)",
            }}
          >
            <span style={{ fontSize: "0.75rem", color: "var(--text-secondary)", fontWeight: 700 }}>
              /
            </span>
            <input
              type="text"
              placeholder="Custom slug (optional)"
              value={slug}
              onChange={(e) => setSlug(e.target.value)}
              className="input-glow"
              style={{
                flex: 1,
                background: "transparent",
                border: "none",
                color: "white",
                outline: "none",
                fontSize: "0.9rem",
              }}
            />
          </div>

          <div
            style={{
              display: "flex",
              alignItems: "center",
              justifyContent: "space-between",
              padding: "0.25rem 0.75rem",
            }}
          >
            <button
              type="button"
              onClick={() => setShowAdvanced((prev) => !prev)}
              style={{
                background: "transparent",
                border: "none",
                color: "var(--accent-cyan)",
                fontSize: "0.75rem",
                fontWeight: 700,
                cursor: "pointer",
                padding: 0,
              }}
            >
              {showAdvanced ? "− Hide advanced options" : "+ Expiry, click limit & password"}
            </button>
          </div>

          {showAdvanced && (
            <div
              style={{
                display: "grid",
                gridTemplateColumns: "repeat(auto-fit, minmax(140px, 1fr))",
                gap: "0.6rem",
                padding: "0.5rem 0.75rem",
                borderTop: "1px solid rgba(255,255,255,0.05)",
              }}
            >
              <div style={{ display: "flex", flexDirection: "column", gap: "0.25rem" }}>
                <label style={{ fontSize: "0.65rem", color: "var(--text-secondary)", fontWeight: 700 }}>
                  EXPIRES AT
                </label>
                <input
                  type="datetime-local"
                  value={expiresAt}
                  onChange={(e) => setExpiresAt(e.target.value)}
                  style={{
                    background: "rgba(255,255,255,0.05)",
                    border: "1px solid rgba(255,255,255,0.08)",
                    borderRadius: "6px",
                    color: "white",
                    padding: "0.45rem",
                    fontSize: "0.75rem",
                  }}
                />
              </div>
              <div style={{ display: "flex", flexDirection: "column", gap: "0.25rem" }}>
                <label style={{ fontSize: "0.65rem", color: "var(--text-secondary)", fontWeight: 700 }}>
                  MAX CLICKS
                </label>
                <input
                  type="number"
                  min={1}
                  placeholder="Unlimited"
                  value={maxClicks}
                  onChange={(e) => setMaxClicks(e.target.value)}
                  style={{
                    background: "rgba(255,255,255,0.05)",
                    border: "1px solid rgba(255,255,255,0.08)",
                    borderRadius: "6px",
                    color: "white",
                    padding: "0.45rem",
                    fontSize: "0.75rem",
                  }}
                />
              </div>
              <div style={{ display: "flex", flexDirection: "column", gap: "0.25rem" }}>
                <label style={{ fontSize: "0.65rem", color: "var(--text-secondary)", fontWeight: 700 }}>
                  PASSWORD
                </label>
                <input
                  type="password"
                  placeholder="Optional"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  style={{
                    background: "rgba(255,255,255,0.05)",
                    border: "1px solid rgba(255,255,255,0.08)",
                    borderRadius: "6px",
                    color: "white",
                    padding: "0.45rem",
                    fontSize: "0.75rem",
                  }}
                />
              </div>
            </div>
          )}

          <button
            type="submit"
            disabled={loading}
            style={{
              width: "100%",
              padding: "1rem",
              background: "var(--accent-purple)",
              color: "white",
              border: "none",
              borderRadius: "8px",
              fontWeight: 800,
              display: "flex",
              justifyContent: "center",
              alignItems: "center",
              gap: "0.5rem",
              cursor: loading ? "not-allowed" : "pointer",
              opacity: loading ? 0.7 : 1,
            }}
          >
            {loading ? "SHORTENING..." : "SHORTEN"} <Zap size={16} />
          </button>

          {error && (
            <div
              style={{
                marginTop: "0.4rem",
                color: "#ff4d4d",
                fontSize: "0.85rem",
                textAlign: "center",
                background: "rgba(255, 0, 0, 0.1)",
                padding: "0.75rem",
                borderRadius: "8px",
              }}
            >
              {error}
            </div>
          )}

          {shortUrl && (
            <div
              style={{
                marginTop: "0.4rem",
                background: "rgba(0, 240, 255, 0.1)",
                border: "1px solid rgba(0, 240, 255, 0.2)",
                padding: "1rem",
                borderRadius: "8px",
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                gap: "0.75rem",
              }}
            >
              <div style={{ display: "flex", flexDirection: "column", gap: "0.25rem", minWidth: 0 }}>
                <span style={{ fontSize: "0.7rem", color: "var(--accent-cyan)", fontWeight: 800 }}>
                  YOUR SHORT URL
                </span>
                <a
                  href={shortUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  style={{
                    color: "white",
                    fontWeight: 700,
                    textDecoration: "none",
                    fontSize: "1.05rem",
                    wordBreak: "break-all",
                  }}
                >
                  {shortUrl}
                </a>
              </div>
              <div
            style={{
              display: "flex",
              alignItems: "center",
              justifyContent: "space-between",
              padding: "0.25rem 0.75rem",
            }}
          >
            <button
              type="button"
              onClick={() => setShowAdvanced((prev) => !prev)}
              style={{
                background: "transparent",
                border: "none",
                color: "var(--accent-cyan)",
                fontSize: "0.75rem",
                fontWeight: 700,
                cursor: "pointer",
                padding: 0,
              }}
            >
              {showAdvanced ? "− Hide advanced options" : "+ Expiry, click limit & password"}
            </button>
          </div>

          {showAdvanced && (
            <div
              style={{
                display: "grid",
                gridTemplateColumns: "repeat(auto-fit, minmax(140px, 1fr))",
                gap: "0.6rem",
                padding: "0.5rem 0.75rem",
                borderTop: "1px solid rgba(255,255,255,0.05)",
              }}
            >
              <div style={{ display: "flex", flexDirection: "column", gap: "0.25rem" }}>
                <label style={{ fontSize: "0.65rem", color: "var(--text-secondary)", fontWeight: 700 }}>
                  EXPIRES AT
                </label>
                <input
                  type="datetime-local"
                  value={expiresAt}
                  onChange={(e) => setExpiresAt(e.target.value)}
                  style={{
                    background: "rgba(255,255,255,0.05)",
                    border: "1px solid rgba(255,255,255,0.08)",
                    borderRadius: "6px",
                    color: "white",
                    padding: "0.45rem",
                    fontSize: "0.75rem",
                  }}
                />
              </div>
              <div style={{ display: "flex", flexDirection: "column", gap: "0.25rem" }}>
                <label style={{ fontSize: "0.65rem", color: "var(--text-secondary)", fontWeight: 700 }}>
                  MAX CLICKS
                </label>
                <input
                  type="number"
                  min={1}
                  placeholder="Unlimited"
                  value={maxClicks}
                  onChange={(e) => setMaxClicks(e.target.value)}
                  style={{
                    background: "rgba(255,255,255,0.05)",
                    border: "1px solid rgba(255,255,255,0.08)",
                    borderRadius: "6px",
                    color: "white",
                    padding: "0.45rem",
                    fontSize: "0.75rem",
                  }}
                />
              </div>
              <div style={{ display: "flex", flexDirection: "column", gap: "0.25rem" }}>
                <label style={{ fontSize: "0.65rem", color: "var(--text-secondary)", fontWeight: 700 }}>
                  PASSWORD
                </label>
                <input
                  type="password"
                  placeholder="Optional"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  style={{
                    background: "rgba(255,255,255,0.05)",
                    border: "1px solid rgba(255,255,255,0.08)",
                    borderRadius: "6px",
                    color: "white",
                    padding: "0.45rem",
                    fontSize: "0.75rem",
                  }}
                />
              </div>
            </div>
          )}

          <button
                type="button"
                onClick={() => handleCopy(shortUrl, "created")}
                style={{
                  background: "rgba(255,255,255,0.1)",
                  border: "none",
                  padding: "0.5rem",
                  borderRadius: "8px",
                  cursor: "pointer",
                  color: copiedId === "created" ? "var(--accent-cyan)" : "white",
                  flexShrink: 0,
                }}
              >
                {copiedId === "created" ? <Check size={16} /> : <Copy size={16} />}
              </button>
            </div>
          )}
        </form>

        {/* Stats Grid */}
        <div style={{ display: "flex", flexDirection: "column", gap: "1rem" }}>
          <StatCard
            title="TOTAL CLICKS"
            value={totalClicks.toLocaleString()}
            icon={TrendingUp}
            color="var(--accent-cyan)"
            delay={0.1}
            chart={
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={chartSeries}>
                  <Line
                    type="monotone"
                    dataKey="clicks"
                    stroke="var(--accent-cyan)"
                    strokeWidth={3}
                    dot={false}
                  />
                </LineChart>
              </ResponsiveContainer>
            }
          />
          <StatCard
            title="ACTIVE LINKS"
            value={urls.length}
            icon={CodeIcon}
            color="var(--accent-cyan)"
            delay={0.2}
            chart={
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={chartSeries}>
                  <Bar dataKey="clicks" fill="var(--accent-purple)" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            }
          />
          <StatCard
            title="TOP PERFORMING LINK"
            value={<span style={{ fontSize: "1.15rem" }}>{topLink}</span>}
            icon={Globe}
            color="var(--accent-cyan)"
            delay={0.3}
          />
        </div>

        {/* Recent Activity */}
        <div style={{ paddingBottom: "2rem" }}>
          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
              marginBottom: "1rem",
            }}
          >
            <div style={{ display: "flex", alignItems: "center", gap: "0.5rem" }}>
              <div
                style={{
                  width: "4px",
                  height: "24px",
                  background: "var(--accent-purple)",
                  borderRadius: "2px",
                }}
              ></div>
              <h2 style={{ fontSize: "1.2rem", fontWeight: 800, margin: 0 }}>Recent Activity</h2>
            </div>
            <Link
              to="/links"
              style={{
                fontSize: "0.75rem",
                fontWeight: 800,
                color: "var(--accent-purple)",
                letterSpacing: "1px",
                textDecoration: "none",
              }}
            >
              VIEW ALL
            </Link>
          </div>

          {urls.length === 0 ? (
            <div
              className="glass"
              style={{
                padding: "1.5rem",
                borderRadius: "12px",
                textAlign: "center",
                color: "var(--text-secondary)",
                fontSize: "0.9rem",
              }}
            >
              No shortened links yet. Create your first one above!
            </div>
          ) : (
            <div style={{ display: "flex", flexDirection: "column", gap: "0.75rem" }}>
              {urls.slice(0, 5).map((item) => (
                <RecentActivityItem
                  key={item.id}
                  item={item}
                  onCopy={handleCopy}
                  copiedId={copiedId}
                />
              ))}
            </div>
          )}
        </div>
      </div>

      <BottomNav
        active="dashboard"
        onFocusInput={() => document.getElementById("dashboard-url-input")?.focus()}
      />
    </div>
  );
};

export default DashboardPage;
