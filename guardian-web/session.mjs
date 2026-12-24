// Pure session logic for the guardian page. No DOM access, so it runs under
// `node --test` as well as in the browser.

export const STALE_AFTER_MS = 120000;

export function sessionTokenFromPath(pathname) {
  const parts = pathname.split("/").filter(Boolean);
  if (parts[0] !== "track" || !parts[1]) return "";
  return /^[A-Za-z0-9_-]{16,128}$/.test(parts[1]) ? parts[1] : "";
}

export function formatAge(timestamp, now = Date.now()) {
  if (!timestamp) return "Not available";
  const updatedAt = new Date(timestamp).getTime();
  if (!Number.isFinite(updatedAt)) return "Not available";
  const seconds = Math.max(0, Math.floor((now - updatedAt) / 1000));
  if (seconds < 60) return `${seconds}s ago`;
  const minutes = Math.floor(seconds / 60);
  if (minutes < 60) return `${minutes}m ago`;
  return `${Math.floor(minutes / 60)}h ${minutes % 60}m ago`;
}

export function positionOf(session) {
  if (!Number.isFinite(session?.last_lng) || !Number.isFinite(session?.last_lat)) return null;
  return [session.last_lng, session.last_lat];
}

export function mapsUrl([longitude, latitude]) {
  return `https://www.google.com/maps?q=${latitude},${longitude}`;
}

/**
 * Everything the page says about a session.
 *
 * `reachable` is false when the latest poll failed. The last known details stay
 * on screen, because they are still useful to a guardian, but they are never
 * labelled live.
 */
export function describeSession(session, { now = Date.now(), reachable = true } = {}) {
  const position = positionOf(session);
  const updatedAt = session.last_updated_at ? new Date(session.last_updated_at).getTime() : Number.NaN;
  const age = formatAge(session.last_updated_at, now);
  const stale = !Number.isFinite(updatedAt) || now - updatedAt > STALE_AFTER_MS;

  let state = "Live";
  let warning = "";
  if (!reachable) {
    state = "Connection lost";
    warning = position
      ? `This page cannot reach Kaval right now. Last known position shown (${age}). Trying again automatically.`
      : "This page cannot reach Kaval right now. Trying again automatically.";
  } else if (!position) {
    state = "No location yet";
    warning = "The phone has not shared a location yet. This page keeps checking.";
  } else if (stale) {
    state = "Stale";
    warning = `Location has not updated recently. Last known position shown (${age}).`;
  }

  return {
    title: `${session.display_name || "Kaval user"}'s live location`,
    status: session.status === "emergency" ? "Emergency" : "Active",
    age,
    accuracy: Number.isFinite(session.last_accuracy_meters)
      ? `Within ${session.last_accuracy_meters} m`
      : "Not available",
    state,
    live: state === "Live",
    warning,
    position
  };
}

export function accuracyCircle([longitude, latitude], radiusMeters) {
  const points = 64;
  const coordinates = [];
  const earthRadius = 6378137;
  const latRadians = latitude * Math.PI / 180;

  for (let index = 0; index <= points; index += 1) {
    const angle = index * 2 * Math.PI / points;
    const dx = radiusMeters * Math.cos(angle);
    const dy = radiusMeters * Math.sin(angle);
    coordinates.push([
      longitude + dx / (earthRadius * Math.cos(latRadians)) * 180 / Math.PI,
      latitude + dy / earthRadius * 180 / Math.PI
    ]);
  }
  return {
    type: "FeatureCollection",
    features: [{
      type: "Feature",
      geometry: { type: "Polygon", coordinates: [coordinates] },
      properties: {}
    }]
  };
}
