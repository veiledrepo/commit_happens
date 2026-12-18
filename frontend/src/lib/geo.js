// Pure geometry helpers for moving a truck along a road polyline. Points are [lat, lng].
const R = 6371000;
const rad = (d) => (d * Math.PI) / 180;

export function distance([la1, lo1], [la2, lo2]) {
  const a = Math.sin(rad(la2 - la1) / 2) ** 2 + Math.cos(rad(la1)) * Math.cos(rad(la2)) * Math.sin(rad(lo2 - lo1) / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(a));
}
// Compass heading in degrees (0 = north) from a to b.
export function bearing([la1, lo1], [la2, lo2]) {
  const y = Math.sin(rad(lo2 - lo1)) * Math.cos(rad(la2));
  const x = Math.cos(rad(la1)) * Math.sin(rad(la2)) - Math.sin(rad(la1)) * Math.cos(rad(la2)) * Math.cos(rad(lo2 - lo1));
  return (Math.atan2(y, x) * 180 / Math.PI + 360) % 360;
}
// Pre-computes cumulative distance so any point on the road can be found by distance travelled.
export function buildRoute(pts) {
  const cum = [0];
  for (let i = 1; i < pts.length; i++) cum.push(cum[i - 1] + distance(pts[i - 1], pts[i]));
  return { pts, cum, total: cum[cum.length - 1] };
}
// Position, heading and segment index after travelling `d` metres. Interpolates inside a
// segment, so a long straight highway still moves smoothly (no need to densify first).
export function pointAt(route, d) {
  const { pts, cum, total } = route;
  const dist = Math.min(Math.max(d, 0), total);
  let lo = 0, hi = cum.length - 1;
  while (hi - lo > 1) { const mid = (lo + hi) >> 1; if (cum[mid] <= dist) lo = mid; else hi = mid; }
  const f = (dist - cum[lo]) / (cum[hi] - cum[lo] || 1);
  const [a, b] = [pts[lo], pts[hi]];
  return { lat: a[0] + (b[0] - a[0]) * f, lng: a[1] + (b[1] - a[1]) * f, heading: bearing(a, b), index: lo };
}
