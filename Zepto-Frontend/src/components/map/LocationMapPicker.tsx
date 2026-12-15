import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useRef, useState } from 'react';
import {
  DEFAULT_CENTER,
  getCurrentPosition,
  MAP_ATTRIBUTION,
  MAP_TILE_URL,
  reverseGeocode,
  searchPlaces,
  type GeoAddress,
} from '@/lib/geo';
import { Icon } from '@/components/Icon';
import { Button } from '@/components/ui';

const PIN_ICON = L.divIcon({
  className: 'zepto-map-pin-wrap',
  html: '<span class="zepto-map-pin" aria-hidden="true"></span>',
  iconSize: [28, 36],
  iconAnchor: [14, 34],
});

interface LocationMapPickerProps {
  latitude?: number | undefined;
  longitude?: number | undefined;
  onSelect: (geo: GeoAddress) => void;
}

/**
 * Interactive Leaflet map for dropping a delivery pin, searching a place, or using browser GPS.
 * Calls {@code onSelect} with reverse-geocoded street/city/state/pincode and coordinates.
 */
export function LocationMapPicker({ latitude, longitude, onSelect }: LocationMapPickerProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const markerRef = useRef<L.Marker | null>(null);
  const onSelectRef = useRef(onSelect);
  useEffect(() => {
    onSelectRef.current = onSelect;
  }, [onSelect]);

  const [query, setQuery] = useState('');
  const [results, setResults] = useState<GeoAddress[]>([]);
  const [busy, setBusy] = useState(false);
  const [status, setStatus] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const movePinAndLookup = async (lat: number, lng: number, zoom = 16) => {
    mapRef.current?.setView([lat, lng], zoom, { animate: true });
    markerRef.current?.setLatLng([lat, lng]);
    setBusy(true);
    setError(null);
    setStatus('Finding address for pinned location…');
    try {
      const geo = await reverseGeocode(lat, lng);
      onSelectRef.current(geo);
      setStatus(geo.displayName || `Pinned at ${lat.toFixed(4)}, ${lng.toFixed(4)}`);
    } catch {
      onSelectRef.current({
        lat,
        lng,
        displayName: '',
        street: '',
        city: '',
        state: '',
        pincode: '',
      });
      setStatus(`Pinned at ${lat.toFixed(4)}, ${lng.toFixed(4)} — fill remaining fields below.`);
    } finally {
      setBusy(false);
    }
  };

  useEffect(() => {
    const el = containerRef.current;
    if (!el || mapRef.current) {
      return;
    }
    const startLat = latitude ?? DEFAULT_CENTER[0];
    const startLng = longitude ?? DEFAULT_CENTER[1];
    try {
      const map = L.map(el, { zoomControl: true }).setView(
        [startLat, startLng],
        latitude !== undefined ? 16 : 12,
      );
      L.tileLayer(MAP_TILE_URL, { attribution: MAP_ATTRIBUTION, maxZoom: 19 }).addTo(map);
      const marker = L.marker([startLat, startLng], { draggable: true, icon: PIN_ICON }).addTo(map);

      map.on('click', (e: L.LeafletMouseEvent) => {
        void movePinAndLookup(
          Number(e.latlng.lat.toFixed(7)),
          Number(e.latlng.lng.toFixed(7)),
          Math.max(map.getZoom(), 15),
        );
      });
      marker.on('dragend', () => {
        const pos = marker.getLatLng();
        void movePinAndLookup(
          Number(pos.lat.toFixed(7)),
          Number(pos.lng.toFixed(7)),
          Math.max(map.getZoom(), 15),
        );
      });

      mapRef.current = map;
      markerRef.current = marker;
    } catch {
      // Non-browser environments (e.g. jsdom unit tests) skip tile rendering cleanly.
    }
    return () => {
      mapRef.current?.remove();
      mapRef.current = null;
      markerRef.current = null;
    };
  }, [latitude, longitude]);

  const onSearch = async () => {
    if (query.trim().length < 3) {
      setError('Enter at least 3 characters to search a location.');
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const matches = await searchPlaces(query);
      setResults(matches);
      if (matches.length === 0) {
        setError('No matching locations found. Try a nearby area or tap on the map.');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Location search failed');
    } finally {
      setBusy(false);
    }
  };

  const onLocateMe = async () => {
    setBusy(true);
    setError(null);
    setStatus('Detecting your GPS location…');
    try {
      const pos = await getCurrentPosition();
      await movePinAndLookup(pos.lat, pos.lng, 16);
    } catch (err) {
      setStatus(null);
      setError(err instanceof Error ? err.message : 'Could not detect location');
      setBusy(false);
    }
  };

  return (
    <div className="map-picker">
      <div className="map-picker-bar">
        <div className="map-search-box">
          <label htmlFor="map-place-search" className="sr-only">
            Search area or landmark
          </label>
          <input
            id="map-place-search"
            type="search"
            placeholder="Search area, street or landmark…"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
            }}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                e.preventDefault();
                void onSearch();
              }
            }}
          />
          <Button
            type="button"
            variant="secondary"
            className="btn-sm"
            disabled={busy}
            onClick={() => {
              void onSearch();
            }}
          >
            Find
          </Button>
        </div>
        <Button
          type="button"
          variant="ghost"
          className="btn-sm locate-btn"
          disabled={busy}
          onClick={() => {
            void onLocateMe();
          }}
        >
          <Icon name="pin" size={15} /> Use current location
        </Button>
      </div>
      {results.length > 0 ? (
        <ul className="map-results" aria-label="Matching places">
          {results.map((r) => (
            <li key={`${String(r.lat)}-${String(r.lng)}`}>
              <button
                type="button"
                onClick={() => {
                  setResults([]);
                  setQuery('');
                  mapRef.current?.setView([r.lat, r.lng], 16, { animate: true });
                  markerRef.current?.setLatLng([r.lat, r.lng]);
                  onSelect(r);
                  setStatus(r.displayName);
                }}
              >
                <Icon name="pin" size={14} />
                <span>{r.displayName}</span>
              </button>
            </li>
          ))}
        </ul>
      ) : null}
      <div
        ref={containerRef}
        className="map-canvas"
        role="region"
        aria-label="Interactive delivery location map. Click or drag the pin to set your address."
      />
      <p className="muted small map-hint">
        {error ? (
          <span className="field-error">{error}</span>
        ) : (
          (status ?? 'Tap anywhere on the map or drag the pin to auto-fill your address.')
        )}
      </p>
    </div>
  );
}
