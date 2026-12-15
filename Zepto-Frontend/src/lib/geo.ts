/** Free OpenStreetMap Nominatim geocoding and browser GPS helpers. */

export interface GeoAddress {
  lat: number;
  lng: number;
  displayName: string;
  street: string;
  city: string;
  state: string;
  pincode: string;
}

interface NominatimAddress {
  road?: string;
  pedestrian?: string;
  neighbourhood?: string;
  suburb?: string;
  city_district?: string;
  city?: string;
  town?: string;
  village?: string;
  state_district?: string;
  county?: string;
  state?: string;
  postcode?: string;
}

interface NominatimResult {
  lat: string;
  lon: string;
  display_name?: string;
  address?: NominatimAddress;
}

/** Default map center (Bengaluru) when no coordinates are selected yet. */
export const DEFAULT_CENTER: readonly [number, number] = [12.9716, 77.5946];

/** Clean Carto Voyager tile layer (free, no API key required). */
export const MAP_TILE_URL =
  'https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png';
export const MAP_ATTRIBUTION =
  '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> &copy; <a href="https://carto.com/">CARTO</a>';

function parseNominatim(item: NominatimResult): GeoAddress {
  const a = item.address ?? {};
  const streetParts = [a.road ?? a.pedestrian, a.neighbourhood ?? a.suburb].filter(Boolean);
  const rawPin = (a.postcode ?? '').replace(/\D/g, '');
  return {
    lat: Number(Number(item.lat).toFixed(7)),
    lng: Number(Number(item.lon).toFixed(7)),
    displayName: item.display_name ?? '',
    street: streetParts.join(', '),
    city: a.city ?? a.town ?? a.village ?? a.state_district ?? a.county ?? '',
    state: a.state ?? '',
    pincode: rawPin.length === 6 ? rawPin : '',
  };
}

/** Reverse-geocodes GPS coordinates into structured Indian address fields. */
export async function reverseGeocode(lat: number, lng: number): Promise<GeoAddress> {
  const url = `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${String(lat)}&lon=${String(lng)}&addressdetails=1`;
  const res = await fetch(url, { headers: { Accept: 'application/json' } });
  if (!res.ok) {
    throw new Error('Could not look up that location');
  }
  const data = (await res.json()) as NominatimResult;
  return parseNominatim(data);
}

/** Searches places in India via Nominatim for map autocomplete. */
export async function searchPlaces(query: string): Promise<GeoAddress[]> {
  const trimmed = query.trim();
  if (trimmed.length < 3) {
    return [];
  }
  const url = `https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&countrycodes=in&limit=5&q=${encodeURIComponent(trimmed)}`;
  const res = await fetch(url, { headers: { Accept: 'application/json' } });
  if (!res.ok) {
    throw new Error('Location search is temporarily unavailable');
  }
  const data = (await res.json()) as NominatimResult[];
  return data.map(parseNominatim);
}

/** Reads the browser's current GPS coordinates. */
export function getCurrentPosition(): Promise<{ lat: number; lng: number }> {
  return new Promise((resolve, reject) => {
    if (typeof navigator === 'undefined' || !('geolocation' in navigator)) {
      reject(new Error('Location access is not supported in this browser'));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        resolve({
          lat: Number(pos.coords.latitude.toFixed(7)),
          lng: Number(pos.coords.longitude.toFixed(7)),
        });
      },
      (err) => {
        if (err.code === err.PERMISSION_DENIED) {
          reject(
            new Error('Location permission was denied. You can still pin your address on the map.'),
          );
        } else {
          reject(new Error('Could not detect your location. Try searching or tapping on the map.'));
        }
      },
      { enableHighAccuracy: true, timeout: 10_000, maximumAge: 60_000 },
    );
  });
}
