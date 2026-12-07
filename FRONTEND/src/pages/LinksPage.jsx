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

      <BottomNav active="links" />
    </div>
  );
};

export default LinksPage;
