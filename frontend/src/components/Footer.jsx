import { USE_MOCK, API_URL } from "../services/http.js";

const REPO = "https://github.com/veiledrepo/commit_happens";

export default function Footer() {
  return (
    <footer className="site-footer">
      <span>© {new Date().getFullYear()} Dunder Mifflin Supply Chain · B2B office supplies</span>
      <span className="muted">{USE_MOCK ? "Demo mode: data resets on reload" : `Connected to ${API_URL}`}</span>
      <a href={REPO} target="_blank" rel="noreferrer">GitHub repository</a>
    </footer>
  );
}
