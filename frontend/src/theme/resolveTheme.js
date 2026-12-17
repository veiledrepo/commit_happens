// Saved choice wins; first-time visitors get their system preference.
export const resolveTheme = (stored, prefersDark) => (stored === "light" || stored === "dark" ? stored : prefersDark ? "dark" : "light");
