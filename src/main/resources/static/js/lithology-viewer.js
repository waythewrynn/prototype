/**
 * Interactive SVG Lithology Correlation Viewer — ENAGEO v3 Clean Aesthetic
 * - Shared vertical depth ruler on the left
 * - Each well drawn with TWO vertical wellbore lines (|   |) and soft pastel stage fills
 * - Stage name, nature, depth range, and comments displayed alongside
 * - Curved dotted Bezier arcs connecting matching lithologies across adjacent wells
 * - Actual current well rendered on the rightmost column when present
 */
window.SgpfLithoViewer = (function () {
    const SVG_NS = "http://www.w3.org/2000/svg";

    const PASTEL_COLORS = {
        SABLE: "#fde68a",
        ARGILE: "#cbd5e1",
        CALCAIRE: "#bae6fd",
        SEL: "#fed7aa",
        GRES: "#fecaca",
        ROCHE: "#94a3b8",
        MARNE: "#bbf7d0",
        DOLOMIE: "#e2e8f0",
        ANHYDRITE: "#e9d5ff"
    };

    function stageColor(st) {
        return PASTEL_COLORS[st.natureRoche] || st.colorHex || "#cbd5e1";
    }

    function el(tag, attrs, text) {
        const node = document.createElementNS(SVG_NS, tag);
        if (attrs) {
            Object.entries(attrs).forEach(([k, v]) => node.setAttribute(k, v));
        }
        if (text !== undefined && text !== null) {
            node.textContent = text;
        }
        return node;
    }

    function ensureTooltip() {
        let tip = document.getElementById("lithoTooltip");
        if (!tip) {
            tip = document.createElement("div");
            tip.id = "lithoTooltip";
            tip.className = "litho-tooltip";
            document.body.appendChild(tip);
        }
        return tip;
    }

    function render(containerId, data) {
        const container = document.getElementById(containerId);
        if (!container) return;
        container.innerHTML = "";

        if (!data || !data.columns || data.columns.length === 0) {
            container.innerHTML = '<div class="v3-alert v3-alert-warn mb-0">Aucun puits de référence comparable trouvé pour la corrélation lithologique.</div>';
            return;
        }

        const tooltip = ensureTooltip();
        const cols = data.columns;
        const maxDepth = Math.max(100, Number(data.maxDepth || 2800));

        const topPad = 76;
        const bottomPad = 32;
        const rulerX = 62;
        const colSpacing = 256;
        const wellWidth = 44;
        const startX = 110;
        const svgHeight = 650;
        const plotHeight = svgHeight - topPad - bottomPad;
        const svgWidth = Math.max(820, startX + cols.length * colSpacing + 30);

        const yOf = (depth) => topPad + (Number(depth) / maxDepth) * plotHeight;

        const svg = el("svg", {
            viewBox: `0 0 ${svgWidth} ${svgHeight}`,
            width: svgWidth,
            height: svgHeight,
            style: "max-width:none; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;"
        });

        // Subtle horizontal depth grid lines & ruler ticks
        const step = maxDepth <= 500 ? 50 : (maxDepth <= 1500 ? 200 : 400);
        svg.appendChild(el("line", {
            x1: rulerX, y1: topPad, x2: rulerX, y2: topPad + plotHeight,
            stroke: "#94a3b8", "stroke-width": 1.5
        }));
        for (let d = 0; d <= maxDepth; d += step) {
            const y = yOf(d);
            svg.appendChild(el("line", {
                x1: rulerX, y1: y, x2: svgWidth - 16, y2: y,
                stroke: "#f1f5f9", "stroke-width": 1
            }));
            svg.appendChild(el("line", {
                x1: rulerX - 5, y1: y, x2: rulerX, y2: y,
                stroke: "#94a3b8", "stroke-width": 1.2
            }));
            svg.appendChild(el("text", {
                x: rulerX - 10, y: y + 4, "text-anchor": "end",
                "font-size": "12", fill: "#64748b", "font-weight": "500"
            }, d + " m"));
        }

        // Draw curved dotted correlation arcs FIRST
        if (data.arcs && data.arcs.length > 0) {
            data.arcs.forEach((arc) => {
                const x1 = startX + arc.fromColumnIndex * colSpacing + wellWidth;
                const x2 = startX + arc.toColumnIndex * colSpacing;
                const midX = (x1 + x2) / 2;

                const y1Top = yOf(arc.fromTop);
                const y2Top = yOf(arc.toTop);
                const y1Bot = yOf(arc.fromBottom);
                const y2Bot = yOf(arc.toBottom);
                const pastel = PASTEL_COLORS[arc.natureRoche] || arc.colorHex || "#cbd5e1";

                // Translucent ribbon fill
                svg.appendChild(el("path", {
                    d: `M ${x1} ${y1Top} C ${midX} ${y1Top}, ${midX} ${y2Top}, ${x2} ${y2Top} `
                        + `L ${x2} ${y2Bot} C ${midX} ${y2Bot}, ${midX} ${y1Bot}, ${x1} ${y1Bot} Z`,
                    fill: pastel,
                    "fill-opacity": "0.18",
                    stroke: "none"
                }));

                // Curved dotted arc for top boundary
                svg.appendChild(el("path", {
                    d: `M ${x1} ${y1Top} C ${midX} ${y1Top}, ${midX} ${y2Top}, ${x2} ${y2Top}`,
                    fill: "none",
                    stroke: "#64748b",
                    "stroke-width": "1.5",
                    "stroke-dasharray": "5,4"
                }));

                // Curved dotted arc for bottom boundary
                svg.appendChild(el("path", {
                    d: `M ${x1} ${y1Bot} C ${midX} ${y1Bot}, ${midX} ${y2Bot}, ${x2} ${y2Bot}`,
                    fill: "none",
                    stroke: "#94a3b8",
                    "stroke-width": "1.2",
                    "stroke-dasharray": "4,4"
                }));
            });
        }

        // Draw each well column with TWO vertical wellbore lines & labeled stages
        cols.forEach((col, colIdx) => {
            const x = startX + colIdx * colSpacing;
            const isActual = !!col.isActual;

            // Calm v3 header card (white + hairline border for reference, blue for actual)
            svg.appendChild(el("rect", {
                x: x - 6, y: 10, width: 204, height: 48, rx: 6,
                fill: isActual ? "#1d4ed8" : "#ffffff",
                stroke: isActual ? "#1d4ed8" : "#cbd5e1",
                "stroke-width": "1"
            }));
            svg.appendChild(el("text", {
                x: x + 6, y: 30, "font-size": "13", "font-weight": "600",
                fill: isActual ? "#ffffff" : "#0f172a"
            }, col.nomPuits));

            const subText = isActual
                ? `En cours · ${col.dureeProductionJours || 0} j RJ`
                : `${col.distanceKm} km · ${col.dureeProductionJours || "?"} j`;
            svg.appendChild(el("text", {
                x: x + 6, y: 47, "font-size": "12",
                fill: isActual ? "#dbeafe" : "#64748b"
            }, subText));

            // Stages inside well (merged same-nature intervals have zero internal white seams)
            const stages = col.stages || [];
            stages.forEach((st, idx) => {
                const yTop = yOf(st.profondeurDe);
                const yBot = yOf(st.profondeurA);
                const h = Math.max(4, yBot - yTop);

                const rect = el("rect", {
                    x: x, y: yTop, width: wellWidth, height: h,
                    fill: stageColor(st),
                    stroke: "none",
                    style: "cursor:pointer;"
                });

                rect.addEventListener("mousemove", (ev) => {
                    tooltip.style.display = "block";
                    tooltip.style.left = (ev.clientX + 14) + "px";
                    tooltip.style.top = (ev.clientY + 14) + "px";
                    tooltip.innerHTML = `<strong>${col.nomPuits}</strong><br/>`
                        + `${st.nomEtage} (${st.natureLabel})<br/>`
                        + `${st.profondeurDe} → ${st.profondeurA} m`
                        + (st.commentaire ? `<br/><span style="color:#cbd5e1">${st.commentaire}</span>` : "");
                });
                rect.addEventListener("mouseleave", () => {
                    tooltip.style.display = "none";
                });
                svg.appendChild(rect);

                // Subtle divider only between distinct geological stages
                if (idx > 0) {
                    svg.appendChild(el("line", {
                        x1: x, y1: yTop, x2: x + wellWidth, y2: yTop,
                        stroke: "#ffffff", "stroke-width": "1", "stroke-opacity": "0.65"
                    }));
                }

                // Side annotations
                if (h >= 20) {
                    const labelX = x + wellWidth + 10;
                    const midY = yTop + h / 2;
                    svg.appendChild(el("text", {
                        x: labelX, y: midY - (h >= 36 ? 2 : -4),
                        "font-size": "12", "font-weight": "600", fill: "#1e293b"
                    }, `${st.nomEtage} (${st.natureLabel})`));

                    if (h >= 36) {
                        const cmt = st.commentaire ? (" · " + (st.commentaire.length > 22 ? st.commentaire.slice(0, 22) + "…" : st.commentaire)) : "";
                        svg.appendChild(el("text", {
                            x: labelX, y: midY + 13,
                            "font-size": "11.5", fill: "#64748b"
                        }, `${st.profondeurDe}-${st.profondeurA}m${cmt}`));
                    }
                }
            });

            // Two prominent vertical wellbore walls (|   |)
            const wallColor = isActual ? "#1d4ed8" : "#334155";
            svg.appendChild(el("line", {
                x1: x, y1: topPad, x2: x, y2: topPad + plotHeight,
                stroke: wallColor, "stroke-width": isActual ? "2.5" : "1.8"
            }));
            svg.appendChild(el("line", {
                x1: x + wellWidth, y1: topPad, x2: x + wellWidth, y2: topPad + plotHeight,
                stroke: wallColor, "stroke-width": isActual ? "2.5" : "1.8"
            }));
        });

        container.appendChild(svg);
    }

    return { render };
})();
