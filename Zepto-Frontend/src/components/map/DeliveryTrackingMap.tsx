import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useRef } from 'react';
import type { DeliveryStatus } from '@/api/types';
import { MAP_ATTRIBUTION, MAP_TILE_URL } from '@/lib/geo';

const DEST_ICON = L.divIcon({
  className: 'zepto-map-pin-wrap',
  html: '<span class="zepto-map-pin" aria-hidden="true"></span>',
  iconSize: [28, 36],
  iconAnchor: [14, 34],
});

const RIDER_ICON = L.divIcon({
  className: 'zepto-rider-pin-wrap',
  html: '<span class="zepto-rider-pin" aria-hidden="true">🛵</span>',
  iconSize: [34, 34],
  iconAnchor: [17, 17],
});

interface DeliveryTrackingMapProps {
  latitude: number;
  longitude: number;
  status: DeliveryStatus;
  addressLabel: string;
}

/**
 * Interactive delivery tracking map showing the customer's pinned drop-off location and
 * active delivery route when a partner is assigned or on the way.
 */
export function DeliveryTrackingMap({
  latitude,
  longitude,
  status,
  addressLabel,
}: DeliveryTrackingMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    const el = containerRef.current;
    if (!el) {
      return;
    }
    let map: L.Map | null = null;
    try {
      map = L.map(el, { zoomControl: true, scrollWheelZoom: false }).setView(
        [latitude, longitude],
        15,
      );
      L.tileLayer(MAP_TILE_URL, { attribution: MAP_ATTRIBUTION, maxZoom: 19 }).addTo(map);

      const dest: L.LatLngExpression = [latitude, longitude];
      L.marker(dest, { icon: DEST_ICON }).addTo(map).bindPopup(addressLabel);

      if (status === 'ASSIGNED' || status === 'PICKED_UP') {
        const offset = status === 'PICKED_UP' ? 0.0045 : 0.01;
        const rider: L.LatLngExpression = [latitude - offset, longitude - offset * 0.8];
        L.marker(rider, { icon: RIDER_ICON })
          .addTo(map)
          .bindPopup(
            status === 'PICKED_UP' ? 'Delivery partner is on the way' : 'Partner assigned',
          );
        L.polyline([rider, dest], {
          color: '#55149e',
          weight: 4,
          dashArray: '8 8',
          opacity: 0.85,
        }).addTo(map);
        map.fitBounds(L.latLngBounds([rider, dest]), { padding: [36, 36] });
      }
    } catch {
      // Non-browser environments (e.g. jsdom) skip tile rendering cleanly.
    }
    return () => {
      map?.remove();
    };
  }, [latitude, longitude, status, addressLabel]);

  return (
    <div
      ref={containerRef}
      className="tracking-map-canvas"
      role="region"
      aria-label="Live delivery tracking map"
    />
  );
}
