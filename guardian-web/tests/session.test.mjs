import assert from "node:assert/strict";
import test from "node:test";
import {
  STALE_AFTER_MS,
  accuracyCircle,
  describeSession,
  formatAge,
  mapsUrl,
  sessionTokenFromPath
} from "../session.mjs";

const NOW = Date.parse("2026-01-01T12:00:00Z");
const TOKEN = "0123456789abcdef".repeat(3);

function session(overrides = {}) {
  return {
    display_name: "Test User",
    status: "emergency",
    last_lat: 12.5,
    last_lng: 77.5,
    last_accuracy_meters: 12,
    last_updated_at: new Date(NOW - 5000).toISOString(),
    ...overrides
  };
}

test("reads the token only from a well-formed tracking path", () => {
  assert.equal(sessionTokenFromPath(`/track/${TOKEN}`), TOKEN);
  assert.equal(sessionTokenFromPath(`/track/${TOKEN}/`), TOKEN);
  assert.equal(sessionTokenFromPath("/track/"), "");
  assert.equal(sessionTokenFromPath("/track/short"), "");
  assert.equal(sessionTokenFromPath("/track/%3Cscript%3Ealert(1)%3C"), "");
  assert.equal(sessionTokenFromPath(`/other/${TOKEN}`), "");
});

test("formats ages, including clocks that disagree and bad input", () => {
  assert.equal(formatAge(new Date(NOW - 59000).toISOString(), NOW), "59s ago");
  assert.equal(formatAge(new Date(NOW - 61000).toISOString(), NOW), "1m ago");
  assert.equal(formatAge(new Date(NOW - 3 * 3600000).toISOString(), NOW), "3h 0m ago");
  assert.equal(formatAge(new Date(NOW + 5000).toISOString(), NOW), "0s ago");
  assert.equal(formatAge(null, NOW), "Not available");
  assert.equal(formatAge("not a date", NOW), "Not available");
});

test("a recent position is live", () => {
  const view = describeSession(session(), { now: NOW });
  assert.equal(view.state, "Live");
  assert.equal(view.live, true);
  assert.equal(view.warning, "");
  assert.deepEqual(view.position, [77.5, 12.5]);
});

test("an old position is stale, never live", () => {
  const at = (age) => session({ last_updated_at: new Date(NOW - age).toISOString() });
  assert.equal(describeSession(at(STALE_AFTER_MS), { now: NOW }).live, true);
  const view = describeSession(at(STALE_AFTER_MS + 1), { now: NOW });
  assert.equal(view.state, "Stale");
  assert.equal(view.live, false);
  assert.match(view.warning, /Last known position shown \(2m ago\)/);
});

test("a session without a position does not claim to be live or show one", () => {
  const view = describeSession(
    session({ last_lat: null, last_lng: null, last_accuracy_meters: null, last_updated_at: null }),
    { now: NOW }
  );
  assert.equal(view.live, false);
  assert.equal(view.position, null);
  assert.equal(view.accuracy, "Not available");
  assert.doesNotMatch(view.warning, /position shown/);
});

test("a failed poll keeps the last position but drops the live label", () => {
  const view = describeSession(session(), { now: NOW, reachable: false });
  assert.equal(view.live, false);
  assert.equal(view.state, "Connection lost");
  assert.deepEqual(view.position, [77.5, 12.5]);
});

test("an accuracy of zero metres is still an accuracy", () => {
  assert.equal(describeSession(session({ last_accuracy_meters: 0 }), { now: NOW }).accuracy, "Within 0 m");
});

test("map helpers use latitude and longitude in the right order", () => {
  assert.equal(mapsUrl([77.5, 12.5]), "https://www.google.com/maps?q=12.5,77.5");
  const ring = accuracyCircle([77.5, 12.5], 100).features[0].geometry.coordinates[0];
  assert.equal(ring.length, 65);
  const northMetres = (Math.max(...ring.map(([, latitude]) => latitude)) - 12.5) * Math.PI / 180 * 6378137;
  assert.ok(Math.abs(northMetres - 100) < 0.5);
});
