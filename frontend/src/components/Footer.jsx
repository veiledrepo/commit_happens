import { USE_MOCK, API_URL } from "../services/http.js";

const REPO = "https://github.com/veiledrepo/commit_happens";

export default function Footer() {
  return (
    <footer className="site-footer">
      <div className="bar">
        <span>Team Commit Happens · Branch Wars: Code Edition · Path 4</span>
        <span className="muted">
          {USE_MOCK ? "Demo mode: data resets when the page reloads" : `Data from ${API_URL}`}
        </span>
        <a href={REPO} target="_blank" rel="noreferrer">GitHub repository</a>
      </div>
    </footer>
  );
}
