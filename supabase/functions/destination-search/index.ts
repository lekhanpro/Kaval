type DestinationSearchRequest = {
  query?: string
  nearLat?: number
  nearLng?: number
}

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders })
  }

  if (req.method !== "POST") {
    return json({ error: "Method not allowed" }, 405)
  }

  const apiKey = Deno.env.get("OPENROUTESERVICE_API_KEY")
  if (!apiKey) {
    return json({ error: "Destination search is not configured" }, 503)
  }

  let body: DestinationSearchRequest
  try {
    body = (await req.json()) ?? {}
  } catch {
    return json({ error: "Invalid JSON body" }, 400)
  }

  const query = sanitizeQuery(body.query)
  if (!query) {
    return json({ error: "Enter a destination to search" }, 400)
  }

  const params = new URLSearchParams({
    api_key: apiKey,
    text: query,
    size: "6",
    "boundary.country": "IND",
  })

  const hasSearchCenter = isValidLatLng(body.nearLat, body.nearLng)
  if (isValidLatLng(body.nearLat, body.nearLng)) {
    params.set("focus.point.lat", String(body.nearLat))
    params.set("focus.point.lon", String(body.nearLng))
    params.set("boundary.circle.lat", String(body.nearLat))
    params.set("boundary.circle.lon", String(body.nearLng))
    params.set("boundary.circle.radius", "35")
  }

  let data: any
  try {
    const response = await fetch(`https://api.openrouteservice.org/geocode/search?${params.toString()}`)
    const text = await response.text()
    if (!response.ok) {
      return json(
        {
          error: "Destination search unavailable",
          status: response.status,
          detail: text.slice(0, 180),
        },
        502,
      )
    }
    data = JSON.parse(text)
  } catch {
    // The error text can contain the request URL, which carries the API key.
    return json({ error: "Destination search unavailable" }, 502)
  }

  const suggestions = (data?.features ?? [])
    .map((feature: any) => {
      const coordinates = feature?.geometry?.coordinates
      const properties = feature?.properties ?? {}
      if (!Array.isArray(coordinates) || coordinates.length < 2) return null
      const longitude = Number(coordinates[0])
      const latitude = Number(coordinates[1])
      if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) return null
      const distanceKm = hasSearchCenter ? roundOne(haversineKm(body.nearLat!, body.nearLng!, latitude, longitude)) : null
      return {
        name: String(properties.name ?? properties.label ?? "Selected destination").slice(0, 120),
        address: String(properties.label ?? properties.name ?? "Address unavailable").slice(0, 220),
        latitude,
        longitude,
        distanceKm,
      }
    })
    .filter(Boolean)
    .sort((a: any, b: any) => {
      const relevanceDelta = relevanceScore(b, query) - relevanceScore(a, query)
      if (relevanceDelta !== 0) return relevanceDelta
      if (typeof a.distanceKm !== "number") return 1
      if (typeof b.distanceKm !== "number") return -1
      return a.distanceKm - b.distanceKm
    })

  return json({ suggestions })
})

function sanitizeQuery(query: unknown): string {
  return typeof query === "string" ? query.trim().slice(0, 160) : ""
}

function isValidLatLng(latitude: number | undefined, longitude: number | undefined): boolean {
  return typeof latitude === "number" &&
    typeof longitude === "number" &&
    Number.isFinite(latitude) &&
    Number.isFinite(longitude) &&
    latitude >= -90 &&
    latitude <= 90 &&
    longitude >= -180 &&
    longitude <= 180
}

function haversineKm(startLat: number, startLng: number, endLat: number, endLng: number): number {
  const earthRadiusKm = 6371
  const dLat = toRadians(endLat - startLat)
  const dLng = toRadians(endLng - startLng)
  const lat1 = toRadians(startLat)
  const lat2 = toRadians(endLat)
  const a = Math.sin(dLat / 2) ** 2 +
    Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) ** 2
  return earthRadiusKm * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
}

function roundOne(value: number): number {
  return Math.round(value * 10) / 10
}

function relevanceScore(suggestion: any, query: string): number {
  const normalizedQuery = normalize(query)
  const name = normalize(suggestion.name)
  const address = normalize(suggestion.address)
  const tokens = normalizedQuery.split(" ").filter((token) => token.length > 1)
  let score = 0
  if (name === normalizedQuery) score += 100
  if (name.includes(normalizedQuery)) score += 70
  if (address.includes(normalizedQuery)) score += 45
  score += tokens.filter((token) => name.includes(token)).length * 8
  score += tokens.filter((token) => address.includes(token)).length * 3
  return score
}

function normalize(value: string): string {
  return value.toLowerCase().replace(/[^a-z0-9]+/g, " ").trim()
}

function toRadians(value: number): number {
  return value * Math.PI / 180
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...corsHeaders,
      "Content-Type": "application/json",
    },
  })
}
