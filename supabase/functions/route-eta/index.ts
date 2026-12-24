type RouteEtaRequest = {
  destinationName?: string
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
  const supabaseUrl = Deno.env.get("SUPABASE_URL")
  const supabaseAnonKey = Deno.env.get("SUPABASE_ANON_KEY")
  const authorization = req.headers.get("Authorization") ?? ""
  if (!apiKey) {
    return json({ error: "Routing service is not configured" }, 503)
  }
  if (!supabaseUrl || !supabaseAnonKey) {
    return json({ error: "Supabase function environment is not configured" }, 503)
  }

  let body: RouteEtaRequest
  try {
    body = (await req.json()) ?? {}
  } catch {
    return json({ error: "Invalid JSON body" }, 400)
  }

  const validationError = validateCoordinates(body)
  if (validationError) {
    return json({ error: validationError }, 400)
  }

  const mode = body.mode === "foot-walking" ? "foot-walking" : "driving-car"
  const destinationName = sanitizeDestinationName(body.destinationName)

  try {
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
        geometry: true,
        preference: "recommended",
      }),
    })

    const orsText = await orsResponse.text()
    if (!orsResponse.ok) {
      const detail = safeDetail(orsText)
      await logEta(supabaseUrl, supabaseAnonKey, authorization, {
        destinationName,
        body,
        status: "failed",
        source: `openrouteservice ${mode}`,
        errorMessage: `HTTP ${orsResponse.status}: ${detail}`,
      })
      return json(
        {
          error: "Route ETA unavailable",
          status: orsResponse.status,
          detail,
        },
        502,
      )
    }

    const orsJson = JSON.parse(orsText)
    const summary = orsJson?.features?.[0]?.properties?.summary ?? orsJson?.routes?.[0]?.summary
    if (!summary) {
      await logEta(supabaseUrl, supabaseAnonKey, authorization, {
        destinationName,
        body,
        status: "failed",
        source: `openrouteservice ${mode}`,
        errorMessage: "No route found",
      })
      return json({ error: "No route found" }, 404)
    }

    const distanceKm = roundOne(summary.distance / 1000)
    const etaMinutes = Math.max(1, Math.ceil(summary.duration / 60))
    const source = `openrouteservice ${mode}`
    const routeCoordinates = extractRouteCoordinates(orsJson)
    await logEta(supabaseUrl, supabaseAnonKey, authorization, {
      destinationName,
      body,
      status: "calculated",
      distanceKm,
      etaMinutes,
      source,
    })

    return json({
      distanceKm,
      etaMinutes,
      source,
      approximate: false,
      routeCoordinates,
    })
  } catch (error) {
    const message = error instanceof Error ? error.message : "Route ETA unavailable"
    await logEta(supabaseUrl, supabaseAnonKey, authorization, {
      destinationName,
      body,
      status: "failed",
      source: `openrouteservice ${mode}`,
      errorMessage: message,
    })
    return json(
      {
        error: "Route ETA unavailable",
        detail: safeDetail(message),
      },
      502,
    )
  }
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

// The app asks for a new ETA as the user moves, so exact coordinates here would
// add up to a movement history. Two decimals is roughly one kilometre.
function coarse(value: number): number {
  return Math.round(value * 100) / 100
}

function sanitizeDestinationName(name: unknown): string {
  const trimmed = typeof name === "string" ? name.trim() : ""
  return trimmed.length > 0 ? trimmed.slice(0, 120) : "Selected destination"
}

function safeDetail(text: string): string {
  return text.slice(0, 240)
}

function extractRouteCoordinates(orsJson: any): Array<{ latitude: number; longitude: number }> {
  const geometry = orsJson?.features?.[0]?.geometry ?? orsJson?.routes?.[0]?.geometry
  if (typeof geometry === "string") {
    return decodePolyline(geometry)
  }
  const coordinates = geometry?.coordinates
  if (!Array.isArray(coordinates)) return []
  return coordinates
    .map((coordinate: any) => {
      if (!Array.isArray(coordinate) || coordinate.length < 2) return null
      const longitude = Number(coordinate[0])
      const latitude = Number(coordinate[1])
      if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) return null
      return { latitude, longitude }
    })
    .filter(Boolean)
}

function decodePolyline(encoded: string): Array<{ latitude: number; longitude: number }> {
  const coordinates: Array<{ latitude: number; longitude: number }> = []
  let index = 0
  let latitude = 0
  let longitude = 0

  while (index < encoded.length) {
    const latResult = decodePolylineValue(encoded, index)
    index = latResult.nextIndex
    latitude += latResult.value

    const lngResult = decodePolylineValue(encoded, index)
    index = lngResult.nextIndex
    longitude += lngResult.value

    coordinates.push({
      latitude: latitude / 1e5,
      longitude: longitude / 1e5,
    })
  }

  return coordinates
}

function decodePolylineValue(encoded: string, startIndex: number): { value: number; nextIndex: number } {
  let result = 0
  let shift = 0
  let index = startIndex
  let byte: number

  do {
    byte = encoded.charCodeAt(index++) - 63
    result |= (byte & 0x1f) << shift
    shift += 5
  } while (byte >= 0x20 && index < encoded.length)

  const value = (result & 1) !== 0 ? ~(result >> 1) : result >> 1
  return { value, nextIndex: index }
}

async function logEta(
  supabaseUrl: string,
  supabaseAnonKey: string,
  authorization: string,
  params: {
    destinationName: string
    body: RouteEtaRequest
    status: "calculated" | "failed"
    source: string
    distanceKm?: number
    etaMinutes?: number
    errorMessage?: string
  },
): Promise<void> {
  if (!authorization.startsWith("Bearer ")) return

  // Diagnostics only: a failed log write must not cost the user their route.
  try {
    await writeEtaLog(supabaseUrl, supabaseAnonKey, authorization, params)
  } catch (error) {
    console.error("route_eta_logs write failed:", error instanceof Error ? error.message : "unknown error")
  }
}

async function writeEtaLog(
  supabaseUrl: string,
  supabaseAnonKey: string,
  authorization: string,
  params: Parameters<typeof logEta>[3],
): Promise<void> {
  const userResponse = await fetch(`${supabaseUrl}/auth/v1/user`, {
    headers: {
      "apikey": supabaseAnonKey,
      "Authorization": authorization,
    },
  })
  if (!userResponse.ok) return
  const user = await userResponse.json()
  const userId = user?.id
  if (!userId) return

  const payload = {
    user_id: userId,
    destination_name: params.destinationName,
    start_lat: coarse(params.body.startLat!),
    start_lng: coarse(params.body.startLng!),
    end_lat: coarse(params.body.endLat!),
    end_lng: coarse(params.body.endLng!),
    distance_km: params.distanceKm ?? null,
    eta_minutes: params.etaMinutes ?? null,
    source: params.source,
    status: params.status,
    error_message: params.errorMessage?.slice(0, 240) ?? null,
  }

  await fetch(`${supabaseUrl}/rest/v1/route_eta_logs`, {
    method: "POST",
    headers: {
      "apikey": supabaseAnonKey,
      "Authorization": authorization,
      "Content-Type": "application/json",
      "Prefer": "return=minimal",
    },
    body: JSON.stringify(payload),
  })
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
