import { useEffect, useState } from 'react'
import { getShipments, STAGES } from './api'
import MapView from './MapView'
import Inventory from './Inventory'
import './App.css'

export default function App() {
  const [shipments, setShipments] = useState([])
  const [query, setQuery] = useState('')
  const [error, setError] = useState('')

  // Poll every 3 seconds; wait for each request before scheduling the next.
  useEffect(() => {
    let timer
    let stopped = false
    async function load() {
      try {
        const data = await getShipments()
        if (stopped) return
        setShipments(data)
        setError('')
      } catch (e) {
        if (!stopped) setError(e.message)
      }
      if (!stopped) timer = setTimeout(load, 3000)
    }
    load()
    return () => {
      stopped = true
      clearTimeout(timer)
    }
  }, [])

  const q = query.toLowerCase()
  const visible = shipments.filter((s) =>
    `${s.id} ${s.customer} ${s.destination}`.toLowerCase().includes(q),
  )
  const delivered = shipments.filter((s) => s.status === 'Delivered').length
  const delayed = shipments.filter((s) => s.delayed).length

  return (
    <main>
      <h1>Dunder Mifflin Shipment Tracker</h1>
      {error && <p className="error">Can't reach server: {error}. Retrying…</p>}

      <div className="stats">
        <div><b>{shipments.length}</b>Total</div>
        <div><b>{shipments.length - delivered}</b>Active</div>
        <div><b>{delayed}</b>Delayed</div>
        <div><b>{delivered}</b>Delivered</div>
      </div>

      <MapView shipments={visible} />

      <input
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder="Search by ID, customer or city"
      />

      {visible.map((s) => (
        <article key={s.id} className={s.delayed ? 'delayed' : ''}>
          <header>
            <strong>{s.id} · {s.customer}</strong>
            <span>{s.delayed ? 'Delayed' : s.status}</span>
          </header>
          <p>
            To {s.destination} · Updated {new Date(s.updatedAt).toLocaleTimeString()}
          </p>
          <ol>
            {STAGES.map((stage, i) => (
              <li key={stage} className={i <= STAGES.indexOf(s.status) ? 'done' : ''}>
                {stage}
              </li>
            ))}
          </ol>
        </article>
      ))}
      <Inventory hasDelays={delayed > 0} />
    </main>
  )
}