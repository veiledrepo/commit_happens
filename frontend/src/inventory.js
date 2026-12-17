import { useState } from 'react'
import { predict } from './predict'

// history = reams used on each of the last 7 days, oldest first
const START = [
  { name: 'A4 Copy Paper', stock: 120, leadDays: 3, history: [30, 32, 35, 34, 38, 40, 42] },
  { name: 'Legal Pads', stock: 200, leadDays: 4, history: [18, 20, 17, 22, 21, 19, 23] },
  { name: 'Cardstock', stock: 300, leadDays: 5, history: [12, 10, 11, 13, 12, 11, 12] },
  { name: 'Envelopes', stock: 90, leadDays: 2, history: [15, 16, 18, 17, 20, 22, 21] },
]

export default function Inventory({ hasDelays }) {
  const [items, setItems] = useState(START)
  const [day, setDay] = useState(0)
  const rows = items.map((item) => predict(item, hasDelays)).sort((a, b) => a.daysLeft - b.daysLeft)

  function nextDay() {
    setDay(day + 1)
    setItems(
      items.map((item) => {
        const last = item.history[item.history.length - 1]
        const used = Math.min(item.stock, Math.round(last * (0.85 + Math.random() * 0.3)))
        return { ...item, stock: item.stock - used, history: [...item.history.slice(1), used] }
      }),
    )
  }

  function restock(name, amount) {
    setItems(items.map((i) => (i.name === name ? { ...i, stock: i.stock + amount } : i)))
  }

  return (
    <section>
      <h2>Inventory Predictor</h2>
      <p>
        Day {day} <button onClick={nextDay}>Simulate next day</button>
        {hasDelays && <span className="error"> Delayed shipments: lead times extended.</span>}
      </p>
      <table>
        <thead>
          <tr>
            <th>Item</th><th>Stock</th><th>Use/day</th><th>Days left</th><th>Risk</th><th>Restock</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.name} className={r.risk}>
              <td>{r.name}</td>
              <td>{r.stock}</td>
              <td>{r.dailyUse.toFixed(1)}</td>
              <td>{Number.isFinite(r.daysLeft) ? r.daysLeft.toFixed(1) : '-'}</td>
              <td>{r.risk}</td>
              <td>
                {r.reorder > 0 ? (
                  <button onClick={() => restock(r.name, r.reorder)}>Order {r.reorder}</button>
                ) : '-'}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  )
}