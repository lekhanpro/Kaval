import {
  accuracyCircle,
  describeSession,
  mapsUrl,
  positionOf,
  sessionTokenFromPath
} from "./session.mjs";

const POLL_INTERVAL_MS = 10000;
const REQUEST_TIMEOUT_MS = 8000;
const VIEWED_INTERVAL_MS = 300000;
const MAP_UNAVAILABLE = "The map could not load. Use the Google Maps button below for the position.";

let config;
let map;
let mapReady = false;
let mapFailed = false;
let marker;
let shownPosition;
let lastSession;
let refreshing = false;
let lastViewedAt = 0;

const token = sessionTokenFromPath(window.location.pathname);

const elements = {
  personName: document.querySelector("#person-name"),
  liveState: document.querySelector("#live-state"),
  mapMessage: document.querySelector("#map-message"),
  updatedAge: document.querySelector("#updated-age"),
  accuracy: document.querySelector("#accuracy"),
  sessionStatus: document.querySelector("#session-status"),
  staleWarning: document.querySelector("#stale-warning"),
  fatalMessage: document.querySelector("#fatal-message"),
  mapsLink: document.querySelector("#maps-link"),
  refreshButton: document.querySelector("#refresh-button")
};

// Always settles: a request that hangs would otherwise stop the polling and
// leave an old position on screen labelled live.
async function requestJson(url, options, failureMessage) {
  // Not AbortSignal.timeout(): older phones, such as those on iOS 15, lack it,
  // and every request would fail there.
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    const response = await fetch(url, {
      ...options,
      cache: "no-store",
      signal: controller.signal
    });
    if (response.ok) return await response.json();
  } catch {
    // Network failure, timeout or malformed body: reported below.
  } finally {
    window.clearTimeout(timer);
  }
  throw new Error(failureMessage);
}

async function loadConfig() {
  const loaded = await requestJson("/api/config", {}, "Tracking configuration is unavailable.");
  if (!loaded.supabaseUrl || !loaded.supabaseAnonKey) {
    throw new Error("Tracking configuration is incomplete.");
  }
  return loaded;
}

function callRpc(functionName, body) {
  return requestJson(
    `${config.supabaseUrl}/rest/v1/rpc/${functionName}`,
    {
      method: "POST",
      headers: {
        apikey: config.supabaseAnonKey,
        Authorization: `Bearer ${config.supabaseAnonKey}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify(body)
    },
    "The live session could not be read."
  );
}

// The map is an aid. If its script, key or tiles are missing, the page must
// still show the position, its age and the link to open it elsewhere.
function initMap(position) {
  if (map || mapFailed) return;
  if (!config.mapTilerKey || !window.maplibregl) {
    mapFailed = true;
    return;
  }
  try {
    map = new window.maplibregl.Map({
      container: "map",
      style: `https://api.maptiler.com/maps/streets-v2/style.json?key=${encodeURIComponent(config.mapTilerKey)}`,
      center: position,
      zoom: 16
    });
  } catch {
    mapFailed = true;
    return;
  }
  map.on("load", () => {
    map.addSource("accuracy", {
      type: "geojson",
      data: { type: "FeatureCollection", features: [] }
    });
    map.addLayer({
      id: "accuracy-fill",
      type: "fill",
      source: "accuracy",
      paint: {
        "fill-color": "#318fce",
        "fill-opacity": 0.16
      }
    });
    mapReady = true;
    mapFailed = false;
    renderMap();
  });
  map.on("error", () => {
    if (mapReady) return;
    mapFailed = true;
    renderMap();
  });
}

function renderMap() {
  const position = positionOf(lastSession);
  if (position) moveMarker(position);
  setMessage(
    elements.mapMessage,
    position ? (mapFailed ? MAP_UNAVAILABLE : "") : "Waiting for the first location update"
  );
}

function moveMarker(position) {
  initMap(position);
  if (!map) return;
  if (!marker) {
    marker = new window.maplibregl.Marker({ color: "#318fce" }).setLngLat(position).addTo(map);
  } else {
    marker.setLngLat(position);
  }
  // Follow the person, but leave the guardian's own pan and zoom alone while
  // the position has not changed.
  if (shownPosition && shownPosition.join() !== position.join()) {
    map.easeTo({ center: position, duration: 700 });
  }
  shownPosition = position;
  if (mapReady) {
    map.getSource("accuracy").setData(
      accuracyCircle(position, Math.max(lastSession.last_accuracy_meters || 10, 5))
    );
  }
}

function setState(text, live) {
  if (elements.liveState.textContent !== text) elements.liveState.textContent = text;
  elements.liveState.className = `state ${live ? "state-live" : "state-stale"}`;
}

function setMessage(element, text) {
  if (element.textContent !== text) element.textContent = text;
  element.hidden = !text;
}

function render(reachable = true) {
  const view = describeSession(lastSession, { reachable });
  elements.personName.textContent = view.title;
  elements.sessionStatus.textContent = view.status;
  elements.updatedAge.textContent = view.age;
  elements.accuracy.textContent = view.accuracy;
  setState(view.state, view.live);
  setMessage(elements.staleWarning, view.warning);
  setMessage(elements.fatalMessage, "");

  elements.mapsLink.hidden = !view.position;
  if (view.position) {
    elements.mapsLink.href = mapsUrl(view.position);
  }
  renderMap();
}

// No row means expired, ended by the user, or not created yet: the SMS can
// arrive before the phone has reached the backend, so the page keeps checking.
function renderNoSession() {
  const ended = Boolean(lastSession);
  setState(ended ? "Ended" : "Not active", false);
  elements.sessionStatus.textContent = ended ? "Ended" : "Not active";
  if (ended) elements.updatedAge.textContent = describeSession(lastSession).age;
  setMessage(elements.staleWarning, "");
  setMessage(
    elements.fatalMessage,
    ended
      ? "Live sharing has ended or this link has expired. This page cannot confirm that they are safe."
      : "This link has no active session. It may have expired, or the phone may still be connecting. This page keeps checking."
  );
}

function renderFailure(message) {
  if (lastSession) {
    render(false);
    return;
  }
  setState("Unavailable", false);
  setMessage(elements.fatalMessage, `${message} Trying again automatically.`);
}

// Tells the phone that a guardian has the page open. It is only a courtesy, so
// it never blocks or fails the location updates.
function markViewed() {
  if (Date.now() - lastViewedAt < VIEWED_INTERVAL_MS) return;
  lastViewedAt = Date.now();
  callRpc("guardian_mark_viewed", { input_token: token }).catch(() => {
    lastViewedAt = 0;
  });
}

async function refreshSession() {
  if (refreshing) return;
  refreshing = true;
  elements.refreshButton.disabled = true;
  try {
    config ??= await loadConfig();
    const rows = await callRpc("guardian_session_by_token", { input_token: token });
    if (!Array.isArray(rows) || rows.length === 0) {
      renderNoSession();
    } else {
      lastSession = rows[0];
      render();
      markViewed();
    }
  } catch (error) {
    renderFailure(error.message);
  } finally {
    refreshing = false;
    elements.refreshButton.disabled = false;
  }
}

if (token) {
  elements.refreshButton.addEventListener("click", refreshSession);
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) refreshSession();
  });
  window.setInterval(refreshSession, POLL_INTERVAL_MS);
  refreshSession();
} else {
  setState("Invalid link", false);
  elements.personName.textContent = "Link not recognised";
  elements.sessionStatus.textContent = "Not available";
  elements.mapMessage.textContent = "No location to show";
  elements.refreshButton.hidden = true;
  setMessage(elements.fatalMessage, "This tracking link is invalid. Open the exact link received by SMS.");
}
