import type { ReactNode } from 'react';

interface XpWindowProps {
  title: string;
  iconText?: string;
  statusLeft?: ReactNode;
  statusRight?: ReactNode;
  children: ReactNode;
}

export function XpWindow({
  title,
  iconText = 'P',
  statusLeft,
  statusRight,
  children
}: XpWindowProps) {
  return (
    <section className="xp-window" aria-label={title}>
      <header className="xp-titlebar">
        <div className="xp-titlebar-left">
          <span className="xp-app-icon" aria-hidden="true">
            {iconText}
          </span>
          <span className="xp-title">{title}</span>
        </div>

        <div className="xp-controls" aria-hidden="true">
          <span className="xp-ctrl">_</span>
          <span className="xp-ctrl">□</span>
          <span className="xp-ctrl xp-ctrl--close">×</span>
        </div>
      </header>

      <div className="xp-body">{children}</div>

      {(statusLeft || statusRight) && (
        <footer className="xp-statusbar">
          <div>{statusLeft}</div>
          <div>{statusRight}</div>
        </footer>
      )}
    </section>
  );
}