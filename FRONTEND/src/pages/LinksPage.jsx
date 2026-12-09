import React, { useMemo, useState } from "react";
import { motion } from "framer-motion";
import {
  Search,
  Filter,
  Plus,
  Trash2,
  Copy,
  Check,
  ExternalLink,
  BarChart2,
  QrCode,
  Edit2,
  GitBranch,
  Lock,
  Clock,
  Download,
  X,
  ChevronLeft,
  ChevronRight,
} from "lucide-react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useNavigate } from "@tanstack/react-router";
import { getAllUserUrls } from "../api/user.api";
import {
  deleteShortUrl,
  getQrDownloadUrl,
  updateRoutingRules,
  updateShortUrlDestination,
} from "../api/shortUrl.api";
import { API_URL } from "../utils/axiosInstance";
import { BottomNav } from "./DashboardPage";

const formatDate = (dateString) => {
  if (!dateString) return "RECENT";
  const date = new Date(dateString);
  if (Number.isNaN(date.getTime())) return "RECENT";
  return date
    .toLocaleDateString("en-US", {
      month: "short",
      day: "2-digit",
      year: "numeric",
    })
    .toUpperCase();
};

const LinkCard = ({
  item,
  delay,
  onCopy,
  onDelete,
  onOpenQr,
  onOpenEdit,
  onOpenRules,
  copiedId,
  deletingId,
}) => {
  const fullShortUrl = `${API_URL}/${item.shortUrl}`;
  const isCopied = copiedId === item.id;
  const isDeleting = deletingId === item.id;

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.35, delay }}
      className="glass"
      style={{
        padding: "1.5rem",
        borderRadius: "12px",
        display: "flex",
        flexDirection: "column",
        gap: "1rem",
        backgroundColor: "rgba(22, 24, 35, 0.9)",
      }}
    >
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start" }}>
        <div style={{ display: "flex", flexDirection: "column", gap: "0.35rem", minWidth: 0, flex: 1 }}>
          <div style={{ display: "flex", alignItems: "center", gap: "0.5rem", flexWrap: "wrap" }}>
            <a
              href={fullShortUrl}
              target="_blank"
              rel="noopener noreferrer"
              style={{
                fontSize: "1.15rem",
                fontWeight: 800,
                color: "var(--accent-cyan)",
                textDecoration: "none",
                display: "inline-flex",
                alignItems: "center",
                gap: "0.4rem",
                wordBreak: "break-all",
              }}
            >
              <span>/{item.shortUrl}</span>
              <ExternalLink size={14} />
            </a>
            {item.passwordProtected && (
              <span
                title="Password protected"
                style={{
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "0.25rem",
                  fontSize: "0.65rem",
                  fontWeight: 700,
                  padding: "0.15rem 0.45rem",
                  borderRadius: "999px",
                  background: "rgba(157, 78, 221, 0.2)",
                  color: "#d8b4fe",
                }}
              >
                <Lock size={11} /> LOCKED
              </span>
            )}
            {item.routingRules && item.routingRules.length > 0 && (
              <span
                title={`${item.routingRules.length} smart routing rule(s)`}
                style={{
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "0.25rem",
                  fontSize: "0.65rem",
                  fontWeight: 700,
                  padding: "0.15rem 0.45rem",
                  borderRadius: "999px",
                  background: "rgba(0, 240, 255, 0.16)",
                  color: "var(--accent-cyan)",
                }}
              >
                <GitBranch size={11} /> SMART ({item.routingRules.length})
              </span>
            )}
            {item.expiresAt && (
              <span
                title={`Expires ${new Date(item.expiresAt).toLocaleString()}`}
                style={{
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "0.25rem",
                  fontSize: "0.65rem",
                  fontWeight: 700,
                  padding: "0.15rem 0.45rem",
                  borderRadius: "999px",
                  background: "rgba(255, 209, 102, 0.15)",
                  color: "#ffd166",
                }}
              >
                <Clock size={11} /> EXPIRES {formatDate(item.expiresAt)}
              </span>
            )}
          </div>
          <span
            style={{
              fontSize: "0.8rem",
              color: "var(--text-secondary)",
              overflow: "hidden",
              textOverflow: "ellipsis",
              whiteSpace: "nowrap",
            }}
          >
            {item.fullUrl}
          </span>
        </div>
      </div>

      <div
        style={{
          display: "flex",
          justifyContent: "space-between",
          alignItems: "center",
          fontSize: "0.7rem",
          fontWeight: 800,
          letterSpacing: "1px",
        }}
      >
        <span style={{ color: "var(--text-secondary)" }}>CREATED {formatDate(item.createdAt)}</span>
        {item.maxClicks && (
          <span style={{ color: "var(--text-secondary)" }}>
            LIMIT: {item.clicks ?? 0}/{item.maxClicks}
          </span>
        )}
      </div>

      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-end", gap: "0.5rem", flexWrap: "wrap" }}>
        <div style={{ display: "flex", alignItems: "baseline", gap: "0.5rem" }}>
          <span style={{ fontSize: "1.8rem", fontWeight: 800, color: "white" }}>
            {item.clicks ?? 0}
          </span>
          <span
            style={{
              fontSize: "0.6rem",
              fontWeight: 800,
              letterSpacing: "1px",
              color: "var(--text-secondary)",
            }}
          >
            TOTAL CLICKS
          </span>
        </div>
        <div style={{ display: "flex", gap: "0.45rem" }}>
          <Link
            to="/links/$id/analytics"
            params={{ id: item.id }}
            title="View analytics"
            style={{
              background: "rgba(157, 78, 221, 0.12)",
              border: "none",
              padding: "0.65rem",
              borderRadius: "8px",
              cursor: "pointer",
              color: "var(--accent-purple)",
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
            }}
          >
            <BarChart2 size={16} />
          </Link>
          <button
            type="button"
            onClick={() => onOpenQr(item)}
            title="QR Code"
            style={{
              background: "rgba(255,255,255,0.05)",
              border: "none",
              padding: "0.65rem",
              borderRadius: "8px",
              cursor: "pointer",
              color: "var(--text-secondary)",
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
            }}
          >
            <QrCode size={16} />
          </button>
          <button
            type="button"
            onClick={() => onOpenRules(item)}
            title="Smart routing rules"
            style={{
              background:
                item.routingRules && item.routingRules.length > 0
                  ? "rgba(0, 240, 255, 0.14)"
                  : "rgba(255,255,255,0.05)",
              border: "none",
              padding: "0.65rem",
              borderRadius: "8px",
              cursor: "pointer",
              color:
                item.routingRules && item.routingRules.length > 0
                  ? "var(--accent-cyan)"
                  : "var(--text-secondary)",
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
            }}
          >
            <GitBranch size={16} />
          </button>
          <button
            type="button"
            onClick={() => onOpenEdit(item)}
            title="Edit destination URL"
            style={{
              background: "rgba(255,255,255,0.05)",
              border: "none",
              padding: "0.65rem",
              borderRadius: "8px",
              cursor: "pointer",
              color: "var(--text-secondary)",
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
            }}
          >
            <Edit2 size={16} />
          </button>
          <button
            type="button"
            onClick={() => onCopy(fullShortUrl, item.id)}
            title="Copy short link"
            style={{
              background: isCopied ? "rgba(0, 240, 255, 0.2)" : "rgba(255,255,255,0.05)",
              border: "none",
              padding: "0.65rem",
              borderRadius: "8px",
              cursor: "pointer",
              color: isCopied ? "var(--accent-cyan)" : "var(--text-secondary)",
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
            }}
          >
            {isCopied ? <Check size={16} /> : <Copy size={16} />}
          </button>
          <button
            type="button"
            onClick={() => onDelete(item.id)}
            disabled={isDeleting}
            title="Delete link"
            style={{
              background: "rgba(255,77,77,0.08)",
              border: "none",
              padding: "0.65rem",
              borderRadius: "8px",
              cursor: isDeleting ? "not-allowed" : "pointer",
              color: "#ff6b6b",
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
              opacity: isDeleting ? 0.5 : 1,
            }}
          >
            <Trash2 size={16} />
          </button>
        </div>
      </div>
    </motion.div>
  );
};

const PAGE_SIZE = 6;

const LinksPage = () => {
  const [search, setSearch] = useState("");
  const [sortByClicks, setSortByClicks] = useState(false);
  const [page, setPage] = useState(1);
  const [copiedId, setCopiedId] = useState(null);
  const [deletingId, setDeletingId] = useState(null);
  const [qrItem, setQrItem] = useState(null);
  const [editItem, setEditItem] = useState(null);
  const [editUrl, setEditUrl] = useState("");
  const [savingEdit, setSavingEdit] = useState(false);
  const [rulesItem, setRulesItem] = useState(null);
  const [draftRules, setDraftRules] = useState([]);
  const [savingRules, setSavingRules] = useState(false);
  const [rulesError, setRulesError] = useState("");
  const [actionError, setActionError] = useState("");
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const { data, isLoading, isError, error } = useQuery({
    queryKey: ["userUrls"],
    queryFn: getAllUserUrls,
    refetchInterval: 30000,
  });

  const filteredLinks = useMemo(() => {
    const raw = data?.urls || [];
    const term = search.trim().toLowerCase();
    const matched = term
      ? raw.filter(
          (item) =>
            item.shortUrl?.toLowerCase().includes(term) ||
            item.fullUrl?.toLowerCase().includes(term)
        )
      : raw;

    if (sortByClicks) {
      return [...matched].sort((a, b) => (b.clicks || 0) - (a.clicks || 0));
    }
    return matched;
  }, [data, search, sortByClicks]);

  const totalPages = Math.max(1, Math.ceil(filteredLinks.length / PAGE_SIZE));
  const currentPage = Math.min(page, totalPages);
  const pagedLinks = filteredLinks.slice(
    (currentPage - 1) * PAGE_SIZE,
    currentPage * PAGE_SIZE
  );

  const handleCopy = (url, id) => {
    navigator.clipboard.writeText(url);
    setCopiedId(id);
    setTimeout(() => setCopiedId(null), 2000);
  };

  const handleDelete = async (id) => {
    setDeletingId(id);
    setActionError("");
    try {
      await deleteShortUrl(id);
      queryClient.invalidateQueries({ queryKey: ["userUrls"] });
    } catch (err) {
      setActionError(err.message || "Failed to delete URL");
    } finally {
      setDeletingId(null);
    }
  };

  const handleSaveEdit = async (e) => {
    e.preventDefault();
    if (!editItem || !editUrl.trim()) return;
    setSavingEdit(true);
    setActionError("");
    try {
      await updateShortUrlDestination(editItem.id, editUrl);
      setEditItem(null);
      setEditUrl("");
      queryClient.invalidateQueries({ queryKey: ["userUrls"] });
    } catch (err) {
      setActionError(err.message || "Failed to update destination URL");
    } finally {
      setSavingEdit(false);
    }
  };

  const handleOpenRules = (link) => {
    setRulesItem(link);
    setRulesError("");
    setDraftRules(
      (link.routingRules || []).map((rule) => ({
        id: rule.id || "",
        name: rule.name || "",
        type: rule.type || "DEVICE",
        destinationUrl: rule.destinationUrl || "",
        deviceType: rule.deviceType || "IOS",
        countryCode: rule.countryCode || "US",
        startAt: rule.startAt ? rule.startAt.slice(0, 16) : "",
        endAt: rule.endAt ? rule.endAt.slice(0, 16) : "",
        weight: rule.weight ?? 50,
      }))
    );
  };

  const handleAddDraftRule = () => {
    if (draftRules.length >= 10) return;
    setDraftRules((prev) => [
      ...prev,
      {
        id: "",
        name: "",
        type: "DEVICE",
        destinationUrl: "",
        deviceType: "IOS",
        countryCode: "US",
        startAt: "",
        endAt: "",
        weight: 50,
      },
    ]);
  };

  const handleUpdateDraftRule = (index, field, value) => {
    setDraftRules((prev) =>
      prev.map((rule, idx) => (idx === index ? { ...rule, [field]: value } : rule))
    );
  };

  const handleRemoveDraftRule = (index) => {
    setDraftRules((prev) => prev.filter((_, idx) => idx !== index));
  };

  const handleSaveRules = async (e) => {
    e.preventDefault();
    if (!rulesItem) return;
    setSavingRules(true);
    setRulesError("");
    try {
      const payload = draftRules.map((rule) => ({
        id: rule.id || null,
        name: rule.name?.trim() || null,
        type: rule.type,
        destinationUrl: rule.destinationUrl.trim(),
        deviceType: rule.type === "DEVICE" ? rule.deviceType : null,
        countryCode: rule.type === "COUNTRY" ? rule.countryCode.trim().toUpperCase() : null,
        startAt: rule.type === "TIME_WINDOW" && rule.startAt ? new Date(rule.startAt).toISOString() : null,
        endAt: rule.type === "TIME_WINDOW" && rule.endAt ? new Date(rule.endAt).toISOString() : null,
        weight: rule.type === "AB_SPLIT" ? Number(rule.weight) : null,
      }));
      await updateRoutingRules(rulesItem.id, payload);
      setRulesItem(null);
      queryClient.invalidateQueries({ queryKey: ["userUrls"] });
    } catch (err) {
      setRulesError(err.response?.data?.message || err.message || "Failed to save routing rules");
    } finally {
      setSavingRules(false);
    }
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
        <div>
          <h1
            style={{
              fontSize: "2.5rem",
              fontWeight: 800,
              margin: "0 0 0.5rem 0",
              letterSpacing: "-1px",
            }}
          >
            Link <br />
            <span style={{ color: "var(--accent-purple)" }}>Ecosystem</span>
          </h1>
          <p style={{ color: "var(--text-secondary)", fontSize: "0.9rem", lineHeight: 1.5 }}>
            Manage your shortened links, QR codes, and real-time click performance.
          </p>
        </div>

        {/* Toolbar */}
        <div style={{ display: "flex", flexDirection: "column", gap: "1rem" }}>
          <div
            style={{
              display: "flex",
              alignItems: "center",
              background: "rgba(0,0,0,0.4)",
              borderRadius: "8px",
              padding: "0.75rem 1rem",
              border: "1px solid rgba(255,255,255,0.05)",
            }}
          >
            <Search size={18} color="var(--text-secondary)" />
            <input
              type="text"
              placeholder="Search by slug or destination URL..."
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(1);
              }}
              className="input-glow"
              style={{
                flex: 1,
                background: "transparent",
                border: "none",
                color: "white",
                outline: "none",
                marginLeft: "0.5rem",
                fontSize: "0.9rem",
              }}
            />
          </div>
          <div style={{ display: "flex", gap: "1rem" }}>
            <button
              type="button"
              onClick={() => setSortByClicks((prev) => !prev)}
              style={{
                flex: 1,
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                gap: "0.5rem",
                background: sortByClicks ? "rgba(0,240,255,0.15)" : "rgba(255,255,255,0.05)",
                color: sortByClicks ? "var(--accent-cyan)" : "white",
                padding: "0.75rem",
                borderRadius: "8px",
                border: "1px solid rgba(255,255,255,0.08)",
                fontWeight: 700,
                fontSize: "0.8rem",
                cursor: "pointer",
              }}
            >
              <Filter size={14} /> {sortByClicks ? "SORT: CLICKS" : "SORT: NEWEST"}
            </button>
            <button
              type="button"
              onClick={() => navigate({ to: "/dashboard" })}
              style={{
                flex: 1,
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                gap: "0.5rem",
                background: "var(--accent-purple)",
                color: "white",
                padding: "0.75rem",
                borderRadius: "8px",
                border: "none",
                fontWeight: 700,
                fontSize: "0.8rem",
                cursor: "pointer",
              }}
            >
              <Plus size={14} /> NEW LINK
            </button>
          </div>
        </div>

        {(isError || actionError) && (
          <div
            style={{
              color: "#ff4d4d",
              fontSize: "0.85rem",
              background: "rgba(255,0,0,0.1)",
              padding: "0.75rem",
              borderRadius: "8px",
              textAlign: "center",
            }}
          >
            {actionError || error?.message || "Failed to load links"}
          </div>
        )}

        {isLoading ? (
          <div style={{ textAlign: "center", color: "var(--text-secondary)", padding: "2rem" }}>
            Loading your links...
          </div>
        ) : pagedLinks.length === 0 ? (
          <div
            className="glass"
            style={{
              padding: "2rem",
              borderRadius: "12px",
              textAlign: "center",
              color: "var(--text-secondary)",
            }}
          >
            {search ? "No links match your search." : "No links yet. Create one from the Dashboard!"}
          </div>
        ) : (
          <div style={{ display: "flex", flexDirection: "column", gap: "1.25rem" }}>
            {pagedLinks.map((item, i) => (
              <LinkCard
                key={item.id}
                item={item}
                delay={i * 0.05}
                onCopy={handleCopy}
                onDelete={handleDelete}
                onOpenQr={setQrItem}
                onOpenEdit={(link) => {
                  setEditItem(link);
                  setEditUrl(link.fullUrl);
                  setActionError("");
                }}
                onOpenRules={handleOpenRules}
                copiedId={copiedId}
                deletingId={deletingId}
              />
            ))}
          </div>
        )}

        {/* Pagination */}
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            borderTop: "1px solid rgba(255,255,255,0.05)",
            paddingTop: "1.5rem",
            marginTop: "0.5rem",
          }}
        >
          <span
            style={{
              fontSize: "0.65rem",
              color: "var(--text-secondary)",
              fontWeight: 800,
              letterSpacing: "1px",
            }}
          >
            SHOWING {pagedLinks.length} OF <br /> {filteredLinks.length} LINKS
          </span>
          <div style={{ display: "flex", gap: "0.5rem" }}>
            <button
              type="button"
              disabled={currentPage <= 1}
              onClick={() => setPage((p) => Math.max(1, p - 1))}
              className="glass"
              style={{
                padding: "0.5rem",
                width: "32px",
                height: "32px",
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                border: "none",
                color: "var(--text-secondary)",
                cursor: currentPage <= 1 ? "not-allowed" : "pointer",
                opacity: currentPage <= 1 ? 0.4 : 1,
              }}
            >
              <ChevronLeft size={16} />
            </button>
            <span
              className="glass"
              style={{
                padding: "0.5rem 0.75rem",
                height: "32px",
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                border: "1px solid var(--accent-purple)",
                color: "white",
                fontWeight: 700,
                fontSize: "0.8rem",
              }}
            >
              {currentPage} / {totalPages}
            </span>
            <button
              type="button"
              disabled={currentPage >= totalPages}
              onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
              className="glass"
              style={{
                padding: "0.5rem",
                width: "32px",
                height: "32px",
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                border: "none",
                color: "var(--text-secondary)",
                cursor: currentPage >= totalPages ? "not-allowed" : "pointer",
                opacity: currentPage >= totalPages ? 0.4 : 1,
              }}
            >
              <ChevronRight size={16} />
            </button>
          </div>
        </div>
      </div>

      {/* QR Code Modal */}
      {qrItem && (
        <div
          style={{
            position: "fixed",
            inset: 0,
            background: "rgba(0,0,0,0.7)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            zIndex: 100,
            padding: "1rem",
          }}
        >
          <div
            className="glass"
            style={{
              background: "#161823",
              padding: "1.5rem",
              borderRadius: "16px",
              maxWidth: "340px",
              width: "100%",
              display: "flex",
              flexDirection: "column",
              alignItems: "center",
              gap: "1rem",
            }}
          >
            <div style={{ width: "100%", display: "flex", justifyContent: "space-between", alignItems: "center" }}>
              <span style={{ fontWeight: 800, color: "var(--accent-cyan)" }}>/{qrItem.shortUrl}</span>
              <button
                type="button"
                onClick={() => setQrItem(null)}
                style={{ background: "transparent", border: "none", color: "var(--text-secondary)", cursor: "pointer" }}
              >
                <X size={18} />
              </button>
            </div>
            <img
              src={getQrDownloadUrl(qrItem.id)}
              alt={`QR code for ${qrItem.shortUrl}`}
              style={{ width: "220px", height: "220px", borderRadius: "12px", background: "white", padding: "8px" }}
            />
            <a
              href={getQrDownloadUrl(qrItem.id)}
              download={`qr-${qrItem.shortUrl}.png`}
              className="btn-primary"
              style={{
                width: "100%",
                padding: "0.75rem",
                borderRadius: "8px",
                textDecoration: "none",
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                gap: "0.5rem",
                fontSize: "0.85rem",
              }}
            >
              <Download size={16} /> DOWNLOAD PNG
            </a>
          </div>
        </div>
      )}

      {/* Edit Destination Modal */}
      {editItem && (
        <div
          style={{
            position: "fixed",
            inset: 0,
            background: "rgba(0,0,0,0.7)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            zIndex: 100,
            padding: "1rem",
          }}
        >
          <form
            onSubmit={handleSaveEdit}
            className="glass"
            style={{
              background: "#161823",
              padding: "1.5rem",
              borderRadius: "16px",
              maxWidth: "420px",
              width: "100%",
              display: "flex",
              flexDirection: "column",
              gap: "1rem",
            }}
          >
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
              <span style={{ fontWeight: 800 }}>Edit /{editItem.shortUrl}</span>
              <button
                type="button"
                onClick={() => setEditItem(null)}
                style={{ background: "transparent", border: "none", color: "var(--text-secondary)", cursor: "pointer" }}
              >
                <X size={18} />
              </button>
            </div>
            <input
              type="url"
              value={editUrl}
              onChange={(e) => setEditUrl(e.target.value)}
              required
              placeholder="https://example.com"
              className="input-glow"
              style={{
                background: "rgba(0,0,0,0.35)",
                border: "1px solid rgba(255,255,255,0.1)",
                borderRadius: "8px",
                color: "white",
                padding: "0.75rem",
                fontSize: "0.9rem",
              }}
            />
            <button
              type="submit"
              disabled={savingEdit}
              className="btn-primary"
              style={{
                padding: "0.85rem",
                borderRadius: "8px",
                fontSize: "0.85rem",
                opacity: savingEdit ? 0.6 : 1,
                cursor: savingEdit ? "not-allowed" : "pointer",
              }}
            >
              {savingEdit ? "SAVING..." : "SAVE DESTINATION"}
            </button>
          </form>
        </div>
      )}

      {/* Smart Routing Rules Modal */}
      {rulesItem && (
        <div
          style={{
            position: "fixed",
            inset: 0,
            background: "rgba(0,0,0,0.75)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            zIndex: 100,
            padding: "1rem",
          }}
        >
          <form
            onSubmit={handleSaveRules}
            className="glass"
            style={{
              background: "#161823",
              padding: "1.5rem",
              borderRadius: "16px",
              maxWidth: "620px",
              width: "100%",
              maxHeight: "88vh",
              overflowY: "auto",
              display: "flex",
              flexDirection: "column",
              gap: "1rem",
            }}
          >
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
              <div>
                <div style={{ fontWeight: 800 }}>Smart Routing Rules — /{rulesItem.shortUrl}</div>
                <div style={{ fontSize: "0.72rem", color: "var(--text-secondary)", marginTop: "0.2rem" }}>
                  Priority: Device → Country → Time Window → A/B Split → Default URL
                </div>
              </div>
              <button
                type="button"
                onClick={() => setRulesItem(null)}
                style={{ background: "transparent", border: "none", color: "var(--text-secondary)", cursor: "pointer" }}
              >
                <X size={18} />
              </button>
            </div>

            {rulesError && (
              <div
                style={{
                  padding: "0.65rem 0.9rem",
                  borderRadius: "8px",
                  background: "rgba(255,77,77,0.12)",
                  color: "#ff8a8a",
                  fontSize: "0.8rem",
                }}
              >
                {rulesError}
              </div>
            )}

            {draftRules.length === 0 ? (
              <div style={{ fontSize: "0.82rem", color: "var(--text-secondary)", padding: "0.75rem 0" }}>
                No smart rules configured. All traffic goes to the default URL.
              </div>
            ) : (
              <div style={{ display: "flex", flexDirection: "column", gap: "0.75rem" }}>
                {draftRules.map((rule, index) => (
                  <div
                    key={index}
                    style={{
                      padding: "0.85rem",
                      borderRadius: "10px",
                      background: "rgba(0,0,0,0.3)",
                      border: "1px solid rgba(255,255,255,0.08)",
                      display: "flex",
                      flexDirection: "column",
                      gap: "0.6rem",
                    }}
                  >
                    <div style={{ display: "flex", gap: "0.5rem", alignItems: "center", flexWrap: "wrap" }}>
                      <select
                        value={rule.type}
                        onChange={(e) => handleUpdateDraftRule(index, "type", e.target.value)}
                        style={{
                          background: "#1e2130",
                          color: "white",
                          border: "1px solid rgba(255,255,255,0.12)",
                          borderRadius: "6px",
                          padding: "0.45rem 0.6rem",
                          fontSize: "0.8rem",
                        }}
                      >
                        <option value="DEVICE">Device</option>
                        <option value="COUNTRY">Country</option>
                        <option value="TIME_WINDOW">Time Window</option>
                        <option value="AB_SPLIT">A/B Split</option>
                      </select>

                      <input
                        type="text"
                        placeholder="Label (optional)"
                        value={rule.name}
                        onChange={(e) => handleUpdateDraftRule(index, "name", e.target.value)}
                        style={{
                          flex: 1,
                          minWidth: "120px",
                          background: "rgba(0,0,0,0.35)",
                          color: "white",
                          border: "1px solid rgba(255,255,255,0.12)",
                          borderRadius: "6px",
                          padding: "0.45rem 0.6rem",
                          fontSize: "0.8rem",
                        }}
                      />

                      {rule.type === "DEVICE" && (
                        <select
                          value={rule.deviceType}
                          onChange={(e) => handleUpdateDraftRule(index, "deviceType", e.target.value)}
                          style={{
                            background: "#1e2130",
                            color: "white",
                            border: "1px solid rgba(255,255,255,0.12)",
                            borderRadius: "6px",
                            padding: "0.45rem 0.6rem",
                            fontSize: "0.8rem",
                          }}
                        >
                          <option value="IOS">iOS</option>
                          <option value="ANDROID">Android</option>
                          <option value="DESKTOP">Desktop</option>
                        </select>
                      )}

                      {rule.type === "COUNTRY" && (
                        <input
                          type="text"
                          maxLength={3}
                          placeholder="US"
                          value={rule.countryCode}
                          onChange={(e) => handleUpdateDraftRule(index, "countryCode", e.target.value.toUpperCase())}
                          style={{
                            width: "70px",
                            background: "rgba(0,0,0,0.35)",
                            color: "white",
                            border: "1px solid rgba(255,255,255,0.12)",
                            borderRadius: "6px",
                            padding: "0.45rem 0.6rem",
                            fontSize: "0.8rem",
                          }}
                        />
                      )}

                      {rule.type === "AB_SPLIT" && (
                        <input
                          type="number"
                          min={1}
                          max={1000}
                          placeholder="Weight"
                          value={rule.weight}
                          onChange={(e) => handleUpdateDraftRule(index, "weight", e.target.value)}
                          style={{
                            width: "85px",
                            background: "rgba(0,0,0,0.35)",
                            color: "white",
                            border: "1px solid rgba(255,255,255,0.12)",
                            borderRadius: "6px",
                            padding: "0.45rem 0.6rem",
                            fontSize: "0.8rem",
                          }}
                        />
                      )}

                      <button
                        type="button"
                        onClick={() => handleRemoveDraftRule(index)}
                        title="Remove rule"
                        style={{
                          background: "rgba(255,77,77,0.12)",
                          border: "none",
                          color: "#ff6b6b",
                          borderRadius: "6px",
                          padding: "0.45rem",
                          cursor: "pointer",
                        }}
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>

                    {rule.type === "TIME_WINDOW" && (
                      <div style={{ display: "flex", gap: "0.5rem", flexWrap: "wrap" }}>
                        <input
                          type="datetime-local"
                          value={rule.startAt}
                          onChange={(e) => handleUpdateDraftRule(index, "startAt", e.target.value)}
                          style={{
                            flex: 1,
                            background: "rgba(0,0,0,0.35)",
                            color: "white",
                            border: "1px solid rgba(255,255,255,0.12)",
                            borderRadius: "6px",
                            padding: "0.4rem 0.6rem",
                            fontSize: "0.75rem",
                          }}
                        />
                        <input
                          type="datetime-local"
                          value={rule.endAt}
                          onChange={(e) => handleUpdateDraftRule(index, "endAt", e.target.value)}
                          style={{
                            flex: 1,
                            background: "rgba(0,0,0,0.35)",
                            color: "white",
                            border: "1px solid rgba(255,255,255,0.12)",
                            borderRadius: "6px",
                            padding: "0.4rem 0.6rem",
                            fontSize: "0.75rem",
                          }}
                        />
                      </div>
                    )}

                    <input
                      type="url"
                      required
                      placeholder="https://destination.example.com"
                      value={rule.destinationUrl}
                      onChange={(e) => handleUpdateDraftRule(index, "destinationUrl", e.target.value)}
                      style={{
                        background: "rgba(0,0,0,0.35)",
                        color: "white",
                        border: "1px solid rgba(255,255,255,0.12)",
                        borderRadius: "6px",
                        padding: "0.5rem 0.65rem",
                        fontSize: "0.82rem",
                      }}
                    />
                  </div>
                ))}
              </div>
            )}

            <div style={{ display: "flex", gap: "0.75rem", justifyContent: "space-between", flexWrap: "wrap" }}>
              <button
                type="button"
                onClick={handleAddDraftRule}
                disabled={draftRules.length >= 10}
                className="glass"
                style={{
                  padding: "0.65rem 1rem",
                  borderRadius: "8px",
                  border: "1px solid rgba(255,255,255,0.12)",
                  color: "var(--accent-cyan)",
                  cursor: draftRules.length >= 10 ? "not-allowed" : "pointer",
                  display: "inline-flex",
                  alignItems: "center",
                  gap: "0.4rem",
                  fontSize: "0.8rem",
                  fontWeight: 700,
                }}
              >
                <Plus size={14} /> ADD RULE ({draftRules.length}/10)
              </button>

              <button
                type="submit"
                disabled={savingRules}
                className="btn-primary"
                style={{
                  padding: "0.7rem 1.25rem",
                  borderRadius: "8px",
                  fontSize: "0.85rem",
                  opacity: savingRules ? 0.6 : 1,
                  cursor: savingRules ? "not-allowed" : "pointer",
                }}
              >
                {savingRules ? "SAVING..." : "SAVE RULES"}
              </button>
            </div>
          </form>
        </div>
      )}

      <BottomNav active="links" />
    </div>
  );
};

export default LinksPage;
