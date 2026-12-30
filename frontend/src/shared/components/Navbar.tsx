import { useEffect, useRef, useState } from 'react';

export type ThemeMode = 'day' | 'twilight';

interface NavbarProps {
  theme: ThemeMode;
  onToggleTheme: () => void;
}

export function Navbar({ theme, onToggleTheme }: NavbarProps) {
  const [hubOpen, setHubOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const handleOutside = (event: MouseEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setHubOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, []);

  return (
    <div className="navbar-wrap">
      <nav className="navbar" aria-label="Navegação principal">
        <a className="brand" href="#conversor">
          <span className="brand-orb" aria-hidden="true">
            PM
          </span>
          <span className="brand-name">Pedra Media</span>
          <span className="brand-tag">v0.1 · 90s/XP</span>
        </a>

        <div className="nav-actions">
          <div className="hub-dropdown-wrap" ref={dropdownRef}>
            <button
              type="button"
              className="nav-btn"
              aria-expanded={hubOpen}
              onClick={() => setHubOpen((prev) => !prev)}
            >
              Ferramentas {hubOpen ? '▴' : '▾'}
            </button>

            {hubOpen && (
              <div className="hub-dropdown" role="menu">
                <button
                  type="button"
                  role="menuitem"
                  className="hub-item hub-item--active"
                  onClick={() => setHubOpen(false)}
                >
                  <span>Conversor YouTube</span>
                  <span className="hub-pill">ATIVO</span>
                </button>
                <button type="button" role="menuitem" className="hub-item" disabled>
                  <span>Compressor de Imagem</span>
                  <span className="hub-pill">EM BREVE</span>
                </button>
                <button type="button" role="menuitem" className="hub-item" disabled>
                  <span>Extrator de Paleta</span>
                  <span className="hub-pill">EM BREVE</span>
                </button>
              </div>
            )}
          </div>

          <button
            type="button"
            className="nav-btn"
            onClick={onToggleTheme}
            title="Alternar tema Dia Solar / Twilight"
          >
            {theme === 'day' ? '☀ Dia Solar' : '☾ Twilight'}
          </button>
        </div>
      </nav>
    </div>
  );
}