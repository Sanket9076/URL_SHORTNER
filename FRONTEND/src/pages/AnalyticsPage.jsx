import React, { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, useParams } from "@tanstack/react-router";
import {
  ArrowLeft,
  Calendar,
  ExternalLink,
  GitBranch,
  Globe,
  Monitor,
  MousePointerClick,
  Share2,
} from "lucide-react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { getUrlAnalytics } from "../api/shortUrl.api";
import { API_URL } from "../utils/axiosInstance";
import { BottomNav } from "./DashboardPage";

const PIE_COLORS = ["#00f0ff", "#9d4edd", "#ff6b6b", "#ffd166", "#06d6a0"];

const ChartPanel = ({ title, icon: Icon, children, empty }) => (
  <div
    className="glass"
    style={{
      padding: "1.25rem",
      borderRadius: "16px",
      display: "flex",
      flexDirection: "column",
      gap: "1rem",
    }}
  >
    <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between" }}>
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
      <Icon size={16} color="var(--accent-cyan)" />
    </div>
    {empty ? (
      <div
        style={{
          height: "200px",
          display: "flex",
          alignItems: "center",
          justifyContent: "center",
          color: "var(--text-secondary)",
          fontSize: "0.85rem",
        }}
      >
        No click data in this date range yet.
      </div>
    ) : (
      <div style={{ width: "100%", height: "220px" }}>{children}</div>
    )}
  </div>
);

const AnalyticsPage = () => {
  const { id } = useParams({ strict: false });
  const [days, setDays] = useState(30);
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");

  const usingCustomRange = Boolean(fromDate && toDate);

  const { data, isLoading, isError, error } = useQuery({
    queryKey: ["urlAnalytics", id, days, fromDate, toDate],
    queryFn: () =>
      getUrlAnalytics(id, usingCustomRange ? { from: fromDate, to: toDate } : { days }),
    enabled: Boolean(id),
  });

  const fullShortUrl = data ? `${API_URL}/${data.shortUrl}` : "";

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
          maxWidth: "820px",
          display: "flex",
          flexDirection: "column",
          gap: "1.5rem",
        }}
      >
        {/* Top bar */}
        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: "1rem" }}>
          <Link
            to="/links"
            style={{
              display: "inline-flex",
              alignItems: "center",
              gap: "0.4rem",
              color: "var(--text-secondary)",
              textDecoration: "none",
              fontSize: "0.85rem",
              fontWeight: 700,
            }}
          >
            <ArrowLeft size={16} />
            <span>BACK TO LINKS</span>
          </Link>

          <div style={{ display: "flex", gap: "0.5rem", flexWrap: "wrap", alignItems: "center" }}>
            {[7, 30, 90, 365].map((preset) => (
              <button
                key={preset}
                type="button"
                onClick={() => {
                  setFromDate("");
                  setToDate("");
                  setDays(preset);
                }}
                style={{
                  padding: "0.45rem 0.8rem",
                  borderRadius: "8px",
                  border: "1px solid rgba(255,255,255,0.1)",
                  background:
                    !usingCustomRange && days === preset
                      ? "var(--accent-purple)"
                      : "rgba(255,255,255,0.05)",
                  color: "white",
                  fontWeight: 700,
                  fontSize: "0.75rem",
                  cursor: "pointer",
                }}
              >
                {preset}D
              </button>
            ))}
          </div>
        </div>

        {/* Custom Date Range Filter */}
        <div
          className="glass"
          style={{
            padding: "0.9rem 1rem",
            borderRadius: "12px",
            display: "flex",
            flexWrap: "wrap",
            gap: "0.75rem",
            alignItems: "center",
            justifyContent: "space-between",
          }}
        >
          <div style={{ display: "flex", alignItems: "center", gap: "0.5rem", color: "var(--text-secondary)", fontSize: "0.8rem", fontWeight: 700 }}>
            <Calendar size={15} />
            <span>CUSTOM RANGE</span>
          </div>
          <div style={{ display: "flex", gap: "0.6rem", flexWrap: "wrap", alignItems: "center" }}>
            <input
              type="date"
              value={fromDate}
              onChange={(e) => setFromDate(e.target.value)}
              style={{
                background: "rgba(0,0,0,0.35)",
                border: "1px solid rgba(255,255,255,0.1)",
                borderRadius: "8px",
                color: "white",
                padding: "0.4rem 0.6rem",
                fontSize: "0.8rem",
              }}
            />
            <span style={{ color: "var(--text-secondary)", fontSize: "0.8rem" }}>to</span>
            <input
              type="date"
              value={toDate}
              onChange={(e) => setToDate(e.target.value)}
              style={{
                background: "rgba(0,0,0,0.35)",
                border: "1px solid rgba(255,255,255,0.1)",
                borderRadius: "8px",
                color: "white",
                padding: "0.4rem 0.6rem",
                fontSize: "0.8rem",
              }}
            />
            {usingCustomRange && (
              <button
                type="button"
                onClick={() => {
                  setFromDate("");
                  setToDate("");
                }}
                style={{
                  background: "rgba(255,255,255,0.08)",
                  border: "none",
                  borderRadius: "8px",
                  color: "white",
                  padding: "0.4rem 0.7rem",
                  fontSize: "0.75rem",
                  cursor: "pointer",
                }}
              >
                Clear
              </button>
            )}
          </div>
        </div>

        {isLoading && (
          <div style={{ textAlign: "center", color: "var(--text-secondary)", padding: "3rem" }}>
            Loading analytics...
          </div>
        )}

        {isError && (
          <div
            style={{
              color: "#ff4d4d",
              background: "rgba(255,0,0,0.1)",
              padding: "1rem",
              borderRadius: "10px",
              textAlign: "center",
            }}
          >
            {error?.message || "Unable to load analytics"}
          </div>
        )}

        {data && (
          <>
            {/* Summary Header */}
            <div
              className="glass"
              style={{
                padding: "1.5rem",
                borderRadius: "16px",
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                flexWrap: "wrap",
                gap: "1rem",
              }}
            >
              <div style={{ display: "flex", flexDirection: "column", gap: "0.35rem", minWidth: 0 }}>
                <a
                  href={fullShortUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  style={{
                    fontSize: "1.4rem",
                    fontWeight: 800,
                    color: "var(--accent-cyan)",
                    textDecoration: "none",
                    display: "inline-flex",
                    alignItems: "center",
                    gap: "0.4rem",
                  }}
                >
                  <span>/{data.shortUrl}</span>
                  <ExternalLink size={16} />
                </a>
                <span
                  style={{
                    color: "var(--text-secondary)",
                    fontSize: "0.85rem",
                    wordBreak: "break-all",
                  }}
                >
                  {data.fullUrl}
                </span>
              </div>
              <div style={{ textAlign: "right" }}>
                <div style={{ fontSize: "0.7rem", fontWeight: 800, color: "var(--text-secondary)", letterSpacing: "1px" }}>
                  RANGE CLICKS
                </div>
                <div style={{ fontSize: "2.2rem", fontWeight: 800 }}>{data.totalClicks}</div>
              </div>
            </div>

            {/* Clicks Over Time */}
            <ChartPanel
              title="CLICKS OVER TIME"
              icon={MousePointerClick}
              empty={!data.clicksOverTime || data.clicksOverTime.length === 0}
            >
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={data.clicksOverTime}>
                  <CartesianGrid stroke="rgba(255,255,255,0.06)" />
                  <XAxis dataKey="date" stroke="#a0a5ba" fontSize={11} />
                  <YAxis stroke="#a0a5ba" fontSize={11} allowDecimals={false} />
                  <Tooltip
                    contentStyle={{
                      backgroundColor: "#161823",
                      border: "1px solid rgba(255,255,255,0.1)",
                      borderRadius: "8px",
                    }}
                  />
                  <Line
                    type="monotone"
                    dataKey="clicks"
                    stroke="#00f0ff"
                    strokeWidth={3}
                    dot={{ r: 3 }}
                  />
                </LineChart>
              </ResponsiveContainer>
            </ChartPanel>

            {/* Devices & Browsers */}
            <div
              style={{
                display: "grid",
                gridTemplateColumns: "repeat(auto-fit, minmax(300px, 1fr))",
                gap: "1.25rem",
              }}
            >
              <ChartPanel
                title="DEVICES"
                icon={Monitor}
                empty={!data.devices || data.devices.length === 0}
              >
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie
                      data={data.devices}
                      dataKey="count"
                      nameKey="name"
                      cx="50%"
                      cy="50%"
                      outerRadius={75}
                      label={({ name, count }) => `${name}: ${count}`}
                    >
                      {data.devices.map((entry, idx) => (
                        <Cell key={entry.name} fill={PIE_COLORS[idx % PIE_COLORS.length]} />
                      ))}
                    </Pie>
                    <Tooltip
                      contentStyle={{
                        backgroundColor: "#161823",
                        border: "1px solid rgba(255,255,255,0.1)",
                        borderRadius: "8px",
                      }}
                    />
                  </PieChart>
                </ResponsiveContainer>
              </ChartPanel>

              <ChartPanel
                title="BROWSERS"
                icon={Globe}
                empty={!data.browsers || data.browsers.length === 0}
              >
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.browsers}>
                    <CartesianGrid stroke="rgba(255,255,255,0.06)" />
                    <XAxis dataKey="name" stroke="#a0a5ba" fontSize={11} />
                    <YAxis stroke="#a0a5ba" fontSize={11} allowDecimals={false} />
                    <Tooltip
                      contentStyle={{
                        backgroundColor: "#161823",
                        border: "1px solid rgba(255,255,255,0.1)",
                        borderRadius: "8px",
                      }}
                    />
                    <Bar dataKey="count" fill="#9d4edd" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </ChartPanel>

              <ChartPanel
                title="COUNTRIES"
                icon={Globe}
                empty={!data.countries || data.countries.length === 0}
              >
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.countries}>
                    <CartesianGrid stroke="rgba(255,255,255,0.06)" />
                    <XAxis dataKey="name" stroke="#a0a5ba" fontSize={11} />
                    <YAxis stroke="#a0a5ba" fontSize={11} allowDecimals={false} />
                    <Tooltip
                      contentStyle={{
                        backgroundColor: "#161823",
                        border: "1px solid rgba(255,255,255,0.1)",
                        borderRadius: "8px",
                      }}
                    />
                    <Bar dataKey="count" fill="#00f0ff" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </ChartPanel>

              <ChartPanel
                title="TOP REFERRERS"
                icon={Share2}
                empty={!data.topReferrers || data.topReferrers.length === 0}
              >
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.topReferrers}>
                    <CartesianGrid stroke="rgba(255,255,255,0.06)" />
                    <XAxis dataKey="name" stroke="#a0a5ba" fontSize={11} />
                    <YAxis stroke="#a0a5ba" fontSize={11} allowDecimals={false} />
                    <Tooltip
                      contentStyle={{
                        backgroundColor: "#161823",
                        border: "1px solid rgba(255,255,255,0.1)",
                        borderRadius: "8px",
                      }}
                    />
                    <Bar dataKey="count" fill="#06d6a0" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </ChartPanel>

              <ChartPanel
                title="SMART LINK VARIANTS"
                icon={GitBranch}
                empty={!data.variants || data.variants.length === 0}
              >
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.variants}>
                    <CartesianGrid stroke="rgba(255,255,255,0.06)" />
                    <XAxis dataKey="name" stroke="#a0a5ba" fontSize={11} />
                    <YAxis stroke="#a0a5ba" fontSize={11} allowDecimals={false} />
                    <Tooltip
                      contentStyle={{
                        backgroundColor: "#161823",
                        border: "1px solid rgba(255,255,255,0.1)",
                        borderRadius: "8px",
                      }}
                    />
                    <Bar dataKey="count" fill="#ffd166" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </ChartPanel>
            </div>
          </>
        )}
      </div>

      <BottomNav active="links" />
    </div>
  );
};

export default AnalyticsPage;
