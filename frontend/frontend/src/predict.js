// Weighted moving average: recent days count more than older days.
export function forecastDailyUse(history) {
  const total = history.reduce((sum, used, i) => sum + used * (i + 1), 0)
  return total / ((history.length * (history.length + 1)) / 2)
}
