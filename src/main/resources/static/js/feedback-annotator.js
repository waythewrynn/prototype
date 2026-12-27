/**
 * ENAGEO SGPF — Excalidraw-style Prototype Feedback Annotator
 * - Full-viewport vector annotation overlay (Select, Arrow, Rect, Ellipse, Pen, Highlighter, Note Box, Numbered Pin, Text, Blur)
 * - Undo/Redo, keyboard shortcuts, Pause/Navigate toggle
 * - High-DPI screenshot capture via vendored modern-screenshot + real Blur pixelation + Pin Legend + Auto Context Footer
 * - Preview modal with Native Save As (File System Access API + fallback), Copy to Clipboard, and Submit to /api/v1/feedback
 */
(function () {
    "use strict";

    const COLORS = [
        { hex: "#ef4444", label: "Rouge" },
        { hex: "#1d4ed8", label: "Bleu" },
        { hex: "#f59e0b", label: "Ambre" },
        { hex: "#16a34a", label: "Vert" },
        { hex: "#7c3aed", label: "Violet" },
        { hex: "#0f172a", label: "Ardoise" }
    ];

    const WIDTHS = [
        { val: 2, label: "Fin", dot: 4 },
        { val: 4, label: "Moyen", dot: 7 },
        { val: 7, label: "Épais", dot: 10 }
    ];

    const TOOLS = [
        { id: "select", icon: "bi-cursor", label: "Sélection", key: "V", hint: "Cliquer pour sélectionner, glisser pour déplacer, Suppr pour effacer" },
        { id: "arrow", icon: "bi-arrow-up-right", label: "Flèche", key: "A", hint: "Cliquer-glisser pour tracer une flèche vers un élément" },
        { id: "rect", icon: "bi-square", label: "Rectangle", key: "R", hint: "Cliquer-glisser pour encadrer une zone" },
        { id: "ellipse", icon: "bi-circle", label: "Ellipse", key: "O", hint: "Cliquer-glisser pour entourer une valeur" },
        { id: "pen", icon: "bi-pencil", label: "Crayon", key: "P", hint: "Dessiner librement sur l'écran" },
        { id: "highlighter", icon: "bi-highlighter", label: "Surligneur", key: "H", hint: "Surligner une ligne ou une colonne" },
        { id: "note", icon: "bi-sticky", label: "Boîte note", key: "N", hint: "Cliquer ou glisser pour créer une boîte de note éditable" },
        { id: "pin", icon: "bi-pin-map", label: "Repère #", key: "M", hint: "Cliquer pour poser un repère numéroté avec commentaire en légende" },
        { id: "text", icon: "bi-fonts", label: "Texte", key: "T", hint: "Cliquer pour écrire un libellé libre" },
        { id: "blur", icon: "bi-eye-slash", label: "Masquer", key: "B", hint: "Cliquer-glisser pour flouter une donnée sensible à l'export" }
    ];

    const state = {
        isOpen: false,
        isNavigating: false,
        tool: "arrow",
        color: "#ef4444",
        strokeWidth: 4,
        elements: [],
        history: [[]],
        historyIndex: 0,
        selectedId: null,
        drawing: null,
        dragMode: null, // 'create' | 'move' | 'resize'
        dragHandle: null,
        dragStart: null,
        dragOrigElem: null,
        editingElemId: null,
        nextId: 1,
        captureBlob: null,
        captureUrl: null,
        captureFilename: "feedback-sgpf.png",
        captureNotesText: "",
        previousBodyOverflow: ""
    };

    let rootEl = null;
    let canvasEl = null;
    let ctx = null;
    let toolbarEl = null;
    let textEditorEl = null;
    let pinPopoverEl = null;
    let pinTextareaEl = null;
    let pinTooltipEl = null;
    let hintEl = null;
    let busyEl = null;
    let modalEl = null;

    function cloneElements(arr) {
        return JSON.parse(JSON.stringify(arr));
    }

    function pushHistory() {
        state.history = state.history.slice(0, state.historyIndex + 1);
        state.history.push(cloneElements(state.elements));
        if (state.history.length > 50) {
            state.history.shift();
        }
        state.historyIndex = state.history.length - 1;
        updateToolbarState();
    }

    function undo() {
        if (state.historyIndex <= 0) return;
        commitActiveEditors();
        state.historyIndex--;
        state.elements = cloneElements(state.history[state.historyIndex]);
        state.selectedId = null;
        render();
        updateToolbarState();
    }

    function redo() {
        if (state.historyIndex >= state.history.length - 1) return;
        commitActiveEditors();
        state.historyIndex++;
        state.elements = cloneElements(state.history[state.historyIndex]);
        state.selectedId = null;
        render();
        updateToolbarState();
    }

    function getContextMeta() {
        const body = document.body;
        const uri = body.getAttribute("data-sgpf-uri") || window.location.pathname || "/";
        const title = body.getAttribute("data-sgpf-title") || document.title || "SGPF";
        const role = body.getAttribute("data-sgpf-role") || "";
        const roleCode = body.getAttribute("data-sgpf-role-code") || "";
        const user = body.getAttribute("data-sgpf-user") || "";
        return {
            uri: uri + (window.location.search || ""),
            pathOnly: uri,
            title,
            role,
            roleCode,
            user
        };
    }

    function formatNowStamp() {
        const d = new Date();
        const pad = (n) => String(n).padStart(2, "0");
        return {
            file: `${d.getFullYear()}${pad(d.getMonth() + 1)}${pad(d.getDate())}-${pad(d.getHours())}${pad(d.getMinutes())}`,
            display: `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()} ${pad(d.getHours())}:${pad(d.getMinutes())}`
        };
    }

    function buildDefaultFilename() {
        const meta = getContextMeta();
        const slug = meta.pathOnly
            .replace(/^\/+/, "")
            .replace(/[^a-zA-Z0-9]+/g, "-")
            .replace(/^-+|-+$/g, "") || "accueil";
        const stamp = formatNowStamp().file;
        return `feedback-sgpf-${slug}-${stamp}.png`;
    }

    function buildExtractedNotesText() {
        const lines = [];
        let pinIdx = 0;
        let noteIdx = 0;
        for (const el of state.elements) {
            if (el.type === "pin") {
                pinIdx++;
                const txt = (el.text || "").trim();
                lines.push(`Repère #${pinIdx}${txt ? " : " + txt : " (sans texte)"}`);
            } else if (el.type === "note") {
                noteIdx++;
                const txt = (el.text || "").trim();
                if (txt) lines.push(`Note #${noteIdx} : ${txt}`);
            } else if (el.type === "text") {
                const txt = (el.text || "").trim();
                if (txt) lines.push(`Texte : ${txt}`);
            }
        }
        return lines.join("\n");
    }

    /* ---------------- DOM Creation ---------------- */

    function ensureOverlayDom() {
        if (rootEl) return;

        rootEl = document.createElement("div");
        rootEl.id = "sgpf-annotator-root";
        rootEl.className = "no-print";
        rootEl.setAttribute("data-annotator-ignore", "true");
        rootEl.style.display = "none";

        canvasEl = document.createElement("canvas");
        canvasEl.id = "sgpf-annotator-canvas";
        rootEl.appendChild(canvasEl);
        ctx = canvasEl.getContext("2d");

        toolbarEl = document.createElement("div");
        toolbarEl.id = "sgpf-annotator-toolbar";
        toolbarEl.setAttribute("data-annotator-ignore", "true");
        toolbarEl.innerHTML = buildToolbarHtml();
        rootEl.appendChild(toolbarEl);

        textEditorEl = document.createElement("textarea");
        textEditorEl.id = "sgpf-annotator-text-editor";
        textEditorEl.setAttribute("data-annotator-ignore", "true");
        textEditorEl.placeholder = "Saisissez votre note… (Ctrl+Entrée pour valider)";
        rootEl.appendChild(textEditorEl);

        pinPopoverEl = document.createElement("div");
        pinPopoverEl.id = "sgpf-annotator-pin-popover";
        pinPopoverEl.setAttribute("data-annotator-ignore", "true");
        pinPopoverEl.innerHTML = `
            <div class="d-flex align-items-center justify-content-between mb-1">
                <span class="small fw-semibold text-primary" id="sgpf-pin-pop-title">Repère #1</span>
                <button type="button" class="btn-close btn-sm" id="sgpf-pin-pop-close" aria-label="Fermer"></button>
            </div>
            <textarea id="sgpf-pin-pop-input" class="v3-input" rows="3" placeholder="Décrivez votre remarque pour ce repère…"></textarea>
            <div class="d-flex justify-content-end gap-2 mt-2">
                <button type="button" class="btn-v3-danger btn-v3-sm" id="sgpf-pin-pop-delete">Supprimer</button>
                <button type="button" class="btn-v3-primary btn-v3-sm" id="sgpf-pin-pop-ok">OK</button>
            </div>
        `;
        rootEl.appendChild(pinPopoverEl);
        pinTextareaEl = pinPopoverEl.querySelector("#sgpf-pin-pop-input");

        pinTooltipEl = document.createElement("div");
        pinTooltipEl.id = "sgpf-annotator-pin-tooltip";
        pinTooltipEl.setAttribute("data-annotator-ignore", "true");
        rootEl.appendChild(pinTooltipEl);

        hintEl = document.createElement("div");
        hintEl.id = "sgpf-annotator-hint";
        hintEl.setAttribute("data-annotator-ignore", "true");
        rootEl.appendChild(hintEl);

        document.body.appendChild(rootEl);

        busyEl = document.createElement("div");
        busyEl.id = "sgpf-annotator-busy";
        busyEl.className = "no-print";
        busyEl.setAttribute("data-annotator-ignore", "true");
        busyEl.innerHTML = `
            <div class="sgpf-busy-card">
                <div class="spinner-border spinner-border-sm text-primary" role="status"></div>
                <span>Capture et assemblage de l'écran en cours…</span>
            </div>
        `;
        document.body.appendChild(busyEl);

        modalEl = document.createElement("div");
        modalEl.id = "sgpf-annotator-modal";
        modalEl.className = "no-print";
        modalEl.setAttribute("data-annotator-ignore", "true");
        modalEl.innerHTML = buildModalHtml();
        document.body.appendChild(modalEl);

        bindEvents();
    }

    function buildToolbarHtml() {
        const toolButtons = TOOLS.map((t) => `
            <button type="button" class="sgpf-tb-btn" data-tool="${t.id}" title="${t.label} (${t.key})">
                <i class="bi ${t.icon}"></i>
                <span class="sgpf-kbd">${t.key}</span>
            </button>
        `).join("");

        const colorButtons = COLORS.map((c) => `
            <button type="button" class="sgpf-color-dot" data-color="${c.hex}"
                    style="background:${c.hex};" title="${c.label}"></button>
        `).join("");

        const widthButtons = WIDTHS.map((w) => `
            <button type="button" class="sgpf-width-btn" data-width="${w.val}" title="Épaisseur : ${w.label}">
                <span class="sgpf-width-dot" style="width:${w.dot}px; height:${w.dot}px;"></span>
            </button>
        `).join("");

        return `
            <div class="sgpf-tb-group" role="group" aria-label="Outils de dessin">${toolButtons}</div>
            <div class="sgpf-tb-sep"></div>
            <div class="sgpf-tb-group" role="group" aria-label="Couleurs">${colorButtons}</div>
            <div class="sgpf-tb-sep"></div>
            <div class="sgpf-tb-group" role="group" aria-label="Épaisseur">${widthButtons}</div>
            <div class="sgpf-tb-sep"></div>
            <div class="sgpf-tb-group">
                <button type="button" class="sgpf-tb-btn" id="sgpf-tb-undo" title="Annuler (Ctrl+Z)">
                    <i class="bi bi-arrow-counterclockwise"></i>
                </button>
                <button type="button" class="sgpf-tb-btn" id="sgpf-tb-redo" title="Rétablir (Ctrl+Y)">
                    <i class="bi bi-arrow-clockwise"></i>
                </button>
                <button type="button" class="sgpf-tb-btn" id="sgpf-tb-delete" title="Supprimer la sélection (Suppr)">
                    <i class="bi bi-trash"></i>
                </button>
                <button type="button" class="sgpf-tb-btn" id="sgpf-tb-clear" title="Tout effacer">
                    <i class="bi bi-eraser"></i>
                </button>
            </div>
            <div class="sgpf-tb-sep"></div>
            <div class="sgpf-tb-group">
                <button type="button" class="sgpf-tb-nav-btn" id="sgpf-tb-nav" title="Basculer pour scroller ou cliquer dans la page sans perdre vos annotations">
                    <i class="bi bi-hand-index-thumb"></i>
                    <span>Naviguer</span>
                </button>
                <button type="button" class="sgpf-tb-cancel-btn" id="sgpf-tb-cancel" title="Quitter le mode annotation (Échap)">
                    Annuler
                </button>
                <button type="button" class="sgpf-tb-done-btn" id="sgpf-tb-done" title="Capturer et enregistrer le feedback">
                    <i class="bi bi-check2-circle"></i>
                    <span>Terminer</span>
                </button>
            </div>
        `;
    }

    function buildModalHtml() {
        return `
            <div class="sgpf-modal-dialog" role="dialog" aria-modal="true" aria-labelledby="sgpfModalTitle">
                <div class="sgpf-modal-header">
                    <div class="d-flex align-items-center gap-2">
                        <i class="bi bi-camera text-primary fs-5"></i>
                        <div>
                            <h5 class="m-0 fw-semibold" id="sgpfModalTitle" style="font-size:15px;">Enregistrer la capture de feedback</h5>
                            <div class="text-muted" style="font-size:12px;" id="sgpfModalMeta">Aperçu prêt avec pied de contexte automatique</div>
                        </div>
                    </div>
                    <button type="button" class="btn-close" id="sgpfModalCloseX" aria-label="Fermer"></button>
                </div>

                <div class="sgpf-modal-body">
                    <div class="d-flex flex-column gap-2">
                        <div class="sgpf-preview-frame">
                            <img id="sgpfModalPreviewImg" src="" alt="Aperçu capture annotée"/>
                        </div>
                        <div id="sgpfModalStatusAlert" class="d-none"></div>
                    </div>

                    <div class="d-flex flex-column gap-3">
                        <div>
                            <label class="v3-label" for="sgpfModalFilename">Nom du fichier PNG</label>
                            <input type="text" id="sgpfModalFilename" class="v3-input" value="feedback-sgpf.png"/>
                        </div>

                        <div class="row g-2">
                            <div class="col-6">
                                <label class="v3-label" for="sgpfModalCategorie">Catégorie</label>
                                <select id="sgpfModalCategorie" class="v3-input">
                                    <option value="AMELIORATION_UI" selected>Amélioration UI</option>
                                    <option value="BUG">Bug</option>
                                    <option value="REGLE_METIER">Règle métier</option>
                                    <option value="QUESTION">Question</option>
                                </select>
                            </div>
                            <div class="col-6">
                                <label class="v3-label" for="sgpfModalPriorite">Priorité</label>
                                <select id="sgpfModalPriorite" class="v3-input">
                                    <option value="BASSE">Basse</option>
                                    <option value="NORMALE" selected>Normale</option>
                                    <option value="HAUTE">Haute</option>
                                </select>
                            </div>
                        </div>

                        <div>
                            <label class="v3-label" for="sgpfModalCommentaire">Commentaire général (optionnel)</label>
                            <textarea id="sgpfModalCommentaire" class="v3-input" rows="3"
                                      placeholder="Précisez le contexte, l'anomalie ou l'amélioration souhaitée…"></textarea>
                        </div>

                        <div id="sgpfModalNotesWrap" class="d-none">
                            <label class="v3-label" for="sgpfModalNotesText">Notes &amp; repères extraits</label>
                            <textarea id="sgpfModalNotesText" class="v3-input" rows="3" readonly
                                      style="background:#fefce8; border-color:#fde68a; font-size:12px;"></textarea>
                        </div>
                    </div>
                </div>

                <div class="sgpf-modal-footer">
                    <div class="d-flex flex-wrap gap-2">
                        <button type="button" class="btn-v3-secondary" id="sgpfModalContinueBtn">
                            <i class="bi bi-pencil"></i> Continuer l'annotation
                        </button>
                        <button type="button" class="btn-v3-secondary" id="sgpfModalDiscardBtn">
                            Fermer
                        </button>
                    </div>
                    <div class="d-flex flex-wrap gap-2">
                        <button type="button" class="btn-v3-secondary" id="sgpfModalCopyBtn">
                            <i class="bi bi-clipboard"></i> Copier l'image
                        </button>
                        <button type="button" class="btn-v3-primary" id="sgpfModalSavePcBtn">
                            <i class="bi bi-hdd"></i> Enregistrer sur le PC…
                        </button>
                        <button type="button" class="btn-v3-primary" id="sgpfModalSubmitBtn"
                                style="background:#16a34a; border-color:#15803d;">
                            <i class="bi bi-send"></i> Envoyer au journal
                        </button>
                    </div>
                </div>
            </div>
        `;
    }

    /* ---------------- Event Binding ---------------- */

    function bindEvents() {
        toolbarEl.querySelectorAll("[data-tool]").forEach((btn) => {
            btn.addEventListener("click", () => {
                setTool(btn.getAttribute("data-tool"));
            });
        });

        toolbarEl.querySelectorAll("[data-color]").forEach((btn) => {
            btn.addEventListener("click", () => {
                state.color = btn.getAttribute("data-color");
                if (state.selectedId != null) {
                    const sel = findElem(state.selectedId);
                    if (sel && sel.type !== "blur") {
                        sel.color = state.color;
                        pushHistory();
                        render();
                    }
                }
                updateToolbarState();
            });
        });

        toolbarEl.querySelectorAll("[data-width]").forEach((btn) => {
            btn.addEventListener("click", () => {
                state.strokeWidth = Number(btn.getAttribute("data-width"));
                if (state.selectedId != null) {
                    const sel = findElem(state.selectedId);
                    if (sel && sel.type !== "blur") {
                        sel.strokeWidth = state.strokeWidth;
                        pushHistory();
                        render();
                    }
                }
                updateToolbarState();
            });
        });

        toolbarEl.querySelector("#sgpf-tb-undo").addEventListener("click", undo);
        toolbarEl.querySelector("#sgpf-tb-redo").addEventListener("click", redo);
        toolbarEl.querySelector("#sgpf-tb-delete").addEventListener("click", deleteSelected);
        toolbarEl.querySelector("#sgpf-tb-clear").addEventListener("click", () => {
            if (state.elements.length === 0) return;
            if (!window.confirm("Effacer toutes les annotations de cet écran ?")) return;
            commitActiveEditors();
            state.elements = [];
            state.selectedId = null;
            pushHistory();
            render();
        });
        toolbarEl.querySelector("#sgpf-tb-nav").addEventListener("click", toggleNavigating);
        toolbarEl.querySelector("#sgpf-tb-cancel").addEventListener("click", requestClose);
        toolbarEl.querySelector("#sgpf-tb-done").addEventListener("click", finishAndCapture);

        canvasEl.addEventListener("pointerdown", onPointerDown);
        canvasEl.addEventListener("pointermove", onPointerMove);
        canvasEl.addEventListener("pointerup", onPointerUp);
        canvasEl.addEventListener("pointercancel", onPointerUp);
        canvasEl.addEventListener("dblclick", onDoubleClick);

        textEditorEl.addEventListener("keydown", (e) => {
            if (e.key === "Escape") {
                e.preventDefault();
                e.stopPropagation();
                commitTextEditor();
            } else if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) {
                e.preventDefault();
                commitTextEditor();
            }
        });
        textEditorEl.addEventListener("blur", () => {
            commitTextEditor();
        });

        pinPopoverEl.querySelector("#sgpf-pin-pop-ok").addEventListener("click", commitPinEditor);
        pinPopoverEl.querySelector("#sgpf-pin-pop-close").addEventListener("click", commitPinEditor);
        pinPopoverEl.querySelector("#sgpf-pin-pop-delete").addEventListener("click", () => {
            const id = state.editingElemId;
            state.editingElemId = null;
            pinPopoverEl.style.display = "none";
            if (id != null) {
                state.elements = state.elements.filter((el) => el.id !== id);
                state.selectedId = null;
                pushHistory();
                render();
            }
        });
        pinTextareaEl.addEventListener("keydown", (e) => {
            if (e.key === "Escape") {
                e.preventDefault();
                e.stopPropagation();
                commitPinEditor();
            } else if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) {
                e.preventDefault();
                commitPinEditor();
            }
        });

        // Modal controls
        modalEl.querySelector("#sgpfModalCloseX").addEventListener("click", closeAllAndDiscard);
        modalEl.querySelector("#sgpfModalDiscardBtn").addEventListener("click", closeAllAndDiscard);
        modalEl.querySelector("#sgpfModalContinueBtn").addEventListener("click", resumeAnnotationFromModal);
        modalEl.querySelector("#sgpfModalSavePcBtn").addEventListener("click", saveToPc);
        modalEl.querySelector("#sgpfModalCopyBtn").addEventListener("click", copyToClipboard);
        modalEl.querySelector("#sgpfModalSubmitBtn").addEventListener("click", submitToBackend);

        window.addEventListener("resize", () => {
            if (state.isOpen) {
                resizeCanvas();
                render();
            }
        });
    }

    /* ---------------- Open / Close / Tool State ---------------- */

    function setTool(toolId) {
        commitActiveEditors();
        state.tool = toolId;
        if (state.isNavigating) {
            state.isNavigating = false;
            rootEl.classList.remove("is-navigating");
        }
        if (toolId !== "select") {
            state.selectedId = null;
        }
        updateToolbarState();
        render();
    }

    function toggleNavigating() {
        commitActiveEditors();
        state.isNavigating = !state.isNavigating;
        rootEl.classList.toggle("is-navigating", state.isNavigating);
        if (state.isNavigating) {
            document.body.style.overflow = state.previousBodyOverflow;
        } else {
            document.body.style.overflow = "hidden";
        }
        updateToolbarState();
    }

    function updateToolbarState() {
        if (!toolbarEl) return;
        toolbarEl.querySelectorAll("[data-tool]").forEach((btn) => {
            btn.classList.toggle("is-active", !state.isNavigating && btn.getAttribute("data-tool") === state.tool);
        });
        toolbarEl.querySelectorAll("[data-color]").forEach((btn) => {
            btn.classList.toggle("is-active", btn.getAttribute("data-color") === state.color);
        });
        toolbarEl.querySelectorAll("[data-width]").forEach((btn) => {
            btn.classList.toggle("is-active", Number(btn.getAttribute("data-width")) === state.strokeWidth);
        });

        const undoBtn = toolbarEl.querySelector("#sgpf-tb-undo");
        const redoBtn = toolbarEl.querySelector("#sgpf-tb-redo");
        const delBtn = toolbarEl.querySelector("#sgpf-tb-delete");
        const clearBtn = toolbarEl.querySelector("#sgpf-tb-clear");
        const navBtn = toolbarEl.querySelector("#sgpf-tb-nav");

        if (undoBtn) undoBtn.disabled = state.historyIndex <= 0;
        if (redoBtn) redoBtn.disabled = state.historyIndex >= state.history.length - 1;
        if (delBtn) delBtn.disabled = state.selectedId == null;
        if (clearBtn) clearBtn.disabled = state.elements.length === 0;
        if (navBtn) {
            navBtn.classList.toggle("is-paused", state.isNavigating);
            navBtn.innerHTML = state.isNavigating
                ? '<i class="bi bi-pencil"></i><span>Dessiner</span>'
                : '<i class="bi bi-hand-index-thumb"></i><span>Naviguer</span>';
        }

        if (canvasEl) {
            canvasEl.style.cursor = state.tool === "select" ? "default"
                : (state.tool === "text" || state.tool === "note" ? "text" : "crosshair");
        }

        if (hintEl) {
            if (state.isNavigating) {
                hintEl.innerHTML = '<strong>Mode navigation</strong> — Vous pouvez cliquer et défiler la page. Cliquez sur <strong>Dessiner</strong> pour reprendre.';
            } else {
                const t = TOOLS.find((x) => x.id === state.tool);
                hintEl.innerHTML = `<strong>${t ? t.label : ""}</strong> — ${t ? t.hint : ""} <span style="opacity:0.7;">(Ctrl+Z : Annuler • Alt+A : Fermer)</span>`;
            }
        }

        const navBtnTop = document.getElementById("sgpfAnnotateBtn");
        if (navBtnTop) {
            navBtnTop.classList.toggle("is-active", state.isOpen);
        }
    }

    function resizeCanvas() {
        if (!canvasEl || !ctx) return;
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        const w = window.innerWidth;
        const h = window.innerHeight;
        canvasEl.width = Math.round(w * dpr);
        canvasEl.height = Math.round(h * dpr);
        canvasEl.style.width = w + "px";
        canvasEl.style.height = h + "px";
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    }

    function open() {
        ensureOverlayDom();
        if (modalEl && modalEl.style.display === "flex") {
            resumeAnnotationFromModal();
            return;
        }
        if (state.isOpen) return;

        state.isOpen = true;
        state.isNavigating = false;
        state.elements = [];
        state.history = [[]];
        state.historyIndex = 0;
        state.selectedId = null;
        state.editingElemId = null;
        state.tool = "arrow";
        state.previousBodyOverflow = document.body.style.overflow || "";
        document.body.style.overflow = "hidden";

        if (modalEl) {
            modalEl.querySelector("#sgpfModalCommentaire").value = "";
            modalEl.querySelector("#sgpfModalCategorie").value = "AMELIORATION_UI";
            modalEl.querySelector("#sgpfModalPriorite").value = "NORMALE";
        }

        rootEl.classList.remove("is-navigating");
        rootEl.style.display = "block";
        resizeCanvas();
        updateToolbarState();
        render();
    }

    function requestClose() {
        if (!state.isOpen) return;
        commitActiveEditors();
        if (state.elements.length > 0) {
            if (!window.confirm("Quitter l'annotation et abandonner les dessins en cours ?")) {
                return;
            }
        }
        closeAllAndDiscard();
    }

    function closeAllAndDiscard() {
        commitActiveEditors();
        if (rootEl) rootEl.style.display = "none";
        if (modalEl) modalEl.style.display = "none";
        if (busyEl) busyEl.style.display = "none";
        if (pinTooltipEl) pinTooltipEl.style.display = "none";
        state.isOpen = false;
        state.isNavigating = false;
        state.elements = [];
        state.history = [[]];
        state.historyIndex = 0;
        state.selectedId = null;
        document.body.style.overflow = state.previousBodyOverflow;
        revokeCaptureUrl();
        updateToolbarState();
    }

    function toggle() {
        if (state.isOpen || (modalEl && modalEl.style.display === "flex")) {
            requestClose();
        } else {
            open();
        }
    }

    function revokeCaptureUrl() {
        if (state.captureUrl) {
            URL.revokeObjectURL(state.captureUrl);
            state.captureUrl = null;
        }
        state.captureBlob = null;
    }

    /* ---------------- Element Helpers & Hit Testing ---------------- */

    function findElem(id) {
        return state.elements.find((e) => e.id === id) || null;
    }

    function deleteSelected() {
        if (state.selectedId == null) return;
        commitActiveEditors();
        state.elements = state.elements.filter((e) => e.id !== state.selectedId);
        state.selectedId = null;
        pushHistory();
        render();
        updateToolbarState();
    }

    function getElemBox(el) {
        if (el.type === "rect" || el.type === "ellipse" || el.type === "note" || el.type === "blur") {
            const x = Math.min(el.x, el.x + el.w);
            const y = Math.min(el.y, el.y + el.h);
            const w = Math.abs(el.w);
            const h = Math.abs(el.h);
            return { x, y, w, h };
        }
        if (el.type === "arrow") {
            const x = Math.min(el.x1, el.x2);
            const y = Math.min(el.y1, el.y2);
            return { x, y, w: Math.abs(el.x2 - el.x1), h: Math.abs(el.y2 - el.y1) };
        }
        if (el.type === "pen" || el.type === "highlighter") {
            let minX = Infinity, minY = Infinity, maxX = -Infinity, maxY = -Infinity;
            for (const p of el.points) {
                if (p.x < minX) minX = p.x;
                if (p.y < minY) minY = p.y;
                if (p.x > maxX) maxX = p.x;
                if (p.y > maxY) maxY = p.y;
            }
            return { x: minX, y: minY, w: Math.max(4, maxX - minX), h: Math.max(4, maxY - minY) };
        }
        if (el.type === "text") {
            const dims = measureTextBlock(el.text || "Texte", 15, 280);
            return { x: el.x, y: el.y, w: Math.max(60, dims.width + 16), h: Math.max(28, dims.height + 12) };
        }
        if (el.type === "pin") {
            return { x: el.x - 15, y: el.y - 15, w: 30, h: 30 };
        }
        return { x: 0, y: 0, w: 0, h: 0 };
    }

    function distPointToSeg(px, py, x1, y1, x2, y2) {
        const dx = x2 - x1;
        const dy = y2 - y1;
        if (dx === 0 && dy === 0) return Math.hypot(px - x1, py - y1);
        let t = ((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy);
        t = Math.max(0, Math.min(1, t));
        return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
    }

    function hitTestElement(el, px, py) {
        const pad = 8;
        if (el.type === "arrow") {
            return distPointToSeg(px, py, el.x1, el.y1, el.x2, el.y2) <= 10;
        }
        if (el.type === "pen" || el.type === "highlighter") {
            const tol = el.type === "highlighter" ? 14 : Math.max(9, el.strokeWidth + 4);
            for (let i = 1; i < el.points.length; i++) {
                if (distPointToSeg(px, py, el.points[i - 1].x, el.points[i - 1].y, el.points[i].x, el.points[i].y) <= tol) {
                    return true;
                }
            }
            return el.points.length === 1 && Math.hypot(px - el.points[0].x, py - el.points[0].y) <= tol;
        }
        if (el.type === "pin") {
            return Math.hypot(px - el.x, py - el.y) <= 17;
        }
        const b = getElemBox(el);
        return px >= b.x - pad && px <= b.x + b.w + pad && py >= b.y - pad && py <= b.y + b.h + pad;
    }

    function getSelectionHandles(el) {
        if (!el) return [];
        if (el.type === "arrow") {
            return [
                { id: "p1", x: el.x1, y: el.y1, cursor: "move" },
                { id: "p2", x: el.x2, y: el.y2, cursor: "move" }
            ];
        }
        if (el.type === "rect" || el.type === "ellipse" || el.type === "note" || el.type === "blur") {
            const b = getElemBox(el);
            return [
                { id: "nw", x: b.x, y: b.y, cursor: "nwse-resize" },
                { id: "ne", x: b.x + b.w, y: b.y, cursor: "nesw-resize" },
                { id: "sw", x: b.x, y: b.y + b.h, cursor: "nesw-resize" },
                { id: "se", x: b.x + b.w, y: b.y + b.h, cursor: "nwse-resize" }
            ];
        }
        return [];
    }

    function hitTestHandle(el, px, py) {
        const handles = getSelectionHandles(el);
        for (const h of handles) {
            if (Math.hypot(px - h.x, py - h.y) <= 9) return h.id;
        }
        return null;
    }

    /* ---------------- Pointer Interactions ---------------- */

    function onPointerDown(e) {
        if (e.button !== 0 || state.isNavigating) return;
        commitActiveEditors();

        const px = e.clientX;
        const py = e.clientY;
        canvasEl.setPointerCapture(e.pointerId);

        if (state.tool === "select") {
            const sel = state.selectedId != null ? findElem(state.selectedId) : null;
            if (sel) {
                const handle = hitTestHandle(sel, px, py);
                if (handle) {
                    state.dragMode = "resize";
                    state.dragHandle = handle;
                    state.dragStart = { x: px, y: py };
                    state.dragOrigElem = cloneElements([sel])[0];
                    return;
                }
            }

            let hit = null;
            for (let i = state.elements.length - 1; i >= 0; i--) {
                if (hitTestElement(state.elements[i], px, py)) {
                    hit = state.elements[i];
                    break;
                }
            }
            state.selectedId = hit ? hit.id : null;
            updateToolbarState();
            render();
            if (hit) {
                state.dragMode = "move";
                state.dragStart = { x: px, y: py };
                state.dragOrigElem = cloneElements([hit])[0];
            }
            return;
        }

        if (state.tool === "pin") {
            const elem = {
                id: state.nextId++,
                type: "pin",
                x: px,
                y: py,
                color: state.color,
                text: ""
            };
            state.elements.push(elem);
            state.selectedId = elem.id;
            pushHistory();
            render();
            openPinEditor(elem);
            return;
        }

        if (state.tool === "text") {
            const elem = {
                id: state.nextId++,
                type: "text",
                x: px,
                y: py,
                color: state.color,
                strokeWidth: state.strokeWidth,
                text: ""
            };
            state.elements.push(elem);
            state.selectedId = elem.id;
            render();
            openTextEditor(elem, true);
            return;
        }

        state.dragMode = "create";
        state.dragStart = { x: px, y: py };

        const id = state.nextId++;
        if (state.tool === "arrow") {
            state.drawing = { id, type: "arrow", x1: px, y1: py, x2: px, y2: py, color: state.color, strokeWidth: state.strokeWidth };
        } else if (state.tool === "rect" || state.tool === "ellipse" || state.tool === "note" || state.tool === "blur") {
            state.drawing = {
                id,
                type: state.tool,
                x: px,
                y: py,
                w: 0,
                h: 0,
                color: state.color,
                strokeWidth: state.strokeWidth,
                text: ""
            };
        } else if (state.tool === "pen" || state.tool === "highlighter") {
            state.drawing = {
                id,
                type: state.tool,
                points: [{ x: px, y: py }],
                color: state.color,
                strokeWidth: state.tool === "highlighter" ? 18 : state.strokeWidth
            };
        }
        render();
    }

    function onPointerMove(e) {
        const px = e.clientX;
        const py = e.clientY;

        if (!state.dragMode) {
            updatePinHoverTooltip(px, py);
            if (state.tool === "select" && !state.isNavigating) {
                const sel = state.selectedId != null ? findElem(state.selectedId) : null;
                const hId = sel ? hitTestHandle(sel, px, py) : null;
                if (hId) {
                    const hObj = getSelectionHandles(sel).find((x) => x.id === hId);
                    canvasEl.style.cursor = hObj ? hObj.cursor : "pointer";
                } else {
                    const anyHit = state.elements.some((el) => hitTestElement(el, px, py));
                    canvasEl.style.cursor = anyHit ? "grab" : "default";
                }
            }
            return;
        }

        if (state.dragMode === "create" && state.drawing) {
            const d = state.drawing;
            if (d.type === "arrow") {
                d.x2 = px;
                d.y2 = py;
            } else if (d.type === "rect" || d.type === "ellipse" || d.type === "note" || d.type === "blur") {
                d.w = px - state.dragStart.x;
                d.h = py - state.dragStart.y;
            } else if (d.type === "pen" || d.type === "highlighter") {
                const last = d.points[d.points.length - 1];
                if (Math.hypot(px - last.x, py - last.y) >= 2.5) {
                    d.points.push({ x: px, y: py });
                }
            }
            render();
            return;
        }

        const sel = findElem(state.selectedId);
        if (!sel || !state.dragOrigElem) return;

        const dx = px - state.dragStart.x;
        const dy = py - state.dragStart.y;
        const orig = state.dragOrigElem;

        if (state.dragMode === "move") {
            if (sel.type === "arrow") {
                sel.x1 = orig.x1 + dx;
                sel.y1 = orig.y1 + dy;
                sel.x2 = orig.x2 + dx;
                sel.y2 = orig.y2 + dy;
            } else if (sel.type === "pen" || sel.type === "highlighter") {
                sel.points = orig.points.map((p) => ({ x: p.x + dx, y: p.y + dy }));
            } else {
                sel.x = orig.x + dx;
                sel.y = orig.y + dy;
            }
            render();
        } else if (state.dragMode === "resize") {
            if (sel.type === "arrow") {
                if (state.dragHandle === "p1") {
                    sel.x1 = orig.x1 + dx;
                    sel.y1 = orig.y1 + dy;
                } else {
                    sel.x2 = orig.x2 + dx;
                    sel.y2 = orig.y2 + dy;
                }
            } else {
                const ob = getElemBox(orig);
                let nx = ob.x, ny = ob.y, nw = ob.w, nh = ob.h;
                if (state.dragHandle.includes("w")) {
                    nx = ob.x + dx;
                    nw = ob.w - dx;
                }
                if (state.dragHandle.includes("e")) {
                    nw = ob.w + dx;
                }
                if (state.dragHandle.includes("n")) {
                    ny = ob.y + dy;
                    nh = ob.h - dy;
                }
                if (state.dragHandle.includes("s")) {
                    nh = ob.h + dy;
                }
                if (nw < 24) {
                    if (state.dragHandle.includes("w")) nx = ob.x + ob.w - 24;
                    nw = 24;
                }
                if (nh < 24) {
                    if (state.dragHandle.includes("n")) ny = ob.y + ob.h - 24;
                    nh = 24;
                }
                sel.x = nx;
                sel.y = ny;
                sel.w = nw;
                sel.h = nh;
            }
            render();
        }
    }

    function onPointerUp(e) {
        if (canvasEl.hasPointerCapture(e.pointerId)) {
            canvasEl.releasePointerCapture(e.pointerId);
        }

        if (state.dragMode === "create" && state.drawing) {
            const d = state.drawing;
            state.drawing = null;
            state.dragMode = null;

            if (d.type === "arrow") {
                if (Math.hypot(d.x2 - d.x1, d.y2 - d.y1) >= 8) {
                    state.elements.push(d);
                    state.selectedId = d.id;
                    pushHistory();
                }
            } else if (d.type === "note") {
                let b = getElemBox(d);
                if (b.w < 40 && b.h < 40) {
                    // Single click creates a default 230x115 sticky note box
                    b = {
                        x: Math.min(d.x, window.innerWidth - 240),
                        y: Math.min(d.y, window.innerHeight - 130),
                        w: 230,
                        h: 115
                    };
                } else {
                    b.w = Math.max(140, b.w);
                    b.h = Math.max(76, b.h);
                }
                d.x = b.x;
                d.y = b.y;
                d.w = b.w;
                d.h = b.h;
                state.elements.push(d);
                state.selectedId = d.id;
                render();
                openTextEditor(d, true);
                return;
            } else if (d.type === "rect" || d.type === "ellipse" || d.type === "blur") {
                const b = getElemBox(d);
                if (b.w >= 8 && b.h >= 8) {
                    d.x = b.x;
                    d.y = b.y;
                    d.w = b.w;
                    d.h = b.h;
                    state.elements.push(d);
                    state.selectedId = d.id;
                    pushHistory();
                }
            } else if (d.type === "pen" || d.type === "highlighter") {
                if (d.points.length >= 2) {
                    state.elements.push(d);
                    state.selectedId = d.id;
                    pushHistory();
                }
            }
            render();
            updateToolbarState();
            return;
        }

        if (state.dragMode === "move" || state.dragMode === "resize") {
            state.dragMode = null;
            state.dragHandle = null;
            state.dragOrigElem = null;
            pushHistory();
            render();
        }
    }

    function onDoubleClick(e) {
        if (state.isNavigating) return;
        const px = e.clientX;
        const py = e.clientY;
        for (let i = state.elements.length - 1; i >= 0; i--) {
            const el = state.elements[i];
            if ((el.type === "note" || el.type === "text" || el.type === "pin") && hitTestElement(el, px, py)) {
                state.selectedId = el.id;
                if (el.type === "pin") {
                    openPinEditor(el);
                } else {
                    openTextEditor(el, false);
                }
                return;
            }
        }
    }

    function updatePinHoverTooltip(px, py) {
        if (!pinTooltipEl) return;
        if (state.editingElemId != null || state.isNavigating) {
            pinTooltipEl.style.display = "none";
            return;
        }
        let found = null;
        let idx = 0;
        for (const el of state.elements) {
            if (el.type === "pin") {
                idx++;
                if (hitTestElement(el, px, py)) {
                    found = { el, num: idx };
                }
            }
        }
        if (found && (found.el.text || "").trim()) {
            pinTooltipEl.textContent = `#${found.num} : ${found.el.text}`;
            pinTooltipEl.style.display = "block";
            pinTooltipEl.style.left = Math.min(px + 14, window.innerWidth - 270) + "px";
            pinTooltipEl.style.top = Math.min(py + 14, window.innerHeight - 90) + "px";
        } else {
            pinTooltipEl.style.display = "none";
        }
    }

    /* ---------------- Inline Editors (Note / Text / Pin) ---------------- */

    function openTextEditor(elem, isNew) {
        state.editingElemId = elem.id;
        textEditorEl.dataset.isNew = isNew ? "1" : "0";
        textEditorEl.value = elem.text || "";

        if (elem.type === "note") {
            const b = getElemBox(elem);
            textEditorEl.style.left = b.x + "px";
            textEditorEl.style.top = (b.y + 24) + "px";
            textEditorEl.style.width = Math.max(150, b.w) + "px";
            textEditorEl.style.height = Math.max(64, b.h - 24) + "px";
            textEditorEl.style.fontSize = "13px";
        } else {
            textEditorEl.style.left = Math.min(elem.x, window.innerWidth - 240) + "px";
            textEditorEl.style.top = Math.min(elem.y, window.innerHeight - 90) + "px";
            textEditorEl.style.width = "230px";
            textEditorEl.style.height = "72px";
            textEditorEl.style.fontSize = "14px";
        }
        textEditorEl.style.borderColor = elem.color || "#1d4ed8";
        textEditorEl.style.display = "block";
        setTimeout(() => textEditorEl.focus(), 10);
    }

    function commitTextEditor() {
        if (state.editingElemId == null || textEditorEl.style.display === "none") return;
        const id = state.editingElemId;
        const isNew = textEditorEl.dataset.isNew === "1";
        const val = textEditorEl.value.trim();
        state.editingElemId = null;
        textEditorEl.style.display = "none";

        const el = findElem(id);
        if (!el) return;

        if (!val && el.type === "text") {
            state.elements = state.elements.filter((x) => x.id !== id);
            state.selectedId = null;
            if (!isNew) pushHistory();
        } else {
            el.text = val;
            pushHistory();
        }
        render();
        updateToolbarState();
    }

    function openPinEditor(elem) {
        state.editingElemId = elem.id;
        let pinNum = 0;
        for (const x of state.elements) {
            if (x.type === "pin") pinNum++;
            if (x.id === elem.id) break;
        }
        pinPopoverEl.querySelector("#sgpf-pin-pop-title").textContent = `Repère #${pinNum}`;
        pinTextareaEl.value = elem.text || "";

        const left = Math.min(Math.max(12, elem.x + 18), window.innerWidth - 276);
        const top = Math.min(Math.max(66, elem.y - 24), window.innerHeight - 175);
        pinPopoverEl.style.left = left + "px";
        pinPopoverEl.style.top = top + "px";
        pinPopoverEl.style.display = "block";
        setTimeout(() => pinTextareaEl.focus(), 10);
    }

    function commitPinEditor() {
        if (state.editingElemId == null || pinPopoverEl.style.display === "none") return;
        const id = state.editingElemId;
        const val = pinTextareaEl.value.trim();
        state.editingElemId = null;
        pinPopoverEl.style.display = "none";

        const el = findElem(id);
        if (el) {
            el.text = val;
            pushHistory();
            render();
            updateToolbarState();
        }
    }

    function commitActiveEditors() {
        commitTextEditor();
        commitPinEditor();
    }

    /* ---------------- Canvas Vector Renderer ---------------- */

    function measureTextBlock(text, fontSize, maxWidth) {
        const tmp = ctx || document.createElement("canvas").getContext("2d");
        tmp.save();
        tmp.font = `600 ${fontSize}px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif`;
        const lines = wrapTextLines(tmp, text || "", maxWidth);
        let maxW = 0;
        for (const line of lines) {
            const w = tmp.measureText(line).width;
            if (w > maxW) maxW = w;
        }
        tmp.restore();
        return {
            lines,
            width: maxW,
            height: Math.max(1, lines.length) * (fontSize * 1.35)
        };
    }

    function wrapTextLines(context, text, maxWidth) {
        const paragraphs = String(text || "").split("\n");
        const out = [];
        for (const para of paragraphs) {
            if (!para.trim()) {
                out.push("");
                continue;
            }
            const words = para.split(/\s+/);
            let current = "";
            for (const word of words) {
                const candidate = current ? current + " " + word : word;
                if (context.measureText(candidate).width <= maxWidth) {
                    current = candidate;
                } else {
                    if (current) out.push(current);
                    if (context.measureText(word).width <= maxWidth) {
                        current = word;
                    } else {
                        // Break very long token
                        let chunk = "";
                        for (const ch of word) {
                            if (context.measureText(chunk + ch).width > maxWidth && chunk) {
                                out.push(chunk);
                                chunk = ch;
                            } else {
                                chunk += ch;
                            }
                        }
                        current = chunk;
                    }
                }
            }
            if (current) out.push(current);
        }
        return out;
    }

    function roundRectPath(c, x, y, w, h, r) {
        const rad = Math.min(r, w / 2, h / 2);
        c.beginPath();
        c.moveTo(x + rad, y);
        c.arcTo(x + w, y, x + w, y + h, rad);
        c.arcTo(x + w, y + h, x, y + h, rad);
        c.arcTo(x, y + h, x, y, rad);
        c.arcTo(x, y, x + w, y, rad);
        c.closePath();
    }

    function drawAllElements(targetCtx, elementsList, options) {
        const showLiveBlurMask = options.showLiveBlurMask;
        const selectedId = options.selectedId;

        let pinNum = 0;
        let noteNum = 0;

        for (const el of elementsList) {
            targetCtx.save();

            if (el.type === "highlighter") {
                targetCtx.globalAlpha = 0.35;
                targetCtx.strokeStyle = el.color;
                targetCtx.lineWidth = el.strokeWidth || 18;
                targetCtx.lineCap = "round";
                targetCtx.lineJoin = "round";
                drawSmoothPath(targetCtx, el.points);
            } else if (el.type === "pen") {
                targetCtx.strokeStyle = el.color;
                targetCtx.lineWidth = el.strokeWidth || 3;
                targetCtx.lineCap = "round";
                targetCtx.lineJoin = "round";
                drawSmoothPath(targetCtx, el.points);
            } else if (el.type === "rect") {
                const b = getElemBox(el);
                roundRectPath(targetCtx, b.x, b.y, b.w, b.h, 6);
                targetCtx.fillStyle = hexToRgba(el.color, 0.08);
                targetCtx.fill();
                targetCtx.strokeStyle = el.color;
                targetCtx.lineWidth = el.strokeWidth || 3;
                targetCtx.stroke();
            } else if (el.type === "ellipse") {
                const b = getElemBox(el);
                targetCtx.beginPath();
                targetCtx.ellipse(b.x + b.w / 2, b.y + b.h / 2, Math.max(2, b.w / 2), Math.max(2, b.h / 2), 0, 0, Math.PI * 2);
                targetCtx.fillStyle = hexToRgba(el.color, 0.08);
                targetCtx.fill();
                targetCtx.strokeStyle = el.color;
                targetCtx.lineWidth = el.strokeWidth || 3;
                targetCtx.stroke();
            } else if (el.type === "arrow") {
                drawArrow(targetCtx, el.x1, el.y1, el.x2, el.y2, el.color, el.strokeWidth || 3);
            } else if (el.type === "blur") {
                const b = getElemBox(el);
                if (showLiveBlurMask) {
                    roundRectPath(targetCtx, b.x, b.y, b.w, b.h, 4);
                    targetCtx.fillStyle = "rgba(15, 23, 42, 0.55)";
                    targetCtx.fill();
                    targetCtx.strokeStyle = "#94a3b8";
                    targetCtx.setLineDash([5, 4]);
                    targetCtx.lineWidth = 1.5;
                    targetCtx.stroke();
                    targetCtx.setLineDash([]);
                    targetCtx.fillStyle = "#f8fafc";
                    targetCtx.font = '600 11px -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif';
                    targetCtx.textAlign = "center";
                    targetCtx.textBaseline = "middle";
                    if (b.w >= 54 && b.h >= 22) {
                        targetCtx.fillText("MASQUÉ", b.x + b.w / 2, b.y + b.h / 2);
                    }
                } else {
                    // Subtle border around already-pixelated region on exported PNG
                    roundRectPath(targetCtx, b.x, b.y, b.w, b.h, 3);
                    targetCtx.strokeStyle = "rgba(100, 116, 139, 0.45)";
                    targetCtx.lineWidth = 1;
                    targetCtx.stroke();
                }
            } else if (el.type === "note") {
                noteNum++;
                drawNoteBox(targetCtx, el, noteNum);
            } else if (el.type === "text") {
                drawTextLabel(targetCtx, el);
            } else if (el.type === "pin") {
                pinNum++;
                drawPinBadge(targetCtx, el, pinNum);
            }

            targetCtx.restore();
        }

        if (selectedId != null) {
            const sel = elementsList.find((x) => x.id === selectedId);
            if (sel) {
                drawSelectionOutline(targetCtx, sel);
            }
        }
    }

    function drawSmoothPath(c, points) {
        if (!points || points.length === 0) return;
        c.beginPath();
        c.moveTo(points[0].x, points[0].y);
        if (points.length === 1) {
            c.lineTo(points[0].x + 0.1, points[0].y + 0.1);
        } else {
            for (let i = 1; i < points.length - 1; i++) {
                const midX = (points[i].x + points[i + 1].x) / 2;
                const midY = (points[i].y + points[i + 1].y) / 2;
                c.quadraticCurveTo(points[i].x, points[i].y, midX, midY);
            }
            const last = points[points.length - 1];
            c.lineTo(last.x, last.y);
        }
        c.stroke();
    }

    function drawArrow(c, x1, y1, x2, y2, color, width) {
        const angle = Math.atan2(y2 - y1, x2 - x1);
        const headLen = Math.max(12, width * 3.8);
        const shaftEndX = x2 - Math.cos(angle) * (headLen * 0.65);
        const shaftEndY = y2 - Math.sin(angle) * (headLen * 0.65);

        c.strokeStyle = color;
        c.fillStyle = color;
        c.lineWidth = width;
        c.lineCap = "round";

        c.beginPath();
        c.moveTo(x1, y1);
        c.lineTo(shaftEndX, shaftEndY);
        c.stroke();

        c.beginPath();
        c.moveTo(x2, y2);
        c.lineTo(x2 - headLen * Math.cos(angle - Math.PI / 6), y2 - headLen * Math.sin(angle - Math.PI / 6));
        c.lineTo(x2 - headLen * Math.cos(angle + Math.PI / 6), y2 - headLen * Math.sin(angle + Math.PI / 6));
        c.closePath();
        c.fill();
    }

    function drawNoteBox(c, el, noteNum) {
        const b = getElemBox(el);
        const accent = el.color || "#f59e0b";

        c.shadowColor = "rgba(15, 23, 42, 0.2)";
        c.shadowBlur = 14;
        c.shadowOffsetY = 4;

        roundRectPath(c, b.x, b.y, b.w, b.h, 8);
        c.fillStyle = "#fefce8";
        c.fill();

        c.shadowColor = "transparent";
        c.shadowBlur = 0;
        c.shadowOffsetY = 0;

        c.strokeStyle = accent;
        c.lineWidth = 2;
        c.stroke();

        // Top colored strip
        c.save();
        roundRectPath(c, b.x, b.y, b.w, b.h, 8);
        c.clip();
        c.fillStyle = accent;
        c.fillRect(b.x, b.y, b.w, 24);
        c.restore();

        c.fillStyle = "#ffffff";
        c.font = '700 11px -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif';
        c.textBaseline = "middle";
        c.fillText(`NOTE #${noteNum}`, b.x + 10, b.y + 12);

        // Text body
        const content = (el.text || "").trim() || "(Double-cliquer pour éditer)";
        const isPlaceholder = !(el.text || "").trim();
        c.fillStyle = isPlaceholder ? "#94a3b8" : "#0f172a";
        c.font = '500 13px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
        c.textBaseline = "top";

        const maxW = Math.max(40, b.w - 20);
        const lines = wrapTextLines(c, content, maxW);
        let ty = b.y + 32;
        const lineH = 18;
        for (const line of lines) {
            if (ty + lineH > b.y + b.h - 6) break;
            c.fillText(line, b.x + 10, ty);
            ty += lineH;
        }
    }

    function drawTextLabel(c, el) {
        const text = (el.text || "").trim();
        if (!text) return;
        const fontSize = 15;
        c.font = `700 ${fontSize}px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif`;
        const lines = wrapTextLines(c, text, 280);
        let maxW = 0;
        for (const l of lines) {
            const w = c.measureText(l).width;
            if (w > maxW) maxW = w;
        }
        const padX = 8, padY = 5;
        const lineH = fontSize * 1.35;
        const boxW = maxW + padX * 2;
        const boxH = lines.length * lineH + padY * 2;

        roundRectPath(c, el.x, el.y, boxW, boxH, 6);
        c.fillStyle = "rgba(255, 255, 255, 0.92)";
        c.fill();
        c.strokeStyle = hexToRgba(el.color, 0.55);
        c.lineWidth = 1.5;
        c.stroke();

        c.fillStyle = el.color || "#0f172a";
        c.textBaseline = "top";
        lines.forEach((line, idx) => {
            c.fillText(line, el.x + padX, el.y + padY + idx * lineH);
        });
    }

    function drawPinBadge(c, el, pinNum) {
        c.shadowColor = "rgba(15, 23, 42, 0.25)";
        c.shadowBlur = 8;
        c.shadowOffsetY = 2;

        c.beginPath();
        c.arc(el.x, el.y, 14, 0, Math.PI * 2);
        c.fillStyle = el.color || "#ef4444";
        c.fill();

        c.shadowColor = "transparent";
        c.shadowBlur = 0;
        c.shadowOffsetY = 0;

        c.lineWidth = 2.5;
        c.strokeStyle = "#ffffff";
        c.stroke();

        c.fillStyle = "#ffffff";
        c.font = '700 13px -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif';
        c.textAlign = "center";
        c.textBaseline = "middle";
        c.fillText(String(pinNum), el.x, el.y + 0.5);
    }

    function drawSelectionOutline(c, el) {
        const b = getElemBox(el);
        c.save();
        c.strokeStyle = "#2563eb";
        c.lineWidth = 1.5;
        c.setLineDash([4, 4]);
        c.strokeRect(b.x - 4, b.y - 4, b.w + 8, b.h + 8);
        c.setLineDash([]);

        const handles = getSelectionHandles(el);
        for (const h of handles) {
            c.fillStyle = "#ffffff";
            c.strokeStyle = "#2563eb";
            c.lineWidth = 2;
            c.beginPath();
            c.rect(h.x - 4.5, h.y - 4.5, 9, 9);
            c.fill();
            c.stroke();
        }
        c.restore();
    }

    function render() {
        if (!ctx || !canvasEl) return;
        ctx.clearRect(0, 0, window.innerWidth, window.innerHeight);
        const list = state.drawing ? state.elements.concat([state.drawing]) : state.elements;
        drawAllElements(ctx, list, {
            showLiveBlurMask: true,
            selectedId: state.selectedId
        });
    }

    function hexToRgba(hex, alpha) {
        const clean = (hex || "#1d4ed8").replace("#", "");
        if (clean.length !== 6) return `rgba(29, 78, 216, ${alpha})`;
        const r = parseInt(clean.slice(0, 2), 16);
        const g = parseInt(clean.slice(2, 4), 16);
        const b = parseInt(clean.slice(4, 6), 16);
        return `rgba(${r}, ${g}, ${b}, ${alpha})`;
    }

    /* ---------------- Capture, Redact, Stamp Footer & Modal ---------------- */

    function syncFormValuesToClone(origRoot, clonedRoot) {
        const origFields = origRoot.querySelectorAll("input, textarea, select");
        const cloneFields = clonedRoot.querySelectorAll("input, textarea, select");
        const count = Math.min(origFields.length, cloneFields.length);
        for (let i = 0; i < count; i++) {
            const src = origFields[i];
            const dst = cloneFields[i];
            if (src.tagName === "SELECT") {
                dst.selectedIndex = src.selectedIndex;
                for (let j = 0; j < src.options.length && j < dst.options.length; j++) {
                    dst.options[j].selected = src.options[j].selected;
                    if (src.options[j].selected) dst.options[j].setAttribute("selected", "selected");
                    else dst.options[j].removeAttribute("selected");
                }
            } else if (src.tagName === "TEXTAREA") {
                dst.value = src.value;
                dst.textContent = src.value;
            } else if (src.tagName === "INPUT") {
                if (src.type === "checkbox" || src.type === "radio") {
                    dst.checked = src.checked;
                    if (src.checked) dst.setAttribute("checked", "checked");
                    else dst.removeAttribute("checked");
                } else {
                    dst.value = src.value;
                    dst.setAttribute("value", src.value);
                }
            }
        }
    }

    function applyScrollAlignmentToClone(clonedBody, vw, vh, sx, sy) {
        clonedBody.style.overflow = "hidden";
        clonedBody.style.width = vw + "px";
        clonedBody.style.height = vh + "px";
        if (sx === 0 && sy === 0) return;

        const origSidebar = document.querySelector(".v3-sidebar");
        const isStickySidebar = origSidebar && window.getComputedStyle(origSidebar).position === "sticky";

        if (isStickySidebar) {
            const ws = clonedBody.querySelector(".v3-workspace");
            if (ws) {
                ws.style.transform = `translate(${-sx}px, ${-sy}px)`;
                ws.style.transformOrigin = "top left";
            }
        } else {
            const v3Body = clonedBody.querySelector(".v3-body");
            if (v3Body) {
                v3Body.style.transform = `translate(${-sx}px, ${-sy}px)`;
                v3Body.style.transformOrigin = "top left";
            }
        }
    }

    function applyPixelateRedaction(targetCtx, capturedCanvas, blurElems, vw, vh) {
        if (!blurElems.length) return;
        const scaleX = capturedCanvas.width / vw;
        const scaleY = capturedCanvas.height / vh;

        for (const el of blurElems) {
            const b = getElemBox(el);
            const rx = Math.max(0, Math.floor(b.x));
            const ry = Math.max(0, Math.floor(b.y));
            const rw = Math.min(vw - rx, Math.ceil(b.w));
            const rh = Math.min(vh - ry, Math.ceil(b.h));
            if (rw <= 2 || rh <= 2) continue;

            const tiny = document.createElement("canvas");
            tiny.width = Math.max(2, Math.round(rw / 12));
            tiny.height = Math.max(2, Math.round(rh / 12));
            const tinyCtx = tiny.getContext("2d");
            tinyCtx.drawImage(
                capturedCanvas,
                rx * scaleX, ry * scaleY, rw * scaleX, rh * scaleY,
                0, 0, tiny.width, tiny.height
            );

            targetCtx.save();
            targetCtx.imageSmoothingEnabled = false;
            targetCtx.drawImage(tiny, 0, 0, tiny.width, tiny.height, rx, ry, rw, rh);
            targetCtx.restore();
        }
    }

    function computePinLegendRows(measureCtx, vw) {
        const pins = [];
        let num = 0;
        for (const el of state.elements) {
            if (el.type === "pin") {
                num++;
                const txt = (el.text || "").trim();
                if (txt) {
                    pins.push({ num, color: el.color || "#ef4444", text: txt });
                }
            }
        }
        if (pins.length === 0) return { pins: [], lines: [], height: 0 };

        measureCtx.save();
        measureCtx.font = '500 12px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
        const maxW = Math.max(240, vw - 44);
        const lines = [];
        for (const p of pins) {
            const wrapped = wrapTextLines(measureCtx, `${p.text}`, maxW - 26);
            wrapped.forEach((line, idx) => {
                lines.push({
                    badge: idx === 0 ? p.num : null,
                    color: p.color,
                    text: line
                });
            });
        }
        measureCtx.restore();
        const height = 22 + lines.length * 20;
        return { pins, lines, height };
    }

    function drawLegendAndFooter(targetCtx, vw, vh, legendInfo, footerH) {
        // Pin legend band
        if (legendInfo.height > 0) {
            const ly = vh;
            targetCtx.save();
            targetCtx.fillStyle = "#f1f5f9";
            targetCtx.fillRect(0, ly, vw, legendInfo.height);
            targetCtx.fillStyle = "#cbd5e1";
            targetCtx.fillRect(0, ly, vw, 1);

            let y = ly + 18;
            targetCtx.font = '500 12px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
            targetCtx.textBaseline = "middle";
            for (const row of legendInfo.lines) {
                if (row.badge != null) {
                    targetCtx.beginPath();
                    targetCtx.arc(22, y, 8, 0, Math.PI * 2);
                    targetCtx.fillStyle = row.color;
                    targetCtx.fill();
                    targetCtx.fillStyle = "#ffffff";
                    targetCtx.font = '700 10px -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif';
                    targetCtx.textAlign = "center";
                    targetCtx.fillText(String(row.badge), 22, y + 0.5);
                }
                targetCtx.fillStyle = "#0f172a";
                targetCtx.font = '500 12px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                targetCtx.textAlign = "left";
                targetCtx.fillText(row.text, 38, y);
                y += 20;
            }
            targetCtx.restore();
        }

        // Auto-stamped context footer
        const fy = vh + legendInfo.height;
        const meta = getContextMeta();
        const nowStr = formatNowStamp().display;
        const leftText = `SGPF Prototype  •  ${meta.title} (${meta.uri})`;
        const rightText = `Profil : ${meta.role || "-"} (${meta.user || "-"})  •  ${nowStr}  •  ${vw}×${vh}`;

        targetCtx.save();
        targetCtx.fillStyle = "#1e293b";
        targetCtx.fillRect(0, fy, vw, footerH);

        targetCtx.fillStyle = "#f8fafc";
        targetCtx.font = '600 12px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
        targetCtx.textBaseline = "middle";
        targetCtx.textAlign = "left";
        targetCtx.fillText(leftText, 16, fy + footerH / 2);

        targetCtx.fillStyle = "#cbd5e1";
        targetCtx.font = '500 11.5px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
        targetCtx.textAlign = "right";
        targetCtx.fillText(rightText, vw - 16, fy + footerH / 2);
        targetCtx.restore();
    }

    async function finishAndCapture() {
        commitActiveEditors();
        state.selectedId = null;
        render();

        const vw = window.innerWidth;
        const vh = window.innerHeight;
        const sx = window.scrollX || 0;
        const sy = window.scrollY || 0;
        const scale = Math.min(window.devicePixelRatio || 1, 2);

        rootEl.style.display = "none";
        busyEl.style.display = "flex";

        // Let browser repaint without overlay before capturing
        await new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)));

        try {
            let capturedCanvas;
            if (window.modernScreenshot && typeof window.modernScreenshot.domToCanvas === "function") {
                capturedCanvas = await window.modernScreenshot.domToCanvas(document.body, {
                    width: vw,
                    height: vh,
                    scale: scale,
                    backgroundColor: "#f8fafc",
                    filter: (node) => {
                        if (!(node instanceof Element)) return true;
                        if (node.hasAttribute("data-annotator-ignore")) return false;
                        if (node.id === "sgpf-annotator-root" || node.id === "sgpf-annotator-modal" || node.id === "sgpf-annotator-busy" || node.id === "lithoTooltip") {
                            return false;
                        }
                        return true;
                    },
                    onCloneNode: (clonedBody) => {
                        syncFormValuesToClone(document.body, clonedBody);
                        applyScrollAlignmentToClone(clonedBody, vw, vh, sx, sy);
                    }
                });
            } else {
                // Fallback blank canvas if capture lib missing
                capturedCanvas = document.createElement("canvas");
                capturedCanvas.width = Math.round(vw * scale);
                capturedCanvas.height = Math.round(vh * scale);
            }

            const exportCanvas = document.createElement("canvas");
            const measureCtx = exportCanvas.getContext("2d");
            const legendInfo = computePinLegendRows(measureCtx, vw);
            const footerH = 40;
            const totalH = vh + legendInfo.height + footerH;

            exportCanvas.width = Math.round(vw * scale);
            exportCanvas.height = Math.round(totalH * scale);

            const exportCtx = exportCanvas.getContext("2d");
            exportCtx.setTransform(scale, 0, 0, scale, 0, 0);

            // 1. Background + captured DOM viewport
            exportCtx.fillStyle = "#f8fafc";
            exportCtx.fillRect(0, 0, vw, totalH);
            exportCtx.drawImage(capturedCanvas, 0, 0, vw, vh);

            // 2. Real pixelation for blur boxes
            const blurElems = state.elements.filter((el) => el.type === "blur");
            applyPixelateRedaction(exportCtx, capturedCanvas, blurElems, vw, vh);

            // 3. Draw annotations without selection handles
            drawAllElements(exportCtx, state.elements, {
                showLiveBlurMask: false,
                selectedId: null
            });

            // 4. Pin legend + context footer
            drawLegendAndFooter(exportCtx, vw, vh, legendInfo, footerH);

            const blob = await new Promise((resolve) => exportCanvas.toBlob(resolve, "image/png"));
            if (!blob) throw new Error("Impossible de générer l'image PNG.");

            revokeCaptureUrl();
            state.captureBlob = blob;
            state.captureUrl = URL.createObjectURL(blob);
            state.captureFilename = buildDefaultFilename();
            state.captureNotesText = buildExtractedNotesText();

            busyEl.style.display = "none";
            openDoneModal();
        } catch (err) {
            console.error("Erreur capture feedback :", err);
            busyEl.style.display = "none";
            rootEl.style.display = "block";
            window.alert("La capture d'écran a échoué : " + (err && err.message ? err.message : err));
        }
    }

    function openDoneModal() {
        const meta = getContextMeta();
        modalEl.querySelector("#sgpfModalPreviewImg").src = state.captureUrl;
        modalEl.querySelector("#sgpfModalFilename").value = state.captureFilename;
        modalEl.querySelector("#sgpfModalMeta").textContent = `${meta.title} (${meta.uri}) • Profil : ${meta.role || "-"}`;

        const notesWrap = modalEl.querySelector("#sgpfModalNotesWrap");
        const notesInput = modalEl.querySelector("#sgpfModalNotesText");
        if (state.captureNotesText) {
            notesInput.value = state.captureNotesText;
            notesWrap.classList.remove("d-none");
        } else {
            notesInput.value = "";
            notesWrap.classList.add("d-none");
        }

        setModalAlert(null, "");
        const submitBtn = modalEl.querySelector("#sgpfModalSubmitBtn");
        submitBtn.disabled = false;
        submitBtn.innerHTML = '<i class="bi bi-send"></i> Envoyer au journal';

        modalEl.style.display = "flex";
    }

    function resumeAnnotationFromModal() {
        modalEl.style.display = "none";
        rootEl.style.display = "block";
        resizeCanvas();
        render();
        updateToolbarState();
    }

    function setModalAlert(type, htmlContent) {
        const el = modalEl.querySelector("#sgpfModalStatusAlert");
        if (!type) {
            el.className = "d-none";
            el.innerHTML = "";
            return;
        }
        const cls = type === "ok" ? "v3-alert v3-alert-ok mb-0"
            : (type === "warn" ? "v3-alert v3-alert-warn mb-0" : "v3-alert v3-alert-error mb-0");
        el.className = cls;
        el.innerHTML = htmlContent;
    }

    function sanitizeClientFilename(raw) {
        let name = (raw || "").trim() || state.captureFilename || "feedback-sgpf.png";
        name = name.replace(/[\\/:*?"<>|]/g, "_");
        if (!name.toLowerCase().endsWith(".png")) name += ".png";
        return name;
    }

    async function saveToPc() {
        if (!state.captureBlob) return;
        const filename = sanitizeClientFilename(modalEl.querySelector("#sgpfModalFilename").value);

        if ("showSaveFilePicker" in window) {
            try {
                const handle = await window.showSaveFilePicker({
                    suggestedName: filename,
                    types: [{
                        description: "Image PNG",
                        accept: { "image/png": [".png"] }
                    }]
                });
                const writable = await handle.createWritable();
                await writable.write(state.captureBlob);
                await writable.close();
                setModalAlert("ok", `<span><i class="bi bi-check-circle me-1"></i> Capture enregistrée sur votre PC (${escapeHtml(filename)}).</span>`);
                return;
            } catch (err) {
                if (err && err.name === "AbortError") {
                    return; // User cancelled Save As dialog
                }
                // Fall back to standard download on unexpected error
            }
        }

        const a = document.createElement("a");
        a.href = state.captureUrl;
        a.download = filename;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setModalAlert("ok", `<span><i class="bi bi-download me-1"></i> Téléchargement lancé (${escapeHtml(filename)}).</span>`);
    }

    async function copyToClipboard() {
        if (!state.captureBlob) return;
        try {
            if (!navigator.clipboard || typeof window.ClipboardItem === "undefined") {
                throw new Error("API presse-papiers non disponible dans ce navigateur.");
            }
            await navigator.clipboard.write([
                new window.ClipboardItem({ "image/png": state.captureBlob })
            ]);
            setModalAlert("ok", '<span><i class="bi bi-clipboard-check me-1"></i> Image copiée dans le presse-papiers (prête pour Ctrl+V dans Teams / Outlook / Word).</span>');
        } catch (err) {
            setModalAlert("warn", '<span><i class="bi bi-exclamation-triangle me-1"></i> Copie directe bloquée par le navigateur — utilisez <strong>Enregistrer sur le PC…</strong>.</span>');
        }
    }

    async function submitToBackend() {
        if (!state.captureBlob) return;
        const submitBtn = modalEl.querySelector("#sgpfModalSubmitBtn");
        submitBtn.disabled = true;
        submitBtn.innerHTML = '<span class="spinner-border spinner-border-sm me-1"></span> Envoi…';

        try {
            const meta = getContextMeta();
            const filename = sanitizeClientFilename(modalEl.querySelector("#sgpfModalFilename").value);
            const categorie = modalEl.querySelector("#sgpfModalCategorie").value;
            const priorite = modalEl.querySelector("#sgpfModalPriorite").value;
            const commentaire = modalEl.querySelector("#sgpfModalCommentaire").value.trim();
            const notesText = modalEl.querySelector("#sgpfModalNotesText").value.trim();

            const fd = new FormData();
            fd.append("image", state.captureBlob, filename);
            fd.append("filename", filename);
            fd.append("pageUrl", meta.uri);
            fd.append("pageTitle", meta.title);
            fd.append("auteurNom", meta.user);
            fd.append("roleCode", meta.roleCode);
            fd.append("roleLabel", meta.role);
            fd.append("categorie", categorie);
            fd.append("priorite", priorite);
            fd.append("commentaire", commentaire);
            fd.append("notesText", notesText);

            const ctx = window.SGPF_CTX || "";
            const resp = await fetch(`${ctx}/api/v1/feedback`, {
                method: "POST",
                body: fd
            });
            if (!resp.ok) {
                throw new Error("HTTP " + resp.status);
            }
            const data = await resp.json();
            submitBtn.innerHTML = '<i class="bi bi-check2"></i> Envoyé';
            setModalAlert("ok", `<span><i class="bi bi-check-circle me-1"></i> Feedback #${data.id} enregistré ! <a href="${ctx}/feedback" class="v3-link ms-1">Voir le journal</a></span>`);
        } catch (err) {
            submitBtn.disabled = false;
            submitBtn.innerHTML = '<i class="bi bi-send"></i> Envoyer au journal';
            setModalAlert("error", '<span><i class="bi bi-x-octagon me-1"></i> Échec de l\'envoi au serveur. Vous pouvez enregistrer le PNG sur votre PC.</span>');
        }
    }

    function escapeHtml(str) {
        return String(str).replace(/[&<>"']/g, (ch) => ({
            "&": "&amp;",
            "<": "&lt;",
            ">": "&gt;",
            '"': "&quot;",
            "'": "&#39;"
        }[ch]));
    }

    /* ---------------- Global Keyboard & Init ---------------- */

    function isTypingTarget(target) {
        if (!target) return false;
        const tag = target.tagName;
        return tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT" || target.isContentEditable;
    }

    document.addEventListener("keydown", (e) => {
        if (e.altKey && !e.ctrlKey && !e.metaKey && e.key.toLowerCase() === "a") {
            e.preventDefault();
            toggle();
            return;
        }

        if (modalEl && modalEl.style.display === "flex") {
            if (e.key === "Escape") {
                e.preventDefault();
                resumeAnnotationFromModal();
            }
            return;
        }

        if (!state.isOpen) return;

        if (isTypingTarget(e.target)) return;

        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "z") {
            e.preventDefault();
            if (e.shiftKey) redo();
            else undo();
            return;
        }

        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "y") {
            e.preventDefault();
            redo();
            return;
        }

        if (e.key === "Escape") {
            e.preventDefault();
            if (state.selectedId != null) {
                state.selectedId = null;
                updateToolbarState();
                render();
            } else {
                requestClose();
            }
            return;
        }

        if ((e.key === "Delete" || e.key === "Backspace") && state.selectedId != null) {
            e.preventDefault();
            deleteSelected();
            return;
        }

        if (!e.ctrlKey && !e.metaKey && !e.altKey) {
            const k = e.key.toUpperCase();
            const match = TOOLS.find((t) => t.key === k);
            if (match) {
                e.preventDefault();
                setTool(match.id);
            }
        }
    });

    document.addEventListener("DOMContentLoaded", () => {
        const triggerBtn = document.getElementById("sgpfAnnotateBtn");
        if (triggerBtn) {
            triggerBtn.addEventListener("click", () => toggle());
        }
    });

    window.SgpfAnnotator = {
        open,
        close: closeAllAndDiscard,
        toggle
    };
})();
