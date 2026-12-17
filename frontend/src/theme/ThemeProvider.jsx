/* eslint-disable react-refresh/only-export-components */
import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { resolveTheme } from "./resolveTheme.js";

const KEY = "theme";
const Ctx = createContext({ theme: "light", toggle: () => {} });
export const useTheme = () => useContext(Ctx);

const read = () => { try { return localStorage.getItem(KEY); } catch { return null; } };

export function ThemeProvider({ children }) {
  const [theme, setTheme] = useState(() => resolveTheme(read(), window.matchMedia?.("(prefers-color-scheme: dark)").matches));
  useEffect(() => { document.documentElement.dataset.theme = theme; }, [theme]);
  const toggle = useCallback(() => setTheme((t) => {
    const next = t === "dark" ? "light" : "dark";
    try { localStorage.setItem(KEY, next); } catch { /* storage blocked: keep in memory */ }
    return next;
  }), []);
  return <Ctx.Provider value={{ theme, toggle }}>{children}</Ctx.Provider>;
}
