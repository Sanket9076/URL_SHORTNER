import React, { useState } from "react";
import { motion } from "framer-motion";
import { Link as LinkIcon, Activity, Shield, Code, Star, Copy, Check } from "lucide-react";
import { useNavigate } from "@tanstack/react-router";
import { useSelector } from "react-redux";
import { useQueryClient } from "@tanstack/react-query";
import { createShortUrl } from "../api/shortUrl.api";

const FeatureCard = ({ icon: Icon, title, description, delay }) => (
  <motion.div
    initial={{ opacity: 0, y: 30 }}
    whileInView={{ opacity: 1, y: 0 }}
    viewport={{ once: true }}
    transition={{ duration: 0.6, delay }}
    className="glass"
    style={{
      padding: "2rem",
      display: "flex",
      flexDirection: "column",
      gap: "1rem",
      borderRadius: "16px",
    }}
  >
    <div
      style={{
        background: "rgba(157, 78, 221, 0.1)",
        padding: "1rem",
        borderRadius: "12px",
        width: "fit-content",
      }}
    >
      <Icon color="#9d4edd" size={28} />
    </div>
    <h3 style={{ fontSize: "1.25rem", fontWeight: 600 }}>{title}</h3>
    <p style={{ color: "var(--text-secondary)", lineHeight: 1.6, fontSize: "0.95rem" }}>
      {description}
    </p>
  </motion.div>
);

const Testimonial = ({ name, role, text, img, delay }) => (
  <motion.div
    initial={{ opacity: 0, x: -30 }}
    whileInView={{ opacity: 1, x: 0 }}
    viewport={{ once: true }}
    transition={{ duration: 0.6, delay }}
    className="glass"
    style={{
      padding: "2rem",
      borderRadius: "16px",
      display: "flex",
      flexDirection: "column",
      gap: "1.5rem",
    }}
  >
    <div style={{ display: "flex", gap: "0.25rem" }}>
      {[...Array(5)].map((_, i) => (
        <Star key={i} size={16} fill="#00f0ff" color="#00f0ff" />
      ))}
    </div>
    <p style={{ fontStyle: "italic", color: "var(--text-secondary)", lineHeight: 1.6 }}>
      "{text}"
    </p>
    <div style={{ display: "flex", alignItems: "center", gap: "1rem" }}>
      <div
        style={{
          width: "40px",
          height: "40px",
          borderRadius: "50%",
          backgroundColor: "#2a2d3e",
          display: "flex",
          alignItems: "center",
          justifyContent: "center",
          fontWeight: "bold",
        }}
      >
        {img || name[0]}
      </div>
      <div>
        <h4 style={{ fontWeight: 600, fontSize: "0.95rem" }}>{name}</h4>
        <span style={{ color: "var(--text-secondary)", fontSize: "0.8rem" }}>{role}</span>
      </div>
    </div>
  </motion.div>
);

const HomePage = () => {
  const [url, setUrl] = useState("");
  const [shortUrl, setShortUrl] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [copied, setCopied] = useState(false);
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { isAuthenticated } = useSelector((state) => state.auth);

  const handleShorten = async (e) => {
    e.preventDefault();
    if (!url.trim()) return;
    setLoading(true);
    setError("");
    setShortUrl("");
    try {
      const data = await createShortUrl(url);
      setShortUrl(data.shortUrl);
      queryClient.invalidateQueries({ queryKey: ["userUrls"] });
    } catch (err) {
      setError(err.message || "Failed to shorten URL");
    } finally {
      setLoading(false);
    }
  };

  const handleCopy = () => {
    if (!shortUrl) return;
    navigator.clipboard.writeText(shortUrl);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <div
      style={{
        display: "flex",
        flexDirection: "column",
        alignItems: "center",
        width: "100%",
        paddingBottom: "4rem",
      }}
    >
      {/* Hero Section */}
      <section
        style={{
          minHeight: "85vh",
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
          justifyContent: "center",
          textAlign: "center",
          padding: "2rem",
          width: "100%",
          maxWidth: "800px",
        }}
      >
        <motion.div
          initial={{ opacity: 0, scale: 0.9 }}
          animate={{ opacity: 1, scale: 1 }}
          transition={{ duration: 0.8 }}
          style={{
            display: "flex",
            flexDirection: "column",
            alignItems: "center",
            gap: "1rem",
            width: "100%",
          }}
        >
          <h1
            style={{
              margin: 0,
              textAlign: "center",
              display: "flex",
              flexDirection: "column",
              gap: "0.5rem",
              alignItems: "center",
            }}
          >
            <span className="text-3d-animated" style={{ fontSize: "4.5rem" }}>
              URL
            </span>
            <span
              className="text-3d-animated"
              style={{ fontSize: "3.5rem", animationDelay: "0.2s", animationDuration: "4.5s" }}
            >
              SHORTENER
            </span>
          </h1>
          <p
            style={{
              color: "var(--text-secondary)",
              fontSize: "1.2rem",
              maxWidth: "600px",
              margin: "1rem 0 2.5rem",
            }}
          >
            Precision data compression for high-velocity digital entities. Shorten your reach with
            zero latency.
          </p>

          <form
            onSubmit={handleShorten}
            className="glass"
            style={{
              display: "flex",
              flexDirection: "column",
              width: "100%",
              maxWidth: "500px",
              padding: "0.5rem",
              gap: "0.5rem",
              borderRadius: "16px",
            }}
          >
            <div
              style={{
                display: "flex",
                alignItems: "center",
                padding: "0.5rem 1rem",
                background: "rgba(0,0,0,0.2)",
                borderRadius: "12px",
              }}
            >
              <LinkIcon color="var(--text-secondary)" size={20} />
              <input
                type="url"
                value={url}
                onChange={(e) => setUrl(e.target.value)}
                placeholder="Paste your massive URL..."
                required
                className="input-glow"
                style={{
                  flex: 1,
                  background: "transparent",
                  border: "none",
                  color: "white",
                  padding: "0.8rem",
                  fontSize: "1rem",
                }}
              />
            </div>
            <button
              type="submit"
              disabled={loading}
              className="btn-primary"
              style={{
                padding: "1.2rem",
                borderRadius: "12px",
                fontSize: "1rem",
                display: "flex",
                justifyContent: "center",
                alignItems: "center",
                gap: "0.5rem",
                opacity: loading ? 0.7 : 1,
                cursor: loading ? "not-allowed" : "pointer",
              }}
            >
              {loading ? "COMPRESSING..." : "ACCELERATE"}
            </button>

            {error && (
              <div
                style={{
                  color: "#ff4d4d",
                  fontSize: "0.85rem",
                  background: "rgba(255,0,0,0.1)",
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
                  background: "rgba(0, 240, 255, 0.1)",
                  border: "1px solid rgba(0, 240, 255, 0.25)",
                  padding: "0.85rem 1rem",
                  borderRadius: "10px",
                  display: "flex",
                  justifyContent: "space-between",
                  alignItems: "center",
                  gap: "0.75rem",
                  textAlign: "left",
                }}
              >
                <div style={{ overflow: "hidden" }}>
                  <div
                    style={{
                      fontSize: "0.65rem",
                      color: "var(--accent-cyan)",
                      fontWeight: 800,
                      letterSpacing: "1px",
                    }}
                  >
                    SHORTENED LINK
                  </div>
                  <a
                    href={shortUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    style={{
                      color: "white",
                      fontWeight: 700,
                      textDecoration: "none",
                      wordBreak: "break-all",
                    }}
                  >
                    {shortUrl}
                  </a>
                </div>
                <button
                  type="button"
                  onClick={handleCopy}
                  style={{
                    background: copied ? "rgba(0,240,255,0.2)" : "rgba(255,255,255,0.1)",
                    border: "none",
                    padding: "0.55rem 0.75rem",
                    borderRadius: "8px",
                    color: "white",
                    cursor: "pointer",
                    display: "flex",
                    alignItems: "center",
                    gap: "0.35rem",
                    fontSize: "0.75rem",
                    fontWeight: 700,
                    flexShrink: 0,
                  }}
                >
                  {copied ? <Check size={15} /> : <Copy size={15} />}
                  <span>{copied ? "COPIED" : "COPY"}</span>
                </button>
              </div>
            )}
          </form>

          <div style={{ display: "flex", gap: "2rem", marginTop: "3rem", opacity: 0.6 }}>
            <div style={{ display: "flex", alignItems: "center", gap: "0.5rem" }}>
              <Activity /> <span style={{ fontWeight: 600 }}>FAST</span>
            </div>
            <div style={{ display: "flex", alignItems: "center", gap: "0.5rem" }}>
              <Shield /> <span style={{ fontWeight: 600 }}>SECURE</span>
            </div>
          </div>
        </motion.div>
      </section>

      {/* Features Section */}
      <section id="features" style={{ padding: "4rem 2rem", width: "100%", maxWidth: "1000px" }}>
        <div style={{ marginBottom: "3rem" }}>
          <h2 style={{ fontSize: "2.5rem", fontWeight: 800, margin: 0 }}>
            ENGINEERED FOR <br />
            <span className="text-gradient">SCALE</span>
          </h2>
          <div
            style={{
              width: "60px",
              height: "4px",
              background: "var(--accent-purple)",
              marginTop: "1rem",
              borderRadius: "2px",
            }}
          ></div>
        </div>

        <div
          style={{
            display: "grid",
            gridTemplateColumns: "repeat(auto-fit, minmax(300px, 1fr))",
            gap: "2rem",
          }}
        >
          <FeatureCard
            icon={Activity}
            title="Ultra-Latency Infrastructure"
            description="Powered by Spring Boot 3 and MongoDB indexed lookups so redirects resolve in milliseconds."
            delay={0.1}
          />
          <FeatureCard
            icon={Activity}
            title="Real-time Pulse"
            description="Every click is tracked atomically and surfaced on your personal telemetry dashboard."
            delay={0.2}
          />
          <FeatureCard
            icon={Shield}
            title="Secured Access"
            description="JWT HttpOnly cookie authentication with Spring Security keeps your link catalog protected."
            delay={0.3}
          />
          <FeatureCard
            icon={Code}
            title="API First Architecture"
            description="Clean REST endpoints ready for custom slugs, analytics, and automated integrations."
            delay={0.4}
          />
        </div>
      </section>

      {/* Testimonials */}
      <section
        style={{
          padding: "4rem 2rem",
          width: "100%",
          maxWidth: "800px",
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
        }}
      >
        <p
          style={{
            color: "var(--accent-cyan)",
            fontSize: "0.8rem",
            fontWeight: 800,
            letterSpacing: "2px",
            textTransform: "uppercase",
            marginBottom: "1rem",
          }}
        >
          FEEDBACK LOOP
        </p>
        <h2 style={{ fontSize: "2.5rem", fontWeight: 800, margin: "0 0 3rem 0", textAlign: "center" }}>
          Developer Choice
        </h2>

        <div style={{ display: "flex", flexDirection: "column", gap: "1.5rem", width: "100%" }}>
          <Testimonial
            name="Marcus Chen"
            role="Lead Architect, SynSystems"
            text="The API is a breath of fresh air. It's not just a tool, it's a precision instrument for internal link management."
            delay={0.1}
          />
          <Testimonial
            name="Elena Rodriguez"
            role="Director of DevOps, Blue Ocean"
            text="Routing traffic seamlessly with clean analytics gives our team the telemetry we need."
            delay={0.2}
          />
          <Testimonial
            name="James Wilson"
            role="CTO, ScaleTech"
            text="Flawless integration and fast redirect resolution right out of the box."
            delay={0.3}
          />
        </div>
      </section>

      {/* CTA */}
      <section
        style={{
          padding: "6rem 2rem 4rem",
          width: "100%",
          maxWidth: "600px",
          textAlign: "center",
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
        }}
      >
        <h2 style={{ fontSize: "3rem", fontWeight: 800, margin: "0 0 1.5rem 0", lineHeight: 1.1 }}>
          READY TO <br />
          <span className="text-gradient">SHORTEN?</span>
        </h2>
        <p
          style={{
            color: "var(--text-secondary)",
            fontSize: "1.1rem",
            marginBottom: "3rem",
            lineHeight: 1.6,
          }}
        >
          Create custom slugs and track live click counts from your personal dashboard.
        </p>
        <div
          style={{
            display: "flex",
            flexDirection: "column",
            gap: "1rem",
            width: "100%",
            maxWidth: "350px",
          }}
        >
          <button
            type="button"
            onClick={() => navigate({ to: isAuthenticated ? "/dashboard" : "/auth" })}
            className="btn-primary"
            style={{ padding: "1.2rem", borderRadius: "12px", fontSize: "1rem" }}
          >
            {isAuthenticated ? "GO TO DASHBOARD" : "GET STARTED FREE"}
          </button>
          <button
            type="button"
            onClick={() => document.getElementById("features")?.scrollIntoView({ behavior: "smooth" })}
            className="glass"
            style={{
              padding: "1.2rem",
              borderRadius: "12px",
              fontSize: "1rem",
              color: "white",
              fontWeight: 600,
              border: "1px solid rgba(255,255,255,0.2)",
              backgroundColor: "transparent",
              cursor: "pointer",
            }}
          >
            EXPLORE FEATURES
          </button>
        </div>
      </section>

      {/* Footer */}
      <footer
        style={{
          marginTop: "auto",
          padding: "2rem",
          textAlign: "center",
          borderTop: "1px solid rgba(255,255,255,0.05)",
          width: "100%",
        }}
      >
        <h3
          style={{
            margin: 0,
            fontWeight: 800,
            letterSpacing: "2px",
            fontSize: "1rem",
            color: "var(--accent-purple)",
          }}
        >
          URL SHORTENER
        </h3>
        <p style={{ color: "var(--text-secondary)", fontSize: "0.8rem", marginTop: "1rem" }}>
          © {new Date().getFullYear()} URL SHORTENER. PRECISION DATA COMPRESSION.
        </p>
      </footer>
    </div>
  );
};

export default HomePage;
