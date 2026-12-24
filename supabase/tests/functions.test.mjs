// Runs the edge functions under Node with a stubbed Deno runtime and a mocked
// network. Nothing here contacts Supabase or OpenRouteService.
import assert from "node:assert/strict";
import { afterEach, beforeEach, test } from "node:test";

const env = {
  OPENROUTESERVICE_API_KEY: "test-ors-key",
  SUPABASE_URL: "https://project.example",
  SUPABASE_ANON_KEY: "test-anon-key"
};
const handlers = [];
globalThis.Deno = {
  env: { get: (name) => env[name] },
  serve: (handler) => handlers.push(handler)
};
await import("../functions/route-eta/index.ts");
await import("../functions/destination-search/index.ts");
const [routeEta, destinationSearch] = handlers;

const realFetch = globalThis.fetch;
let requests;
let respond;

beforeEach(() => {
  requests = [];
  globalThis.fetch = async (url, options = {}) => {
    requests.push({ url: String(url), options });
    return respond(String(url), options);
  };
});
afterEach(() => {
  globalThis.fetch = realFetch;
});

function post(body) {
  return new Request("https://function.example", {
    method: "POST",
    headers: { Authorization: "Bearer user-token", "Content-Type": "application/json" },
    body: JSON.stringify(body)
  });
}

const route = {
  destinationName: "Test destination",
  startLat: 12.345678,
  startLng: 77.654321,
  endLat: 12.456789,
  endLng: 77.543219
};
const orsRoute = () => Response.json({ routes: [{ summary: { distance: 5230, duration: 601 }, geometry: "" }] });

test("route-eta returns the route and logs only coarse coordinates", async () => {
  respond = (url) => {
    if (url.includes("openrouteservice")) return orsRoute();
    if (url.endsWith("/auth/v1/user")) return Response.json({ id: "user-1" });
    return new Response(null, { status: 201 });
  };
  const response = await routeEta(post(route));
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), {
    distanceKm: 5.2,
    etaMinutes: 11,
    source: "openrouteservice driving-car",
    approximate: false,
    routeCoordinates: []
  });
  const log = JSON.parse(requests.at(-1).options.body);
  assert.deepEqual(
    [log.start_lat, log.start_lng, log.end_lat, log.end_lng],
    [12.35, 77.65, 12.46, 77.54]
  );
});

test("route-eta still returns the route when logging is unreachable", async () => {
  respond = (url) => {
    if (url.includes("openrouteservice")) return orsRoute();
    throw new TypeError("network down");
  };
  const response = await routeEta(post(route));
  assert.equal(response.status, 200);
  assert.equal((await response.json()).etaMinutes, 11);
});

test("route-eta rejects bad input without calling the routing service", async () => {
  for (const body of [null, {}, { ...route, startLat: 91 }, { ...route, endLng: "77" }]) {
    assert.equal((await routeEta(post(body))).status, 400);
  }
  assert.equal(requests.length, 0);
});

test("destination-search answers a network failure without leaking the API key", async () => {
  respond = (url) => {
    throw new TypeError(`error sending request for url (${url})`);
  };
  const response = await destinationSearch(post({ query: "station" }));
  assert.equal(response.status, 502);
  assert.equal(response.headers.get("Access-Control-Allow-Origin"), "*");
  assert.doesNotMatch(await response.text(), /test-ors-key/);
});

test("destination-search ranks matches and skips malformed features", async () => {
  respond = () => Response.json({
    features: [
      { geometry: { coordinates: [77.6, 12.9] }, properties: { name: "Bus Station Road", label: "Bus Station Road" } },
      { geometry: { coordinates: ["x", 12] }, properties: { name: "Broken" } },
      { geometry: { coordinates: [77.7, 12.8] }, properties: { name: "Station", label: "Station, City" } }
    ]
  });
  const response = await destinationSearch(post({ query: "station", nearLat: 12.9, nearLng: 77.6 }));
  const { suggestions } = await response.json();
  assert.deepEqual(suggestions.map((item) => item.name), ["Station", "Bus Station Road"]);
  assert.equal(suggestions[1].distanceKm, 0);
});

test("destination-search rejects a missing or non-text query", async () => {
  for (const body of [null, {}, { query: "  " }, { query: 42 }]) {
    assert.equal((await destinationSearch(post(body))).status, 400);
  }
  assert.equal(requests.length, 0);
});
