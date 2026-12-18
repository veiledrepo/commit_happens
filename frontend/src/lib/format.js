const HOUR = 3600 * 1000;

const span = (hours) => {
  if (hours < 48) return `${hours} h`;
  const d = Math.floor(hours / 24);
  const h = hours % 24;
  return h ? `${d} d ${h} h` : `${d} d`;
};

// "in 14 h", "3 h ago", "in 2 d 4 h". `now` is passed in so render stays pure.
export function fromNow(isoDate, now) {
  if (!isoDate) return null;
  const hours = Math.round((new Date(isoDate).getTime() - now) / HOUR);
  if (hours === 0) return new Date(isoDate).getTime() > now ? "within the hour" : "just now";
  return hours > 0 ? `in ${span(hours)}` : `${span(-hours)} ago`;
}

export const isOverdue = (s, now) =>
  s.status !== "DELIVERED" && s.expectedDeliveryAt != null && new Date(s.expectedDeliveryAt).getTime() < now;

export const fmt = (n) => Math.round(n).toLocaleString("en-IN");
