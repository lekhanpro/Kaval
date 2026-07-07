type RouteEtaRequest = {
  startLat?: number
  startLng?: number
  endLat?: number
  endLng?: number
  mode?: string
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
    return json({ error: "Routing service is not configured" }, 503)
  }

  let body: RouteEtaRequest
  try {
    body = await req.json()
  } catch {
    return json({ error: "Invalid JSON body" }, 400)
  }

  const validationError = validateCoordinates(body)
  if (validationError) {
    return json({ error: validationError }, 400)
  }

  const mode = body.mode === "foot-walking" ? "foot-walking" : "driving-car"
  const orsResponse = await fetch(`https://api.openrouteservice.org/v2/directions/${mode}`, {
    method: "POST",
    headers: {
      "Authorization": apiKey,
      "Content-Type": "application/json",
      "Accept": "application/json",
    },
    body: JSON.stringify({
      coordinates: [
        [body.startLng, body.startLat],
        [body.endLng, body.endLat],
      ],
      instructions: false,
      preference: "recommended",
    }),
  })

  const orsText = await orsResponse.text()
  if (!orsResponse.ok) {
    return json(
      {
        error: "Route ETA unavailable",
        status: orsResponse.status,
        detail: safeDetail(orsText),
      },
      502,
    )
  }

  const orsJson = JSON.parse(orsText)
  const summary = orsJson?.routes?.[0]?.summary
  if (!summary) {
    return json({ error: "No route found" }, 404)
  }

  return json({
    distanceKm: roundOne(summary.distance / 1000),
    etaMinutes: Math.max(1, Math.ceil(summary.duration / 60)),
    source: `openrouteservice ${mode}`,
    approximate: false,
  })
})

function validateCoordinates(body: RouteEtaRequest): string | null {
  const values = [body.startLat, body.startLng, body.endLat, body.endLng]
  if (values.some((value) => typeof value !== "number" || !Number.isFinite(value))) {
    return "startLat, startLng, endLat, and endLng are required numbers"
  }
  if (!inRange(body.startLat!, -90, 90) || !inRange(body.endLat!, -90, 90)) {
    return "Latitude out of range"
  }
  if (!inRange(body.startLng!, -180, 180) || !inRange(body.endLng!, -180, 180)) {
    return "Longitude out of range"
  }
  return null
}

function inRange(value: number, min: number, max: number): boolean {
  return value >= min && value <= max
}

function roundOne(value: number): number {
  return Math.round(value * 10) / 10
}

function safeDetail(text: string): string {
  return text.slice(0, 240)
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
