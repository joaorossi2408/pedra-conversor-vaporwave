import { useEffect, useState } from 'react';
import { Navbar, type ThemeMode } from './shared/components/Navbar';
import { ConverterPortal } from './tools/media/components/ConverterPortal';

const STORAGE_KEY = 'pedra-media-theme';

function getInitialTheme(): ThemeMode {
  const saved = window.localStorage.getItem(STORAGE_KEY);
  return saved === 'twilight' ? 'twilight' : 'day';
}

export function App() {
  const [theme, setTheme] = useState<ThemeMode>(getInitialTheme);

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
    window.localStorage.setItem(STORAGE_KEY, theme);
  }, [theme]);

  const toggleTheme = () => {
    setTheme((prev) => (prev === 'day' ? 'twilight' : 'day'));
  };

  return (
    <>
      {/* Camada visual isolada para futuras animações e elementos decorativos */}
      <div className="ambient-stage" aria-hidden="true">
        <div className="ambient-orb ambient-orb--left" />
        <div className="ambient-orb ambient-orb--right" />
        <div className="ambient-horizon" />
        <div className="ambient-grid" />
      </div>

      <div className="app-shell">
        <Navbar theme={theme} onToggleTheme={toggleTheme} />

        <main className="container" id="conversor">
          <header className="hero">
            <div className="hero-eyebrow">
              <span>MP3 & MP4 sem recodificação</span>
              <span>·</span>
              <span>Máx. 30 min · Efêmero</span>
            </div>
            <h1 className="hero-title">Converta mídia da web com leveza e nostalgia</h1>
            <p className="hero-subtitle">
              Cole um link do YouTube, visualize os detalhes antes de converter e acompanhe o
              processamento em tempo real via streaming.
            </p>
          </header>

          <ConverterPortal />
        </main>

        <footer className="footer">
          Pedra Media · Hub de utilidades gratuitas · Java 25 + React
        </footer>
      </div>
    </>
  );
}

export default App;