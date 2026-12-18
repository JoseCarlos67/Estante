(() => {
  "use strict";

  // Exact match with Android CharacterRole enum & colors
  const DEFAULT_ROLES = [
    { key: "PROTAGONIST", label: "Protagonista", color: "#6366F1", order: 0 },
    { key: "ANTAGONIST", label: "Antagonista", color: "#EF4444", order: 6 },
    { key: "ALLY", label: "Aliado", color: "#14B8A6", order: 4 },
    { key: "FAMILY", label: "Família", color: "#F59E0B", order: 1 },
    { key: "MENTOR", label: "Mentor", color: "#8B5CF6", order: 3 },
    { key: "ROMANCE", label: "Romance", color: "#EC4899", order: 2 },
    { key: "RIVAL", label: "Rival", color: "#F97316", order: 5 },
    { key: "HISTORICAL", label: "Histórico / Filósofo", color: "#06B6D4", order: 7 },
    { key: "FACTION", label: "Facção / Grupo", color: "#10B981", order: 8 },
    { key: "SUPPORTING", label: "Secundário", color: "#94A3B8", order: 9 },
  ];

  // Exact match with Android RelationType enum & colors
  const RELATION_TYPES = [
    { key: "FAMILY", label: "Família", color: "#F59E0B" },
    { key: "ROMANCE", label: "Romance", color: "#EC4899" },
    { key: "ALLY", label: "Aliado", color: "#14B8A6" },
    { key: "CONFLICT", label: "Conflito", color: "#EF4444" },
    { key: "NEUTRAL", label: "Outro", color: "#94A3B8" },
  ];

  const CUSTOM_PALETTE = [
    "#8B5CF6", "#06B6D4", "#10B981", "#F59E0B",
    "#EC4899", "#F97316", "#3B82F6", "#E11D48",
  ];

  // Exact physics constants matching CharacterGraphPhysics.kt (world dp units)
  const MIN_SEP_X = 158;
  const MIN_SEP_Y = 80;
  const IDEAL_EDGE_LENGTH = 158;
  const NODE_W = 136;
  const NODE_H = 50;

  const STORAGE_KEY = "estante_desktop_map_v1";

  const state = {
    bookTitle: "Novo Mapa",
    characters: [],
    relations: [],
    nextId: 1,
    selectedCharId: null,
    selectedRelId: null,
    connectFromId: null,
    sidebarTab: "chars",
    searchQuery: "",
    scale: 1,
    panX: 0,
    panY: 0,
    newGroupColor: CUSTOM_PALETTE[0],
    // Google Drive sync state
    driveConnected: false,
    driveHasSecret: false,
    driveEmail: null,
    driveLastSyncAt: null,
    driveAutoSync: true,
    driveSyncing: false,
    driveBooks: [],
    activeDriveBookKey: null,
  };

  let driveSyncTimer = null;
  let suppressAutoSync = false;

  // Interaction state
  let draggingNodeId = null;
  let isPanning = false;
  let dragStartScreen = { x: 0, y: 0 };
  let panStart = { x: 0, y: 0 };
  let didDragMove = false;
  let toastTimer = null;

  // DOM refs
  const canvas = document.getElementById("graphCanvas");
  const ctx = canvas.getContext("2d");
  const stage = document.getElementById("canvasStage");
  const bookTitleInput = document.getElementById("bookTitleInput");
  const sidebarList = document.getElementById("sidebarList");
  const searchInput = document.getElementById("searchInput");
  const charCountEl = document.getElementById("charCount");
  const relCountEl = document.getElementById("relCount");
  const zoomLabelEl = document.getElementById("zoomLabel");
  const connectBanner = document.getElementById("connectBanner");
  const connectFromName = document.getElementById("connectFromName");

  const inspectorEmpty = document.getElementById("inspectorEmpty");
  const charInspector = document.getElementById("charInspector");
  const relInspector = document.getElementById("relInspector");

  const edCharName = document.getElementById("edCharName");
  const edCharAlias = document.getElementById("edCharAlias");
  const edCharDesc = document.getElementById("edCharDesc");
  const defaultRoleChips = document.getElementById("defaultRoleChips");
  const customGroupChips = document.getElementById("customGroupChips");
  const newGroupBox = document.getElementById("newGroupBox");
  const newGroupNameInput = document.getElementById("newGroupNameInput");
  const newGroupPalette = document.getElementById("newGroupPalette");
  const charRelationsList = document.getElementById("charRelationsList");

  const edRelFrom = document.getElementById("edRelFrom");
  const edRelTo = document.getElementById("edRelTo");
  const edRelLabel = document.getElementById("edRelLabel");
  const edRelDirected = document.getElementById("edRelDirected");
  const relTypeChips = document.getElementById("relTypeChips");
  const relArrowPreview = document.getElementById("relArrowPreview");

  const toastEl = document.getElementById("toast");
  const browserFileInput = document.getElementById("browserFileInput");
  const browserSecretInput = document.getElementById("browserSecretInput");

  const btnDrive = document.getElementById("btnDrive");
  const driveBtnLabel = document.getElementById("driveBtnLabel");
  const driveBookSelect = document.getElementById("driveBookSelect");
  const driveModalBackdrop = document.getElementById("driveModalBackdrop");
  const driveDisconnectedView = document.getElementById("driveDisconnectedView");
  const driveConnectedView = document.getElementById("driveConnectedView");
  const secretStatusText = document.getElementById("secretStatusText");
  const driveEmailLabel = document.getElementById("driveEmailLabel");
  const driveLastSyncLabel = document.getElementById("driveLastSyncLabel");
  const chkDriveAutoSync = document.getElementById("chkDriveAutoSync");

  // Helpers
  function roleInfo(roleKey) {
    return DEFAULT_ROLES.find((r) => r.key === roleKey) || DEFAULT_ROLES[DEFAULT_ROLES.length - 1];
  }

  function relTypeInfo(typeKey) {
    return RELATION_TYPES.find((r) => r.key === typeKey) || RELATION_TYPES[RELATION_TYPES.length - 1];
  }

  function charColor(ch) {
    if (ch.customColorHex && /^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$/.test(ch.customColorHex.trim())) {
      return ch.customColorHex.trim();
    }
    return roleInfo(ch.role).color;
  }

  function charRoleLabel(ch) {
    return (ch.customGroup && ch.customGroup.trim()) ? ch.customGroup.trim() : roleInfo(ch.role).label;
  }

  function sanitizeHexColor(raw) {
    const s = typeof raw === "string" ? raw.trim() : "";
    return /^#[0-9a-fA-F]{6}$/.test(s) ? s : CUSTOM_PALETTE[0];
  }

  function safeCoord(v) {
    return typeof v === "number" && Number.isFinite(v) ? Number(v.toFixed(1)) : 0;
  }

  function getBookCustomGroups() {
    const seen = new Map();
    for (const ch of state.characters) {
      const g = (ch.customGroup || "").trim();
      if (!g) continue;
      const key = g.toLowerCase();
      if (!seen.has(key)) {
        seen.set(key, { name: g, color: sanitizeHexColor(ch.customColorHex) });
      }
    }
    return Array.from(seen.values());
  }

  function cssVar(name) {
    return getComputedStyle(document.documentElement).getPropertyValue(name).trim();
  }

  function showToast(msg, isError = false) {
    toastEl.textContent = msg;
    toastEl.classList.toggle("error", Boolean(isError));
    toastEl.classList.remove("hidden");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.add("hidden"), 3400);
  }

  function hasGtkBridge() {
    return Boolean(window.webkit && window.webkit.messageHandlers && window.webkit.messageHandlers.estante);
  }

  function hasPyWebViewBridge() {
    return Boolean(window.pywebview && window.pywebview.api);
  }

  function isLocalHttpMode() {
    return window.location.protocol === "http:" || window.location.protocol === "https:";
  }

  function postGtk(payload) {
    window.webkit.messageHandlers.estante.postMessage(JSON.stringify(payload));
  }

  // Undo / Redo snapshot stack (up to 40 states)
  const undoStack = [];
  const redoStack = [];
  let isApplyingHistory = false;
  const btnUndo = document.getElementById("btnUndo");
  const btnRedo = document.getElementById("btnRedo");

  function captureSnapshot() {
    return JSON.stringify({
      characters: state.characters,
      relations: state.relations,
      nextId: state.nextId,
    });
  }

  function updateUndoRedoButtons() {
    if (btnUndo) btnUndo.disabled = undoStack.length <= 1;
    if (btnRedo) btnRedo.disabled = redoStack.length === 0;
  }

  function pushUndoSnapshot() {
    if (isApplyingHistory) return;
    const snap = captureSnapshot();
    if (undoStack.length > 0 && undoStack[undoStack.length - 1] === snap) return;
    undoStack.push(snap);
    if (undoStack.length > 40) undoStack.shift();
    redoStack.length = 0;
    updateUndoRedoButtons();
  }

  function applySnapshot(snap) {
    try {
      const parsed = JSON.parse(snap);
      isApplyingHistory = true;
      state.characters = Array.isArray(parsed.characters) ? parsed.characters : [];
      state.relations = Array.isArray(parsed.relations) ? parsed.relations : [];
      state.nextId = parsed.nextId || (state.characters.length + state.relations.length + 10);
      if (state.selectedCharId && !state.characters.some((c) => c.id === state.selectedCharId)) {
        state.selectedCharId = null;
      }
      if (state.selectedRelId && !state.relations.some((r) => r.id === state.selectedRelId)) {
        state.selectedRelId = null;
      }
      persistLocal(true);
      renderAll();
    } finally {
      isApplyingHistory = false;
      updateUndoRedoButtons();
    }
  }

  function undoAction() {
    if (undoStack.length <= 1) return;
    const current = undoStack.pop();
    redoStack.push(current);
    applySnapshot(undoStack[undoStack.length - 1]);
    showToast("Alteração desfeita.");
  }

  function redoAction() {
    if (redoStack.length === 0) return;
    const next = redoStack.pop();
    undoStack.push(next);
    applySnapshot(next);
    showToast("Alteração refeita.");
  }

  if (btnUndo) btnUndo.addEventListener("click", undoAction);
  if (btnRedo) btnRedo.addEventListener("click", redoAction);

  // Persistence + debounced Google Drive auto-sync
  function persistLocal(triggerCloudSync = true) {
    pushUndoSnapshot();
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({
        bookTitle: state.bookTitle,
        characters: state.characters,
        relations: state.relations,
        nextId: state.nextId,
        activeDriveBookKey: state.activeDriveBookKey,
        driveAutoSync: state.driveAutoSync,
      }));
    } catch (_) {}
    if (triggerCloudSync && !suppressAutoSync) {
      scheduleDriveAutoSync();
    }
  }

  function restoreLocal() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return false;
      const parsed = JSON.parse(raw);
      if (!Array.isArray(parsed.characters)) return false;
      state.bookTitle = parsed.bookTitle || "Novo Mapa";
      state.characters = parsed.characters;
      state.relations = Array.isArray(parsed.relations) ? parsed.relations : [];
      state.nextId = parsed.nextId || (state.characters.length + state.relations.length + 10);
      state.activeDriveBookKey = parsed.activeDriveBookKey || null;
      if (typeof parsed.driveAutoSync === "boolean") {
        state.driveAutoSync = parsed.driveAutoSync;
        chkDriveAutoSync.checked = state.driveAutoSync;
      }
      bookTitleInput.value = state.bookTitle;
      return true;
    } catch (_) {
      return false;
    }
  }

  // Android-compatible CharacterMapExchange payload object
  function buildAndroidExchangePayload() {
    const now = Date.now();
    const seenNames = new Set();
    const dedupedChars = [];
    const nameById = new Map();
    for (const c of state.characters) {
      const trimmedName = String(c.name || "").trim();
      if (!trimmedName) continue;
      const norm = trimmedName.toLowerCase();
      if (seenNames.has(norm)) continue;
      seenNames.add(norm);
      nameById.set(c.id, trimmedName);
      dedupedChars.push({
        name: trimmedName,
        alias: c.alias && c.alias.trim() ? c.alias.trim() : null,
        description: (c.description || "").trim(),
        role: c.role || "SUPPORTING",
        customGroup: c.customGroup && c.customGroup.trim() ? c.customGroup.trim() : null,
        customColorHex: c.customColorHex && /^#[0-9a-fA-F]{6}$/.test(c.customColorHex.trim())
          ? c.customColorHex.trim()
          : null,
        posX: safeCoord(c.posX),
        posY: safeCoord(c.posY),
        createdAt: c.createdAt || now,
        updatedAt: c.updatedAt || now,
      });
    }
    return {
      bookTitle: state.bookTitle.trim(),
      characters: dedupedChars,
      relations: state.relations
        .map((r) => {
          const fromName = nameById.get(r.fromId);
          const toName = nameById.get(r.toId);
          if (!fromName || !toName || fromName === toName) return null;
          return {
            fromName,
            toName,
            label: (r.label || relTypeInfo(r.relationType).label).trim(),
            relationType: r.relationType || "NEUTRAL",
            isDirected: Boolean(r.isDirected),
            createdAt: r.createdAt || now,
          };
        })
        .filter(Boolean),
    };
  }

  function exportAndroidJson() {
    return JSON.stringify(buildAndroidExchangePayload(), null, 2);
  }

  let hasExplicitLocalFile = false;

  function importAndroidJson(rawText, sourceName, isInitialCliFile = false) {
    let parsed;
    try {
      parsed = JSON.parse(rawText);
    } catch (e) {
      showToast("Arquivo JSON inválido.", true);
      return;
    }
    if (!parsed || !Array.isArray(parsed.characters)) {
      showToast("Formato não reconhecido (esperado mapa JSON do Estante).", true);
      return;
    }
    // Disconnect from any active Drive book so importing a local file never overwrites a Drive book
    clearTimeout(driveSyncTimer);
    state.activeDriveBookKey = null;
    if (isInitialCliFile) hasExplicitLocalFile = true;

    const now = Date.now();
    state.bookTitle = parsed.bookTitle || (sourceName ? sourceName.replace(/\.json$/i, "") : "Mapa Importado");
    bookTitleInput.value = state.bookTitle;
    state.characters = [];
    state.relations = [];
    state.nextId = 1;
    state.selectedCharId = null;
    state.selectedRelId = null;
    state.connectFromId = null;

    const idByNormName = new Map();
    for (const c of parsed.characters) {
      if (!c || !c.name) continue;
      const cleanName = String(c.name).trim();
      if (!cleanName) continue;
      const norm = cleanName.toLowerCase();
      if (idByNormName.has(norm)) continue;
      const id = state.nextId++;
      const rawColor = c.customColorHex ? String(c.customColorHex).trim() : null;
      const ch = {
        id,
        name: cleanName,
        alias: c.alias ? String(c.alias).trim() : "",
        description: c.description ? String(c.description) : "",
        role: DEFAULT_ROLES.some((r) => r.key === c.role) ? c.role : "SUPPORTING",
        customGroup: c.customGroup ? String(c.customGroup).trim() : null,
        customColorHex: rawColor && /^#[0-9a-fA-F]{6}$/.test(rawColor) ? rawColor : null,
        posX: safeCoord(c.posX),
        posY: safeCoord(c.posY),
        createdAt: c.createdAt || now,
        updatedAt: c.updatedAt || now,
      };
      state.characters.push(ch);
      idByNormName.set(norm, id);
    }

    const rels = Array.isArray(parsed.relations) ? parsed.relations : [];
    for (const r of rels) {
      const fromId = idByNormName.get(String(r.fromName || "").trim().toLowerCase());
      const toId = idByNormName.get(String(r.toName || "").trim().toLowerCase());
      if (!fromId || !toId || fromId === toId) continue;
      state.relations.push({
        id: state.nextId++,
        fromId,
        toId,
        label: String(r.label || relTypeInfo(r.relationType).label).trim(),
        relationType: RELATION_TYPES.some((t) => t.key === r.relationType) ? r.relationType : "NEUTRAL",
        isDirected: Boolean(r.isDirected),
        createdAt: r.createdAt || now,
      });
    }

    persistLocal(false);
    renderDriveUi();
    fitViewport();
    renderAll();
    showToast(`Importado: ${state.characters.length} personagens e ${state.relations.length} relações.`);
  }

  // Native callbacks from Python GTK4 host
  window.onNativeJsonLoaded = (rawJson, fileName) => importAndroidJson(rawJson, fileName, true);
  window.onNativeToast = (msg, isErr) => showToast(msg, isErr);
  window.onNativeDriveResponse = (kind, data) => handleDriveResponse(kind, data);

  // ---------------- Google Drive Sync Controller ----------------
  function applyDriveStatus(st) {
    if (!st) return;
    state.driveHasSecret = Boolean(st.hasClientSecret);
    state.driveConnected = Boolean(st.connected);
    state.driveEmail = st.email || null;
    if (st.lastSyncAt) state.driveLastSyncAt = st.lastSyncAt;
    renderDriveUi();
  }

  function renderDriveUi() {
    btnDrive.classList.toggle("connected", state.driveConnected);
    btnDrive.classList.toggle("syncing", state.driveSyncing);
    if (state.driveSyncing) {
      driveBtnLabel.textContent = "Sincronizando...";
    } else if (state.driveConnected) {
      driveBtnLabel.textContent = "Drive · Ativo";
    } else {
      driveBtnLabel.textContent = "Google Drive";
    }

    driveDisconnectedView.classList.toggle("hidden", state.driveConnected);
    driveConnectedView.classList.toggle("hidden", !state.driveConnected);

    if (state.driveHasSecret) {
      secretStatusText.innerHTML = `<strong style="color:var(--teal)">✓ client_secret.json configurado!</strong> Você já pode entrar com sua conta Google.`;
    } else {
      secretStatusText.innerHTML = `Selecione o <code>client_secret.json</code> (Desktop app) do mesmo projeto Google Cloud do Estante Android.`;
    }

    if (state.driveConnected) {
      driveEmailLabel.textContent = state.driveEmail || "Google Drive conectado";
      if (state.driveLastSyncAt) {
        const dt = new Date(state.driveLastSyncAt);
        driveLastSyncLabel.textContent = `Última sincronização: ${dt.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}`;
      } else {
        driveLastSyncLabel.textContent = "Conectado · pronto para sincronizar";
      }
    }

    // Book picker dropdown in top bar
    if (state.driveConnected && state.driveBooks.length > 0) {
      driveBookSelect.classList.remove("hidden");
      bookTitleInput.classList.add("hidden");
      driveBookSelect.innerHTML = "";
      for (const b of state.driveBooks) {
        const count = (b.characters || []).length;
        const label = count > 0 ? `${b.title} (${count})` : b.title;
        const opt = new Option(label, b.key, false, b.key === state.activeDriveBookKey);
        driveBookSelect.add(opt);
      }
    } else {
      driveBookSelect.classList.add("hidden");
      bookTitleInput.classList.remove("hidden");
    }
  }

  function loadDriveBookIntoCanvas(bookObj, silent = false) {
    if (!bookObj) return;
    suppressAutoSync = true;
    state.activeDriveBookKey = bookObj.key;
    const fakeJson = JSON.stringify({
      bookTitle: bookObj.title,
      characters: bookObj.characters || [],
      relations: bookObj.relations || [],
    });
    importAndroidJson(fakeJson, bookObj.title);
    suppressAutoSync = false;
    persistLocal(false);
    renderDriveUi();
    if (!silent) {
      showToast(`Livro carregado do Drive: ${bookObj.title}`);
    }
  }

  function handleDriveResponse(kind, res) {
    state.driveSyncing = false;
    if (kind === "status") {
      applyDriveStatus(res);
      if (state.driveConnected && state.driveBooks.length === 0) {
        driveFetchBooks(true);
      }
      return;
    }
    if (res && res.status) applyDriveStatus(res.status);

    if (kind === "pick_secret") {
      if (res && !res.cancelled) showToast(res.message, !res.ok);
    } else if (kind === "sign_in") {
      showToast(res.message || (res.ok ? "Conectado!" : "Falha no login"), !res.ok);
      if (res.ok) {
        driveFetchBooks(false);
      }
    } else if (kind === "sign_out") {
      state.driveBooks = [];
      state.activeDriveBookKey = null;
      renderDriveUi();
      showToast("Desconectado do Google Drive.");
    } else if (kind === "fetch_books") {
      if (!res.ok) {
        showToast(res.message || "Erro ao buscar livros do Drive.", true);
        return;
      }
      state.driveBooks = (res.books || []).sort((a, b) => {
        const ca = (a.characters || []).length;
        const cb = (b.characters || []).length;
        if ((ca > 0) !== (cb > 0)) return cb - ca;
        return (b.updatedAt || 0) - (a.updatedAt || 0);
      });
      renderDriveUi();
      if (state.driveBooks.length === 0) {
        showToast(res.message || "Nenhum livro encontrado no backup do Drive.", true);
        return;
      }
      if (!hasExplicitLocalFile) {
        const match =
          state.driveBooks.find((b) => b.key === state.activeDriveBookKey) ||
          state.driveBooks.find((b) => b.title.toLowerCase() === state.bookTitle.trim().toLowerCase()) ||
          state.driveBooks[0];
        loadDriveBookIntoCanvas(match, true);
      }
      showToast(`Drive sincronizado: ${state.driveBooks.length} livros disponíveis.`);
    } else if (kind === "sync_book") {
      if (res.ok) {
        // Update local cache of the specific book that was synced (safe against fast book switches)
        const targetKey = res.syncedBookKey || state.activeDriveBookKey;
        const idx = state.driveBooks.findIndex((b) => b.key === targetKey);
        if (idx >= 0 && targetKey === state.activeDriveBookKey) {
          const payload = buildAndroidExchangePayload();
          state.driveBooks[idx].characters = payload.characters;
          state.driveBooks[idx].relations = payload.relations;
          renderDriveUi();
        }
        showToast(res.message || "Sincronizado com o Drive!");
      } else {
        showToast(res.message || "Erro ao sincronizar com Drive.", true);
      }
    }
  }

  async function driveFetchStatus() {
    if (hasGtkBridge()) {
      postGtk({ action: "drive_status" });
    } else if (hasPyWebViewBridge()) {
      try {
        handleDriveResponse("status", await window.pywebview.api.drive_status());
      } catch (_) {}
    } else if (isLocalHttpMode()) {
      try {
        const resp = await fetch("/api/drive/status");
        handleDriveResponse("status", await resp.json());
      } catch (_) {}
    }
  }

  async function driveFetchBooks(silent = false) {
    if (!state.driveConnected) return;
    state.driveSyncing = true;
    renderDriveUi();
    if (hasGtkBridge()) {
      postGtk({ action: "drive_fetch_books" });
    } else if (hasPyWebViewBridge()) {
      try {
        handleDriveResponse("fetch_books", await window.pywebview.api.drive_fetch_books());
      } catch (err) {
        state.driveSyncing = false;
        renderDriveUi();
        if (!silent) showToast("Erro ao consultar Google Drive.", true);
      }
    } else if (isLocalHttpMode()) {
      try {
        const resp = await fetch("/api/drive/books");
        handleDriveResponse("fetch_books", await resp.json());
      } catch (err) {
        state.driveSyncing = false;
        renderDriveUi();
        if (!silent) showToast("Erro ao consultar Drive local.", true);
      }
    }
  }

  async function driveSyncCurrentBook() {
    if (!state.driveConnected || !state.activeDriveBookKey) return;
    const bookKeyToSync = state.activeDriveBookKey;
    const payload = buildAndroidExchangePayload();
    state.driveSyncing = true;
    renderDriveUi();
    if (hasGtkBridge()) {
      postGtk({
        action: "drive_sync_book",
        bookKey: bookKeyToSync,
        bookTitle: payload.bookTitle,
        characters: payload.characters,
        relations: payload.relations,
      });
    } else if (hasPyWebViewBridge()) {
      try {
        const res = await window.pywebview.api.drive_sync_book(
          bookKeyToSync,
          payload.bookTitle,
          payload.characters,
          payload.relations
        );
        handleDriveResponse("sync_book", Object.assign({ syncedBookKey: bookKeyToSync }, res));
      } catch (err) {
        state.driveSyncing = false;
        renderDriveUi();
        showToast("Erro ao sincronizar com Google Drive.", true);
      }
    } else if (isLocalHttpMode()) {
      try {
        const resp = await fetch("/api/drive/sync", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            bookKey: bookKeyToSync,
            bookTitle: payload.bookTitle,
            characters: payload.characters,
            relations: payload.relations,
          }),
        });
        handleDriveResponse("sync_book", await resp.json());
      } catch (_) {
        state.driveSyncing = false;
        renderDriveUi();
        showToast("Erro ao enviar alterações para o Drive.", true);
      }
    }
  }

  function scheduleDriveAutoSync() {
    if (!state.driveConnected || !state.driveAutoSync || !state.activeDriveBookKey) return;
    clearTimeout(driveSyncTimer);
    driveSyncTimer = setTimeout(() => {
      driveSyncCurrentBook();
    }, 3000);
  }

  // Physics (exact port of CharacterGraphPhysics.kt)
  function resolveCollisionsInPlace(px, py, pinnedIndex, passes) {
    const n = px.length;
    if (n < 2) return;
    for (let pass = 0; pass < passes; pass++) {
      let anyMoved = false;
      for (let i = 0; i < n; i++) {
        for (let j = i + 1; j < n; j++) {
          let dx = px[j] - px[i];
          let dy = py[j] - py[i];
          if (Math.abs(dx) < 0.001 && Math.abs(dy) < 0.001) {
            dx = 1;
            dy = 0.5;
          }
          const overlapX = MIN_SEP_X - Math.abs(dx);
          const overlapY = MIN_SEP_Y - Math.abs(dy);
          if (overlapX > 0 && overlapY > 0) {
            anyMoved = true;
            let pushX = 0;
            let pushY = 0;
            if (overlapX < overlapY) {
              pushX = (dx >= 0 ? 1 : -1) * (overlapX + 1.5);
            } else {
              pushY = (dy >= 0 ? 1 : -1) * (overlapY + 1.5);
            }
            if (i === pinnedIndex) {
              px[j] += pushX;
              py[j] += pushY;
            } else if (j === pinnedIndex) {
              px[i] -= pushX;
              py[i] -= pushY;
            } else {
              px[i] -= pushX * 0.5;
              py[i] -= pushY * 0.5;
              px[j] += pushX * 0.5;
              py[j] += pushY * 0.5;
            }
          }
        }
      }
      if (!anyMoved) return;
    }
  }

  function applyDragRepulsion(draggedId, targetX, targetY) {
    const n = state.characters.length;
    const px = new Float64Array(n);
    const py = new Float64Array(n);
    let pinnedIdx = -1;
    for (let i = 0; i < n; i++) {
      const ch = state.characters[i];
      if (ch.id === draggedId) {
        pinnedIdx = i;
        px[i] = targetX;
        py[i] = targetY;
      } else {
        px[i] = ch.posX;
        py[i] = ch.posY;
      }
    }
    resolveCollisionsInPlace(px, py, pinnedIdx, 6);
    const now = Date.now();
    for (let i = 0; i < n; i++) {
      const moved = Math.abs(state.characters[i].posX - px[i]) > 0.05 ||
        Math.abs(state.characters[i].posY - py[i]) > 0.05;
      state.characters[i].posX = safeCoord(px[i]);
      state.characters[i].posY = safeCoord(py[i]);
      if (moved) state.characters[i].updatedAt = now;
    }
  }

  function autoLayoutForceDirected() {
    const n = state.characters.length;
    if (n === 0) return;
    if (n === 1) {
      state.characters[0].posX = 0;
      state.characters[0].posY = 0;
      fitViewport();
      persistLocal();
      renderAll();
      return;
    }

    const ordered = [...state.characters].sort((a, b) => {
      const oa = roleInfo(a.role).order;
      const ob = roleInfo(b.role).order;
      if (oa !== ob) return oa - ob;
      return a.name.toLowerCase().localeCompare(b.name.toLowerCase());
    });

    const idxById = new Map(ordered.map((c, i) => [c.id, i]));
    const px = new Float64Array(n);
    const py = new Float64Array(n);

    for (let i = 0; i < n; i++) {
      if (i === 0 && n >= 4 && ordered[0].role === "PROTAGONIST") {
        px[i] = 0;
        py[i] = 0;
      } else {
        const ring = Math.floor(i / 6) + 1;
        const angle = (2 * Math.PI * i) / Math.max(1, Math.min(n, 7)) - Math.PI / 2 + ring * 0.45;
        const radius = ring * 165;
        px[i] = radius * Math.cos(angle);
        py[i] = radius * Math.sin(angle);
      }
    }

    const edges = [];
    for (const r of state.relations) {
      const u = idxById.get(r.fromId);
      const v = idxById.get(r.toId);
      if (u !== undefined && v !== undefined && u !== v) edges.push([u, v]);
    }

    const fx = new Float64Array(n);
    const fy = new Float64Array(n);
    const iterations = 140;
    const kRepel = 68 * 68;

    for (let iter = 0; iter < iterations; iter++) {
      fx.fill(0);
      fy.fill(0);

      for (let i = 0; i < n; i++) {
        for (let j = i + 1; j < n; j++) {
          let dx = px[j] - px[i];
          let dy = py[j] - py[i];
          if (Math.abs(dx) < 0.01 && Math.abs(dy) < 0.01) {
            dx = ((i - j) % 3 + 1) * 1.5;
            dy = ((j % 2) * 2 - 1) * 1.5;
          }
          const dist = Math.max(1, Math.hypot(dx, dy));
          const ux = dx / dist;
          const uy = dy / dist;
          const repelMag = Math.min(280, kRepel / dist);
          let rfx = ux * repelMag;
          let rfy = uy * repelMag;

          const overlapX = MIN_SEP_X - Math.abs(dx);
          const overlapY = MIN_SEP_Y - Math.abs(dy);
          if (overlapX > 0 && overlapY > 0) {
            if (overlapX < overlapY) {
              rfx += (dx >= 0 ? 1 : -1) * overlapX * 1.8;
            } else {
              rfy += (dy >= 0 ? 1 : -1) * overlapY * 1.8;
            }
          }
          fx[i] -= rfx;
          fy[i] -= rfy;
          fx[j] += rfx;
          fy[j] += rfy;
        }
      }

      for (const [u, v] of edges) {
        const dx = px[v] - px[u];
        const dy = py[v] - py[u];
        const dist = Math.max(1, Math.hypot(dx, dy));
        const springForce = (dist - IDEAL_EDGE_LENGTH) * 0.65;
        const sfx = (dx / dist) * springForce;
        const sfy = (dy / dist) * springForce;
        fx[u] += sfx;
        fy[u] += sfy;
        fx[v] -= sfx;
        fy[v] -= sfy;
      }

      for (let i = 0; i < n; i++) {
        fx[i] -= px[i] * 0.18;
        fy[i] -= py[i] * 0.14;
      }

      const progress = iter / iterations;
      const maxStep = (1 - progress * 0.85) * 32;
      for (let i = 0; i < n; i++) {
        const mag = Math.hypot(fx[i], fy[i]);
        if (mag > 0.001) {
          const step = Math.min(mag * 0.14, maxStep);
          px[i] += (fx[i] / mag) * step;
          py[i] += (fy[i] / mag) * step;
        }
      }
    }

    resolveCollisionsInPlace(px, py, -1, 24);

    let minX = Infinity, maxX = -Infinity, minY = Infinity, maxY = -Infinity;
    for (let i = 0; i < n; i++) {
      if (px[i] < minX) minX = px[i];
      if (px[i] > maxX) maxX = px[i];
      if (py[i] < minY) minY = py[i];
      if (py[i] > maxY) maxY = py[i];
    }
    const cx = (minX + maxX) / 2;
    const cy = (minY + maxY) / 2;

    const now = Date.now();
    for (let i = 0; i < n; i++) {
      ordered[i].posX = safeCoord(px[i] - cx);
      ordered[i].posY = safeCoord(py[i] - cy);
      ordered[i].updatedAt = now;
    }

    fitViewport();
    persistLocal();
    renderAll();
    showToast("Mapa reorganizado com física de repulsão.");
  }

  function computeSpawnPosition() {
    if (state.characters.length === 0) return { x: 0, y: 0 };
    const count = state.characters.length;
    const ring = Math.floor((count - 1) / 6) + 1;
    const posInRing = (count - 1) % 6;
    const angle = (2 * Math.PI * posInRing) / 6 - Math.PI / 2 + ring * 0.35;
    const radius = ring * 185;
    let x = radius * Math.cos(angle);
    let y = radius * Math.sin(angle);

    for (let step = 0; step < 16; step++) {
      let collided = false;
      for (const ch of state.characters) {
        const dx = x - ch.posX;
        const dy = y - ch.posY;
        const ox = MIN_SEP_X - Math.abs(dx);
        const oy = MIN_SEP_Y - Math.abs(dy);
        if (ox > 0 && oy > 0) {
          collided = true;
          if (ox < oy) x += (dx >= 0 ? 1 : -1) * (ox + 8);
          else y += (dy >= 0 ? 1 : -1) * (oy + 8);
        }
      }
      if (!collided) break;
    }
    return { x, y };
  }

  // Coordinate transforms
  function worldToScreen(wx, wy) {
    const rect = stage.getBoundingClientRect();
    return {
      x: rect.width / 2 + wx * state.scale + state.panX,
      y: rect.height / 2 + wy * state.scale + state.panY,
    };
  }

  function screenToWorld(sx, sy) {
    const rect = stage.getBoundingClientRect();
    return {
      x: (sx - rect.width / 2 - state.panX) / state.scale,
      y: (sy - rect.height / 2 - state.panY) / state.scale,
    };
  }

  function fitViewport() {
    if (state.characters.length === 0) {
      state.scale = 1;
      state.panX = 0;
      state.panY = 0;
      updateZoomHud();
      return;
    }
    const rect = stage.getBoundingClientRect();
    const minX = Math.min(...state.characters.map((c) => c.posX)) - 95;
    const maxX = Math.max(...state.characters.map((c) => c.posX)) + 95;
    const minY = Math.min(...state.characters.map((c) => c.posY)) - 55;
    const maxY = Math.max(...state.characters.map((c) => c.posY)) + 55;
    const spanW = Math.max(240, maxX - minX);
    const spanH = Math.max(160, maxY - minY);
    const availW = Math.max(240, rect.width - 64);
    const availH = Math.max(200, rect.height - 64);
    const fitScale = Math.max(0.35, Math.min(1.25, Math.min(availW / spanW, availH / spanH)));
    const cx = (minX + maxX) / 2;
    const cy = (minY + maxY) / 2;
    state.scale = fitScale;
    state.panX = -cx * fitScale;
    state.panY = -cy * fitScale;
    updateZoomHud();
  }

  function updateZoomHud() {
    zoomLabelEl.textContent = `${Math.round(state.scale * 100)}%`;
  }

  // Hit-testing
  function findNodeAt(sx, sy) {
    for (let i = state.characters.length - 1; i >= 0; i--) {
      const ch = state.characters[i];
      const p = worldToScreen(ch.posX, ch.posY);
      const hw = (NODE_W * state.scale) / 2;
      const hh = (NODE_H * state.scale) / 2;
      if (sx >= p.x - hw && sx <= p.x + hw && sy >= p.y - hh && sy <= p.y + hh) {
        return ch;
      }
    }
    return null;
  }

  function findRelationAt(sx, sy) {
    const byId = new Map(state.characters.map((c) => [c.id, c]));
    for (let i = state.relations.length - 1; i >= 0; i--) {
      const rel = state.relations[i];
      const a = byId.get(rel.fromId);
      const b = byId.get(rel.toId);
      if (!a || !b) continue;
      const p1 = worldToScreen(a.posX, a.posY);
      const p2 = worldToScreen(b.posX, b.posY);
      const mx = (p1.x + p2.x) / 2;
      const my = (p1.y + p2.y) / 2;
      const pw = Math.max(54, rel.label.length * 6.5 + 18) * state.scale;
      const ph = 22 * state.scale;
      if (sx >= mx - pw / 2 && sx <= mx + pw / 2 && sy >= my - ph / 2 && sy <= my + ph / 2) {
        return rel;
      }
    }
    return null;
  }

  // Canvas rendering
  function drawRoundedRect(c, x, y, w, h, r) {
    c.beginPath();
    c.moveTo(x + r, y);
    c.arcTo(x + w, y, x + w, y + h, r);
    c.arcTo(x + w, y + h, x, y + h, r);
    c.arcTo(x, y + h, x, y, r);
    c.arcTo(x, y, x + w, y, r);
    c.closePath();
  }

  function renderCanvas(targetCtx = ctx, width = null, height = null, customTransform = null) {
    const rect = stage.getBoundingClientRect();
    const w = width ?? rect.width;
    const h = height ?? rect.height;

    if (targetCtx === ctx) {
      const dpr = window.devicePixelRatio || 1;
      if (canvas.width !== Math.round(w * dpr) || canvas.height !== Math.round(h * dpr)) {
        canvas.width = Math.round(w * dpr);
        canvas.height = Math.round(h * dpr);
      }
      targetCtx.setTransform(dpr, 0, 0, dpr, 0, 0);
    }

    const bg = cssVar("--bg");
    const cardBg = cssVar("--card");
    const borderCol = cssVar("--border");
    const textCol = cssVar("--text");
    const mutedCol = cssVar("--muted");
    const dotCol = cssVar("--dot");

    targetCtx.fillStyle = bg;
    targetCtx.fillRect(0, 0, w, h);

    const sc = customTransform ? customTransform.scale : state.scale;
    const pxOff = customTransform ? customTransform.panX : state.panX;
    const pyOff = customTransform ? customTransform.panY : state.panY;

    const toScreen = (wx, wy) => ({
      x: w / 2 + wx * sc + pxOff,
      y: h / 2 + wy * sc + pyOff,
    });

    // Dot grid
    const step = Math.max(20, 36 * sc);
    const startX = ((pxOff % step) + step) % step;
    const startY = ((pyOff % step) + step) % step;
    targetCtx.fillStyle = dotCol;
    for (let gx = startX; gx < w; gx += step) {
      for (let gy = startY; gy < h; gy += step) {
        targetCtx.beginPath();
        targetCtx.arc(gx, gy, 1.4, 0, Math.PI * 2);
        targetCtx.fill();
      }
    }

    const byId = new Map(state.characters.map((c) => [c.id, c]));

    // 1. Relation edges
    for (const rel of state.relations) {
      const fromCh = byId.get(rel.fromId);
      const toCh = byId.get(rel.toId);
      if (!fromCh || !toCh) continue;
      const p1 = toScreen(fromCh.posX, fromCh.posY);
      const p2 = toScreen(toCh.posX, toCh.posY);

      const isRelSelected = state.selectedRelId === rel.id;
      const isHighlighted =
        isRelSelected ||
        (state.selectedCharId === null && state.selectedRelId === null) ||
        state.selectedCharId === rel.fromId ||
        state.selectedCharId === rel.toId;

      const lineColor = relTypeInfo(rel.relationType).color;
      targetCtx.save();
      targetCtx.globalAlpha = isHighlighted ? 0.9 : 0.22;
      targetCtx.strokeStyle = lineColor;
      targetCtx.lineWidth = isRelSelected ? 3.5 : (isHighlighted ? 2.4 : 1.5);
      targetCtx.lineCap = "round";
      targetCtx.beginPath();
      targetCtx.moveTo(p1.x, p1.y);
      targetCtx.lineTo(p2.x, p2.y);
      targetCtx.stroke();

      if (rel.isDirected) {
        const angle = Math.atan2(p2.y - p1.y, p2.x - p1.x);
        const arrowDist = 42 * sc;
        const tipX = p2.x - arrowDist * Math.cos(angle);
        const tipY = p2.y - arrowDist * Math.sin(angle);
        const sz = Math.max(7, Math.min(16, 10 * sc));
        targetCtx.fillStyle = lineColor;
        targetCtx.beginPath();
        targetCtx.moveTo(tipX, tipY);
        targetCtx.lineTo(tipX - sz * Math.cos(angle - 0.5), tipY - sz * Math.sin(angle - 0.5));
        targetCtx.lineTo(tipX - sz * Math.cos(angle + 0.5), tipY - sz * Math.sin(angle + 0.5));
        targetCtx.closePath();
        targetCtx.fill();
      }
      targetCtx.restore();
    }

    // 2. Relation midpoint pills
    for (const rel of state.relations) {
      const fromCh = byId.get(rel.fromId);
      const toCh = byId.get(rel.toId);
      if (!fromCh || !toCh) continue;
      const p1 = toScreen(fromCh.posX, fromCh.posY);
      const p2 = toScreen(toCh.posX, toCh.posY);
      const mx = (p1.x + p2.x) / 2;
      const my = (p1.y + p2.y) / 2;

      const isRelSelected = state.selectedRelId === rel.id;
      const isHighlighted =
        isRelSelected ||
        (state.selectedCharId === null && state.selectedRelId === null) ||
        state.selectedCharId === rel.fromId ||
        state.selectedCharId === rel.toId;

      const lineColor = relTypeInfo(rel.relationType).color;
      targetCtx.save();
      targetCtx.globalAlpha = isHighlighted ? 0.96 : 0.45;
      const fontSize = Math.max(8, 10.5 * sc);
      targetCtx.font = `600 ${fontSize}px Inter, system-ui, sans-serif`;
      const label = rel.label.length > 22 ? rel.label.slice(0, 21) + "…" : rel.label;
      const tw = targetCtx.measureText(label).width;
      const padX = 8 * sc;
      const ph = 20 * sc;
      const pw = tw + padX * 2;

      drawRoundedRect(targetCtx, mx - pw / 2, my - ph / 2, pw, ph, ph / 2);
      targetCtx.fillStyle = cardBg;
      targetCtx.fill();
      targetCtx.lineWidth = isRelSelected ? 1.8 : 1;
      targetCtx.strokeStyle = isHighlighted ? lineColor : borderCol;
      targetCtx.stroke();

      targetCtx.fillStyle = isHighlighted ? textCol : mutedCol;
      targetCtx.textAlign = "center";
      targetCtx.textBaseline = "middle";
      targetCtx.fillText(label, mx, my + 0.5);
      targetCtx.restore();
    }

    // 3. Character nodes
    for (const ch of state.characters) {
      const p = toScreen(ch.posX, ch.posY);
      const nw = NODE_W * sc;
      const nh = NODE_H * sc;
      const x = p.x - nw / 2;
      const y = p.y - nh / 2;
      const accent = charColor(ch);
      const isSelected = state.selectedCharId === ch.id || state.connectFromId === ch.id;

      targetCtx.save();
      if (isSelected) {
        targetCtx.shadowColor = accent;
        targetCtx.shadowBlur = 14;
      }
      drawRoundedRect(targetCtx, x, y, nw, nh, 12 * sc);
      targetCtx.fillStyle = cardBg;
      targetCtx.fill();
      targetCtx.shadowBlur = 0;
      targetCtx.lineWidth = isSelected ? 2.2 : 1.25;
      targetCtx.strokeStyle = isSelected ? accent : accent + "99";
      targetCtx.stroke();

      // Clip text inside node
      targetCtx.beginPath();
      drawRoundedRect(targetCtx, x + 2, y + 2, nw - 4, nh - 4, 10 * sc);
      targetCtx.clip();

      // Colored dot
      const dotR = 3.8 * sc;
      const dotX = x + 12 * sc;
      const hasAlias = Boolean(ch.alias && ch.alias.trim());
      const nameY = hasAlias ? y + nh * 0.37 : y + nh * 0.5;

      targetCtx.fillStyle = accent;
      targetCtx.beginPath();
      targetCtx.arc(dotX, nameY, dotR, 0, Math.PI * 2);
      targetCtx.fill();

      // Name
      targetCtx.fillStyle = textCol;
      targetCtx.font = `700 ${Math.max(8, 12 * sc)}px Inter, system-ui, sans-serif`;
      targetCtx.textAlign = "left";
      targetCtx.textBaseline = "middle";
      targetCtx.fillText(ch.name, dotX + 8 * sc, nameY);

      // Alias
      if (hasAlias) {
        targetCtx.fillStyle = mutedCol;
        targetCtx.font = `500 ${Math.max(7, 10 * sc)}px Inter, system-ui, sans-serif`;
        targetCtx.fillText(ch.alias, x + 10 * sc, y + nh * 0.70);
      }

      targetCtx.restore();
    }
  }

  // UI rendering
  function renderSidebar() {
    charCountEl.textContent = String(state.characters.length);
    relCountEl.textContent = String(state.relations.length);
    document.getElementById("tabChars").classList.toggle("active", state.sidebarTab === "chars");
    document.getElementById("tabRels").classList.toggle("active", state.sidebarTab === "rels");

    const q = state.searchQuery.trim().toLowerCase();
    sidebarList.innerHTML = "";

    if (state.sidebarTab === "chars") {
      const list = state.characters
        .filter((c) => {
          if (!q) return true;
          return (
            c.name.toLowerCase().includes(q) ||
            (c.alias || "").toLowerCase().includes(q) ||
            (c.description || "").toLowerCase().includes(q) ||
            charRoleLabel(c).toLowerCase().includes(q)
          );
        })
        .sort((a, b) => a.name.localeCompare(b.name));

      if (list.length === 0) {
        sidebarList.innerHTML = `<p class="muted" style="padding:12px;font-size:12px">Nenhum personagem encontrado.</p>`;
        return;
      }

      for (const ch of list) {
        const el = document.createElement("div");
        el.className = "list-item" + (state.selectedCharId === ch.id ? " selected" : "");
        const col = charColor(ch);
        el.innerHTML = `
          <div class="list-item-top">
            <span class="list-item-name">
              <span class="dot" style="background:${col}"></span>
              <span>${escapeHtml(ch.name)}</span>
            </span>
            <span class="role-pill" style="background:${col}28;color:${col}">${escapeHtml(charRoleLabel(ch))}</span>
          </div>
          ${ch.alias ? `<div class="list-item-sub">${escapeHtml(ch.alias)}</div>` : ""}
        `;
        el.addEventListener("click", () => {
          state.selectedCharId = ch.id;
          state.selectedRelId = null;
          // Gently center on node
          state.panX = -ch.posX * state.scale;
          state.panY = -ch.posY * state.scale;
          renderAll();
        });
        sidebarList.appendChild(el);
      }
    } else {
      const byId = new Map(state.characters.map((c) => [c.id, c]));
      const list = state.relations.filter((r) => {
        if (!q) return true;
        const a = byId.get(r.fromId)?.name || "";
        const b = byId.get(r.toId)?.name || "";
        return (
          r.label.toLowerCase().includes(q) ||
          a.toLowerCase().includes(q) ||
          b.toLowerCase().includes(q)
        );
      });

      if (list.length === 0) {
        sidebarList.innerHTML = `<p class="muted" style="padding:12px;font-size:12px">Nenhuma relação encontrada.</p>`;
        return;
      }

      for (const rel of list) {
        const a = byId.get(rel.fromId);
        const b = byId.get(rel.toId);
        if (!a || !b) continue;
        const col = relTypeInfo(rel.relationType).color;
        const arrow = rel.isDirected ? "→" : "—";
        const el = document.createElement("div");
        el.className = "list-item" + (state.selectedRelId === rel.id ? " selected" : "");
        el.innerHTML = `
          <div class="list-item-top">
            <span class="list-item-name">
              <span class="dot" style="background:${col}"></span>
              <span>${escapeHtml(rel.label)}</span>
            </span>
          </div>
          <div class="list-item-sub">${escapeHtml(a.name)} ${arrow} ${escapeHtml(b.name)}</div>
        `;
        el.addEventListener("click", () => {
          state.selectedRelId = rel.id;
          state.selectedCharId = null;
          renderAll();
        });
        sidebarList.appendChild(el);
      }
    }
  }

  function renderInspector() {
    const ch = state.characters.find((c) => c.id === state.selectedCharId);
    const rel = state.relations.find((r) => r.id === state.selectedRelId);

    inspectorEmpty.classList.toggle("hidden", Boolean(ch || rel));
    charInspector.classList.toggle("hidden", !ch);
    relInspector.classList.toggle("hidden", !rel);

    if (ch) {
      if (document.activeElement !== edCharName) edCharName.value = ch.name;
      if (document.activeElement !== edCharAlias) edCharAlias.value = ch.alias || "";
      if (document.activeElement !== edCharDesc) edCharDesc.value = ch.description || "";

      // Default role chips
      defaultRoleChips.innerHTML = "";
      for (const role of DEFAULT_ROLES) {
        const isSel = !ch.customGroup && ch.role === role.key;
        const btn = document.createElement("button");
        btn.className = "chip" + (isSel ? " selected" : "");
        if (isSel) {
          btn.style.background = role.color + "33";
          btn.style.borderColor = role.color;
        }
        btn.innerHTML = `<span class="dot" style="background:${role.color}"></span>${role.label}`;
        btn.addEventListener("click", () => {
          ch.role = role.key;
          ch.customGroup = null;
          ch.customColorHex = null;
          ch.updatedAt = Date.now();
          persistLocal();
          renderAll();
        });
        defaultRoleChips.appendChild(btn);
      }

      // Custom groups for this book
      customGroupChips.innerHTML = "";
      for (const grp of getBookCustomGroups()) {
        const isSel = ch.customGroup && ch.customGroup.toLowerCase() === grp.name.toLowerCase();
        const btn = document.createElement("button");
        btn.className = "chip" + (isSel ? " selected" : "");
        if (isSel) {
          btn.style.background = grp.color + "33";
          btn.style.borderColor = grp.color;
        }
        btn.innerHTML = `<span class="dot" style="background:${grp.color}"></span>${escapeHtml(grp.name)}`;
        btn.addEventListener("click", () => {
          ch.customGroup = grp.name;
          ch.customColorHex = grp.color;
          ch.updatedAt = Date.now();
          persistLocal();
          renderAll();
        });
        customGroupChips.appendChild(btn);
      }

      const addGrpBtn = document.createElement("button");
      addGrpBtn.className = "chip chip-add";
      addGrpBtn.textContent = "+ Novo grupo";
      addGrpBtn.addEventListener("click", () => {
        newGroupBox.classList.toggle("hidden");
        if (!newGroupBox.classList.contains("hidden")) {
          renderSwatches();
          newGroupNameInput.focus();
        }
      });
      customGroupChips.appendChild(addGrpBtn);

      // Character's relations
      const byId = new Map(state.characters.map((c) => [c.id, c]));
      const myRels = state.relations.filter((r) => r.fromId === ch.id || r.toId === ch.id);
      charRelationsList.innerHTML = "";
      if (myRels.length === 0) {
        charRelationsList.innerHTML = `<span class="muted" style="font-size:11.5px">Sem conexões ainda.</span>`;
      } else {
        for (const r of myRels) {
          const isFrom = r.fromId === ch.id;
          const other = byId.get(isFrom ? r.toId : r.fromId);
          if (!other) continue;
          const arrow = !r.isDirected ? "—" : (isFrom ? "→" : "←");
          const col = relTypeInfo(r.relationType).color;
          const pill = document.createElement("div");
          pill.className = "mini-rel-pill";
          pill.style.borderColor = col + "88";
          pill.innerHTML = `<span><strong style="color:${col}">${arrow}</strong> ${escapeHtml(r.label)} · ${escapeHtml(other.name)}</span>`;
          pill.addEventListener("click", () => {
            state.selectedRelId = r.id;
            state.selectedCharId = null;
            renderAll();
          });
          charRelationsList.appendChild(pill);
        }
      }
    }

    if (rel) {
      edRelFrom.innerHTML = "";
      edRelTo.innerHTML = "";
      for (const c of state.characters) {
        const o1 = new Option(c.name, String(c.id), false, c.id === rel.fromId);
        const o2 = new Option(c.name, String(c.id), false, c.id === rel.toId);
        edRelFrom.add(o1);
        edRelTo.add(o2);
      }
      if (document.activeElement !== edRelLabel) edRelLabel.value = rel.label;
      edRelDirected.checked = Boolean(rel.isDirected);
      const col = relTypeInfo(rel.relationType).color;
      relArrowPreview.textContent = rel.isDirected ? "→" : "—";
      relArrowPreview.style.color = col;

      relTypeChips.innerHTML = "";
      for (const rt of RELATION_TYPES) {
        const isSel = rel.relationType === rt.key;
        const btn = document.createElement("button");
        btn.className = "chip" + (isSel ? " selected" : "");
        if (isSel) {
          btn.style.background = rt.color + "33";
          btn.style.borderColor = rt.color;
        }
        btn.innerHTML = `<span class="dot" style="background:${rt.color}"></span>${rt.label}`;
        btn.addEventListener("click", () => {
          rel.relationType = rt.key;
          persistLocal();
          renderAll();
        });
        relTypeChips.appendChild(btn);
      }
    }
  }

  function renderSwatches() {
    newGroupPalette.innerHTML = "";
    for (const hex of CUSTOM_PALETTE) {
      const s = document.createElement("div");
      s.className = "swatch" + (state.newGroupColor === hex ? " selected" : "");
      s.style.background = hex;
      s.addEventListener("click", () => {
        state.newGroupColor = hex;
        renderSwatches();
      });
      newGroupPalette.appendChild(s);
    }
  }

  function renderConnectBanner() {
    const src = state.characters.find((c) => c.id === state.connectFromId);
    connectBanner.classList.toggle("hidden", !src);
    stage.classList.toggle("connect-mode", Boolean(src));
    if (src) connectFromName.textContent = src.name;
  }

  function renderAll() {
    renderSidebar();
    renderInspector();
    renderConnectBanner();
    renderCanvas();
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  // Actions
  function addCharacterAt(wx = null, wy = null) {
    const pos = wx !== null && wy !== null ? { x: wx, y: wy } : computeSpawnPosition();
    const now = Date.now();
    const ch = {
      id: state.nextId++,
      name: `Personagem ${state.characters.length + 1}`,
      alias: "",
      description: "",
      role: state.characters.length === 0 ? "PROTAGONIST" : "SUPPORTING",
      customGroup: null,
      customColorHex: null,
      posX: pos.x,
      posY: pos.y,
      createdAt: now,
      updatedAt: now,
    };
    state.characters.push(ch);
    state.selectedCharId = ch.id;
    state.selectedRelId = null;
    newGroupBox.classList.add("hidden");
    persistLocal();
    renderAll();
    edCharName.focus();
    edCharName.select();
  }

  function createRelation(fromId, toId) {
    if (!fromId || !toId || fromId === toId) return;
    const rel = {
      id: state.nextId++,
      fromId,
      toId,
      label: "conectado a",
      relationType: "NEUTRAL",
      isDirected: false,
      createdAt: Date.now(),
    };
    state.relations.push(rel);
    state.selectedRelId = rel.id;
    state.selectedCharId = null;
    state.connectFromId = null;
    persistLocal();
    renderAll();
    edRelLabel.focus();
    edRelLabel.select();
  }

  function deleteSelectedCharacter() {
    if (!state.selectedCharId) return;
    const id = state.selectedCharId;
    state.characters = state.characters.filter((c) => c.id !== id);
    state.relations = state.relations.filter((r) => r.fromId !== id && r.toId !== id);
    state.selectedCharId = null;
    if (state.connectFromId === id) state.connectFromId = null;
    persistLocal();
    renderAll();
    showToast("Personagem excluído.");
  }

  function deleteSelectedRelation() {
    if (!state.selectedRelId) return;
    state.relations = state.relations.filter((r) => r.id !== state.selectedRelId);
    state.selectedRelId = null;
    persistLocal();
    renderAll();
    showToast("Relação removida.");
  }

  function exportPngDataUrl() {
    if (state.characters.length === 0) return null;
    const minX = Math.min(...state.characters.map((c) => c.posX)) - 110;
    const maxX = Math.max(...state.characters.map((c) => c.posX)) + 110;
    const minY = Math.min(...state.characters.map((c) => c.posY)) - 70;
    const maxY = Math.max(...state.characters.map((c) => c.posY)) + 70;
    const spanW = Math.max(400, maxX - minX);
    const spanH = Math.max(300, maxY - minY);
    const maxDim = 4096;
    const exportScale = Math.min(2, maxDim / spanW, maxDim / spanH);
    const off = document.createElement("canvas");
    off.width = Math.max(1, Math.round(spanW * exportScale));
    off.height = Math.max(1, Math.round(spanH * exportScale));
    const octx = off.getContext("2d");
    const cx = (minX + maxX) / 2;
    const cy = (minY + maxY) / 2;
    renderCanvas(octx, off.width, off.height, {
      scale: exportScale,
      panX: -cx * exportScale,
      panY: -cy * exportScale,
    });
    return off.toDataURL("image/png");
  }

  // Event bindings
  bookTitleInput.addEventListener("input", () => {
    state.bookTitle = bookTitleInput.value;
    persistLocal();
  });

  document.getElementById("btnAddChar").addEventListener("click", () => addCharacterAt());
  document.getElementById("btnAddRel").addEventListener("click", () => {
    if (state.characters.length < 2) {
      showToast("Adicione pelo menos 2 personagens para criar uma conexão.", true);
      return;
    }
    const fromId = state.selectedCharId || state.characters[0].id;
    state.connectFromId = fromId;
    renderConnectBanner();
    renderCanvas();
  });

  document.getElementById("btnCancelConnect").addEventListener("click", () => {
    state.connectFromId = null;
    renderConnectBanner();
    renderCanvas();
  });

  document.getElementById("btnAutoLayout").addEventListener("click", autoLayoutForceDirected);
  document.getElementById("btnFit").addEventListener("click", () => {
    fitViewport();
    renderCanvas();
  });

  document.getElementById("btnZoomIn").addEventListener("click", () => {
    state.scale = Math.min(2.5, state.scale * 1.18);
    updateZoomHud();
    renderCanvas();
  });
  document.getElementById("btnZoomOut").addEventListener("click", () => {
    state.scale = Math.max(0.25, state.scale / 1.18);
    updateZoomHud();
    renderCanvas();
  });

  document.getElementById("btnTheme").addEventListener("click", () => {
    const html = document.documentElement;
    html.dataset.theme = html.dataset.theme === "dark" ? "light" : "dark";
    renderCanvas();
  });

  document.getElementById("tabChars").addEventListener("click", () => {
    state.sidebarTab = "chars";
    renderSidebar();
  });
  document.getElementById("tabRels").addEventListener("click", () => {
    state.sidebarTab = "rels";
    renderSidebar();
  });
  searchInput.addEventListener("input", () => {
    state.searchQuery = searchInput.value;
    renderSidebar();
  });

  document.getElementById("btnNewMap").addEventListener("click", () => {
    if (state.characters.length > 0 && !confirm("Limpar o mapa atual para começar um novo?")) return;
    clearTimeout(driveSyncTimer);
    state.activeDriveBookKey = null;
    state.bookTitle = "Novo Mapa";
    bookTitleInput.value = state.bookTitle;
    state.characters = [];
    state.relations = [];
    state.selectedCharId = null;
    state.selectedRelId = null;
    state.connectFromId = null;
    state.scale = 1;
    state.panX = 0;
    state.panY = 0;
    persistLocal(false);
    renderDriveUi();
    renderAll();
  });

  // Import / Export / ADB Push (Linux GTK4 + Windows pywebview + Local HTTP/Browser fallback)
  document.getElementById("btnImportJson").addEventListener("click", async () => {
    if (hasGtkBridge()) {
      postGtk({ action: "open_json" });
    } else if (hasPyWebViewBridge()) {
      const res = await window.pywebview.api.open_json();
      if (res && res.content) importAndroidJson(res.content, res.name);
    } else {
      browserFileInput.value = "";
      browserFileInput.click();
    }
  });

  browserFileInput.addEventListener("change", async () => {
    const file = browserFileInput.files && browserFileInput.files[0];
    if (!file) return;
    const text = await file.text();
    importAndroidJson(text, file.name);
  });

  document.getElementById("btnExportJson").addEventListener("click", async () => {
    if (state.characters.length === 0) {
      showToast("Adicione pelo menos 1 personagem antes de exportar.", true);
      return;
    }
    const content = exportAndroidJson();
    if (hasGtkBridge()) {
      postGtk({ action: "save_json", content, bookTitle: state.bookTitle });
    } else if (hasPyWebViewBridge()) {
      const res = await window.pywebview.api.save_json(content, state.bookTitle);
      if (res && !res.cancelled) showToast(res.message || "Exportado!", !res.ok);
    } else {
      const blob = new Blob([content], { type: "application/json" });
      const a = document.createElement("a");
      a.href = URL.createObjectURL(blob);
      a.download = `mapa-${(state.bookTitle || "estante").toLowerCase().replace(/[^a-z0-9]+/g, "-")}.json`;
      a.click();
      showToast("JSON exportado!");
    }
  });

  document.getElementById("btnExportPng").addEventListener("click", async () => {
    const dataUrl = exportPngDataUrl();
    if (!dataUrl) {
      showToast("Adicione pelo menos 1 personagem antes de exportar PNG.", true);
      return;
    }
    if (hasGtkBridge()) {
      postGtk({ action: "save_png", dataUrl, bookTitle: state.bookTitle });
    } else if (hasPyWebViewBridge()) {
      const res = await window.pywebview.api.save_png(dataUrl, state.bookTitle);
      if (res && !res.cancelled) showToast(res.message || "PNG salvo!", !res.ok);
    } else {
      const a = document.createElement("a");
      a.href = dataUrl;
      a.download = `mapa-${(state.bookTitle || "estante").toLowerCase().replace(/[^a-z0-9]+/g, "-")}.png`;
      a.click();
      showToast("PNG exportado!");
    }
  });

  document.getElementById("btnPushAdb").addEventListener("click", async () => {
    if (state.characters.length === 0) {
      showToast("Adicione pelo menos 1 personagem antes de enviar.", true);
      return;
    }
    const content = exportAndroidJson();
    if (hasGtkBridge()) {
      postGtk({ action: "push_adb", content, bookTitle: state.bookTitle });
    } else if (hasPyWebViewBridge()) {
      const res = await window.pywebview.api.push_adb(content, state.bookTitle);
      if (res) showToast(res.message, !res.ok);
    } else if (isLocalHttpMode()) {
      try {
        const resp = await fetch("/api/push-adb", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ content, bookTitle: state.bookTitle }),
        });
        const res = await resp.json();
        showToast(res.message, !res.ok);
      } catch (err) {
        showToast("Erro ao comunicar com o servidor local ADB.", true);
      }
    } else {
      showToast("Envio direto via ADB disponível ao executar pelo app desktop.", true);
    }
  });

  // Inspector bindings
  document.getElementById("btnCloseInspector").addEventListener("click", () => {
    state.selectedCharId = null;
    renderAll();
  });
  document.getElementById("btnCloseRelInspector").addEventListener("click", () => {
    state.selectedRelId = null;
    renderAll();
  });

  edCharName.addEventListener("input", () => {
    const ch = state.characters.find((c) => c.id === state.selectedCharId);
    if (!ch) return;
    ch.name = edCharName.value;
    ch.updatedAt = Date.now();
    persistLocal();
    renderSidebar();
    renderCanvas();
  });

  edCharAlias.addEventListener("input", () => {
    const ch = state.characters.find((c) => c.id === state.selectedCharId);
    if (!ch) return;
    ch.alias = edCharAlias.value;
    ch.updatedAt = Date.now();
    persistLocal();
    renderSidebar();
    renderCanvas();
  });

  edCharDesc.addEventListener("input", () => {
    const ch = state.characters.find((c) => c.id === state.selectedCharId);
    if (!ch) return;
    ch.description = edCharDesc.value;
    ch.updatedAt = Date.now();
    persistLocal();
  });

  document.getElementById("btnCancelNewGroup").addEventListener("click", () => {
    newGroupBox.classList.add("hidden");
    newGroupNameInput.value = "";
  });

  document.getElementById("btnApplyNewGroup").addEventListener("click", () => {
    const ch = state.characters.find((c) => c.id === state.selectedCharId);
    const name = newGroupNameInput.value.trim();
    if (!ch || !name) return;
    ch.customGroup = name;
    ch.customColorHex = state.newGroupColor;
    ch.updatedAt = Date.now();
    newGroupNameInput.value = "";
    newGroupBox.classList.add("hidden");
    persistLocal();
    renderAll();
  });

  document.getElementById("btnQuickConnect").addEventListener("click", () => {
    if (!state.selectedCharId || state.characters.length < 2) {
      showToast("Adicione pelo menos 2 personagens para conectar.", true);
      return;
    }
    state.connectFromId = state.selectedCharId;
    renderConnectBanner();
    renderCanvas();
  });

  document.getElementById("btnDeleteChar").addEventListener("click", deleteSelectedCharacter);

  edRelFrom.addEventListener("change", () => {
    const rel = state.relations.find((r) => r.id === state.selectedRelId);
    const nextFrom = Number(edRelFrom.value);
    if (!rel || nextFrom === rel.toId) return;
    rel.fromId = nextFrom;
    persistLocal();
    renderAll();
  });

  edRelTo.addEventListener("change", () => {
    const rel = state.relations.find((r) => r.id === state.selectedRelId);
    const nextTo = Number(edRelTo.value);
    if (!rel || nextTo === rel.fromId) return;
    rel.toId = nextTo;
    persistLocal();
    renderAll();
  });

  edRelLabel.addEventListener("input", () => {
    const rel = state.relations.find((r) => r.id === state.selectedRelId);
    if (!rel) return;
    rel.label = edRelLabel.value;
    persistLocal();
    renderSidebar();
    renderCanvas();
  });

  edRelDirected.addEventListener("change", () => {
    const rel = state.relations.find((r) => r.id === state.selectedRelId);
    if (!rel) return;
    rel.isDirected = edRelDirected.checked;
    persistLocal();
    renderAll();
  });

  document.getElementById("btnDeleteRel").addEventListener("click", deleteSelectedRelation);

  // Canvas Mouse Interactions
  canvas.addEventListener("mousedown", (e) => {
    const rect = canvas.getBoundingClientRect();
    const sx = e.clientX - rect.left;
    const sy = e.clientY - rect.top;
    didDragMove = false;
    dragStartScreen = { x: sx, y: sy };

    const hitNode = findNodeAt(sx, sy);
    if (hitNode) {
      if (state.connectFromId && state.connectFromId !== hitNode.id) {
        createRelation(state.connectFromId, hitNode.id);
        return;
      }
      if (e.shiftKey && state.selectedCharId && state.selectedCharId !== hitNode.id) {
        createRelation(state.selectedCharId, hitNode.id);
        return;
      }
      state.selectedCharId = hitNode.id;
      state.selectedRelId = null;
      draggingNodeId = hitNode.id;
      stage.classList.add("dragging");
      renderAll();
      return;
    }

    const hitRel = findRelationAt(sx, sy);
    if (hitRel) {
      state.selectedRelId = hitRel.id;
      state.selectedCharId = null;
      state.connectFromId = null;
      renderAll();
      return;
    }

    isPanning = true;
    panStart = { x: state.panX, y: state.panY };
    stage.classList.add("dragging");
  });

  window.addEventListener("mousemove", (e) => {
    if (!draggingNodeId && !isPanning) return;
    const rect = canvas.getBoundingClientRect();
    const sx = e.clientX - rect.left;
    const sy = e.clientY - rect.top;

    if (Math.hypot(sx - dragStartScreen.x, sy - dragStartScreen.y) > 3) {
      didDragMove = true;
    }

    if (draggingNodeId) {
      const world = screenToWorld(sx, sy);
      applyDragRepulsion(draggingNodeId, world.x, world.y);
      renderCanvas();
    } else if (isPanning) {
      state.panX = panStart.x + (sx - dragStartScreen.x);
      state.panY = panStart.y + (sy - dragStartScreen.y);
      renderCanvas();
    }
  });

  window.addEventListener("mouseup", () => {
    if (draggingNodeId) {
      draggingNodeId = null;
      stage.classList.remove("dragging");
      if (didDragMove) {
        persistLocal();
      }
    } else if (isPanning) {
      isPanning = false;
      stage.classList.remove("dragging");
      if (!didDragMove) {
        state.selectedCharId = null;
        state.selectedRelId = null;
        state.connectFromId = null;
        renderAll();
      }
    }
  });

  canvas.addEventListener("dblclick", (e) => {
    const rect = canvas.getBoundingClientRect();
    const sx = e.clientX - rect.left;
    const sy = e.clientY - rect.top;
    if (findNodeAt(sx, sy) || findRelationAt(sx, sy)) return;
    const world = screenToWorld(sx, sy);
    addCharacterAt(world.x, world.y);
  });

  canvas.addEventListener("wheel", (e) => {
    e.preventDefault();
    const rect = canvas.getBoundingClientRect();
    const sx = e.clientX - rect.left;
    const sy = e.clientY - rect.top;
    const before = screenToWorld(sx, sy);
    const factor = e.deltaY < 0 ? 1.12 : 1 / 1.12;
    state.scale = Math.max(0.25, Math.min(2.5, state.scale * factor));
    // Zoom toward cursor
    state.panX = sx - rect.width / 2 - before.x * state.scale;
    state.panY = sy - rect.height / 2 - before.y * state.scale;
    updateZoomHud();
    renderCanvas();
  }, { passive: false });

  // Keyboard shortcuts
  window.addEventListener("keydown", (e) => {
    const tag = (e.target && e.target.tagName) || "";
    const inInput = tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT";
    if (e.key === "Escape") {
      state.connectFromId = null;
      renderConnectBanner();
      renderCanvas();
      return;
    }
    if (inInput) return;

    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "z") {
      e.preventDefault();
      if (e.shiftKey) redoAction();
      else undoAction();
      return;
    }
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "y") {
      e.preventDefault();
      redoAction();
      return;
    }

    if (e.key.toLowerCase() === "n") {
      e.preventDefault();
      addCharacterAt();
    } else if (e.key.toLowerCase() === "c") {
      e.preventDefault();
      document.getElementById("btnAddRel").click();
    } else if (e.key.toLowerCase() === "f") {
      e.preventDefault();
      fitViewport();
      renderCanvas();
    } else if (e.key === "Delete" || e.key === "Backspace") {
      if (state.selectedCharId) deleteSelectedCharacter();
      else if (state.selectedRelId) deleteSelectedRelation();
    }
  });

  window.addEventListener("resize", () => renderCanvas());

  // Google Drive modal & book picker bindings
  btnDrive.addEventListener("click", () => {
    renderDriveUi();
    driveModalBackdrop.classList.remove("hidden");
  });
  document.getElementById("btnCloseDriveModal").addEventListener("click", () => {
    driveModalBackdrop.classList.add("hidden");
  });
  driveModalBackdrop.addEventListener("click", (e) => {
    if (e.target === driveModalBackdrop) driveModalBackdrop.classList.add("hidden");
  });

  driveBookSelect.addEventListener("change", () => {
    clearTimeout(driveSyncTimer);
    hasExplicitLocalFile = false;
    const chosen = state.driveBooks.find((b) => b.key === driveBookSelect.value);
    if (chosen) loadDriveBookIntoCanvas(chosen, false);
  });

  document.getElementById("btnPickSecret").addEventListener("click", async () => {
    if (hasGtkBridge()) {
      postGtk({ action: "drive_pick_secret" });
    } else if (hasPyWebViewBridge()) {
      handleDriveResponse("pick_secret", await window.pywebview.api.drive_pick_secret());
    } else if (isLocalHttpMode()) {
      browserSecretInput.value = "";
      browserSecretInput.click();
    } else {
      showToast("Execute pelo app desktop para conectar ao Google Drive.", true);
    }
  });

  browserSecretInput.addEventListener("change", async () => {
    const file = browserSecretInput.files && browserSecretInput.files[0];
    if (!file) return;
    const text = await file.text();
    const resp = await fetch("/api/drive/secret", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ content: text }),
    });
    handleDriveResponse("pick_secret", await resp.json());
  });

  document.getElementById("btnDriveSignIn").addEventListener("click", async () => {
    state.driveSyncing = true;
    renderDriveUi();
    showToast("Abrindo navegador para login no Google...");
    if (hasGtkBridge()) {
      postGtk({ action: "drive_sign_in" });
    } else if (hasPyWebViewBridge()) {
      try {
        handleDriveResponse("sign_in", await window.pywebview.api.drive_sign_in());
      } catch (_) {
        state.driveSyncing = false;
        renderDriveUi();
        showToast("Falha ao conectar com o Google Drive.", true);
      }
    } else if (isLocalHttpMode()) {
      try {
        const resp = await fetch("/api/drive/signin", { method: "POST" });
        handleDriveResponse("sign_in", await resp.json());
      } catch (_) {
        state.driveSyncing = false;
        renderDriveUi();
        showToast("Falha ao conectar com o Google Drive.", true);
      }
    }
  });

  document.getElementById("btnDriveSignOut").addEventListener("click", async () => {
    if (hasGtkBridge()) {
      postGtk({ action: "drive_sign_out" });
    } else if (hasPyWebViewBridge()) {
      handleDriveResponse("sign_out", await window.pywebview.api.drive_sign_out());
    } else if (isLocalHttpMode()) {
      const resp = await fetch("/api/drive/signout", { method: "POST" });
      handleDriveResponse("sign_out", await resp.json());
    }
  });

  chkDriveAutoSync.addEventListener("change", () => {
    state.driveAutoSync = chkDriveAutoSync.checked;
    persistLocal(false);
  });

  document.getElementById("btnDrivePull").addEventListener("click", () => {
    driveFetchBooks(false);
  });

  document.getElementById("btnDrivePushNow").addEventListener("click", () => {
    if (!state.activeDriveBookKey) {
      showToast("Selecione um livro do Drive no topo primeiro.", true);
      return;
    }
    driveSyncCurrentBook();
  });

  // Boot
  restoreLocal();
  pushUndoSnapshot();
  window.addEventListener("pywebviewready", () => {
    driveFetchStatus();
  });
  driveFetchStatus();
  if (isLocalHttpMode()) {
    fetch("/api/initial")
      .then((r) => r.json())
      .then((data) => {
        if (data && data.content) importAndroidJson(data.content, data.name, true);
      })
      .catch(() => {});
  }
  requestAnimationFrame(() => {
    fitViewport();
    renderAll();
  });
})();
