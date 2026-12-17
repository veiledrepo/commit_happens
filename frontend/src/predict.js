const SAFETY_DAYS = 3 // extra stock to keep beyond the supplier lead time
const DELAY_DAYS = 2 // added to lead time while any shipment is delayed

// Weighted moving average: recent days count more than older days.
export function forecastDailyUse(history) {
  const weights = history.map((_, i) => i + 1)
  const total = history.reduce((sum, used, i) => sum + used * weights[i], 0)
  return total / weights.reduce((a, b) => a + b, 0)
}

export function predict(item, hasDelays) {
  const dailyUse = forecastDailyUse(item.history)
  const leadDays = item.leadDays + (hasDelays ? DELAY_DAYS : 0)
  const daysLeft = dailyUse > 0 ? item.stock / dailyUse : Infinity
  const target = Math.ceil(dailyUse * (leadDays + SAFETY_DAYS))
  const risk = daysLeft <= leadDays ? 'Critical' : item.stock < target ? 'Low' : 'OK'
  // Order enough to cover lead time, safety days and one more week.
  const reorder = risk === 'OK' ? 0 : Math.ceil(dailyUse * (leadDays + SAFETY_DAYS + 7) - item.stock)
  return { ...item, dailyUse, leadDays, daysLeft, risk, reorder }
}