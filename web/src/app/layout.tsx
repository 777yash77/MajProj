import "./globals.css";
import "./arena.css";
import { AuthProvider } from "@/lib/auth";
import { Nav, Workspace } from "@/components/Nav";
export const metadata = {
  title: "PlayGrid · Coimbatore sports",
  description: "Find local games, reserve a pitch and follow district teams.",
};
export default function Layout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" suppressHydrationWarning>
      <head>
        <script
          dangerouslySetInnerHTML={{
            __html:
              "try{document.documentElement.dataset.theme=localStorage.getItem('pg-theme')||'light'}catch{}",
          }}
        />
      </head>
      <body>
        <a className="skip btn" href="#main">
          Skip to content
        </a>
        <AuthProvider>
          <Nav />
          <main id="main" className="wrap">
            <Workspace>{children}</Workspace>
          </main>
        </AuthProvider>
        <footer className="wrap between">
          <strong>PlayGrid · Coimbatore</strong>
          <span>
            Adult pilot · Demo venues and teams · Indian Standard Time · Direct
            UPI coordination only
          </span>
        </footer>
      </body>
    </html>
  );
}
