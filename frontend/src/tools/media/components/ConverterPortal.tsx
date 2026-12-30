import { useEffect, useRef, useState, type FormEvent } from 'react';
import { API_BASE_URL, ApiError, buildApiUrl } from '../../../shared/api/apiClient';
import { XpWindow } from '../../../shared/components/XpWindow';
import {
  createMediaJob,
  getMediaJobStatus,
  inspectMedia,
  subscribeJobEvents
} from '../api/mediaApi';
import {
  isTerminalStatus,
  type InspectMediaResponse,
  type JobStatus,
  type JobStatusResponse,
  type MediaFormat,
  type MediaQuality
} from '../types';

const QUALITY_LABELS: Record<MediaFormat, Record<MediaQuality, string>> = {
  MP4: { LOW: '480p', MEDIUM: '720p', HIGH: '1080p' },
  MP3: { LOW: '128k', MEDIUM: '192k', HIGH: '320k' }
};

const STATUS_LABELS: Record<JobStatus, string> = {
  QUEUED: 'NA FILA',
  DOWNLOADING: 'BAIXANDO STREAM',
  CONVERTING: 'CONVERTENDO / REMUX',
  READY: 'ARQUIVO PRONTO',
  FAILED: 'FALHA NA CONVERSÃO',
  EXPIRED: 'ARQUIVO EXPIRADO'
};

function formatDuration(seconds: number): string {
  const mins = Math.floor(seconds / 60);
  const secs = seconds % 60;
  return `${mins}:${String(secs).padStart(2, '0')}`;
}

function formatCountdown(expiresAtIso: string | null, nowMs: number): string {
  if (!expiresAtIso) return '—';
  const remainingSec = Math.max(0, Math.floor((Date.parse(expiresAtIso) - nowMs) / 1000));
  if (remainingSec <= 0) return 'Expirado';
  const mins = Math.floor(remainingSec / 60);
  const secs = remainingSec % 60;
  return `${mins}m ${String(secs).padStart(2, '0')}s`;
}

function describeJobError(errorCode: string | null): string {
  switch (errorCode) {
    case 'MEDIA_UNAVAILABLE':
      return 'O vídeo está indisponível, restrito ou ultrapassou o teto de 700 MB.';
    case 'EXTRACTOR_ERROR':
      return 'O extrator falhou ou atingiu o tempo limite ao processar este vídeo.';
    default:
      return 'Não foi possível concluir a conversão. Tente novamente em instantes.';
  }
}

export function ConverterPortal() {
  const [url, setUrl] = useState('');
  const [inspecting, setInspecting] = useState(false);
  const [media, setMedia] = useState<InspectMediaResponse | null>(null);

  const [format, setFormat] = useState<MediaFormat>('MP4');
  const [quality, setQuality] = useState<MediaQuality>('MEDIUM');

  const [creatingJob, setCreatingJob] = useState(false);
  const [job, setJob] = useState<JobStatusResponse | null>(null);
  const [streamMode, setStreamMode] = useState<'idle' | 'sse' | 'polling'>('idle');
  const [error, setError] = useState<{ code: string; message: string } | null>(null);
  const [nowMs, setNowMs] = useState(() => Date.now());

  const stopTrackingRef = useRef<(() => void) | null>(null);
  const terminalReachedRef = useRef(false);

  const stopTracking = () => {
    if (stopTrackingRef.current) {
      stopTrackingRef.current();
      stopTrackingRef.current = null;
    }
    setStreamMode('idle');
  };

  useEffect(() => {
    return () => stopTracking();
  }, []);

  useEffect(() => {
    if (job?.status !== 'READY' || !job.expiresAt) {
      return;
    }
    const timer = window.setInterval(() => setNowMs(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [job?.status, job?.expiresAt]);

  const startPollingFallback = (jobId: string) => {
    stopTracking();
    setStreamMode('polling');

    const poll = async () => {
      try {
        const snapshot = await getMediaJobStatus(jobId);
        setJob(snapshot);
        if (isTerminalStatus(snapshot.status)) {
          terminalReachedRef.current = true;
          stopTracking();
          if (snapshot.status === 'FAILED') {
            setError({
              code: snapshot.errorCode || 'EXTRACTOR_ERROR',
              message: describeJobError(snapshot.errorCode)
            });
          }
        }
      } catch (err) {
        stopTracking();
        if (err instanceof ApiError) {
          setError({ code: err.code, message: err.message });
        }
      }
    };

    void poll();
    const intervalId = window.setInterval(() => void poll(), 1500);
    stopTrackingRef.current = () => window.clearInterval(intervalId);
  };

  const trackJobProgress = (jobId: string) => {
    stopTracking();
    terminalReachedRef.current = false;
    setStreamMode('sse');

    const unsubscribe = subscribeJobEvents(
      jobId,
      (snapshot) => {
        setJob(snapshot);
        if (isTerminalStatus(snapshot.status)) {
          terminalReachedRef.current = true;
          stopTracking();
          if (snapshot.status === 'FAILED') {
            setError({
              code: snapshot.errorCode || 'EXTRACTOR_ERROR',
              message: describeJobError(snapshot.errorCode)
            });
          }
        }
      },
      () => {
        if (!terminalReachedRef.current) {
          startPollingFallback(jobId);
        }
      }
    );

    stopTrackingRef.current = unsubscribe;
  };

  const runInspect = async (targetUrl: string) => {
    const trimmed = targetUrl.trim();
    if (!trimmed) {
      setError({ code: 'INVALID_URL', message: 'Cole uma URL válida do YouTube para começar.' });
      return;
    }

    stopTracking();
    setError(null);
    setJob(null);
    setInspecting(true);

    try {
      const result = await inspectMedia(trimmed);
      setMedia(result);
      const available = result.options[format] || ['MEDIUM'];
      if (!available.includes(quality)) {
        setQuality(available[0]);
      }
    } catch (err) {
      setMedia(null);
      if (err instanceof ApiError) {
        const retrySuffix = err.retryAfterSeconds
          ? ` Aguarde cerca de ${err.retryAfterSeconds}s para tentar novamente.`
          : '';
        setError({ code: err.code, message: err.message + retrySuffix });
      } else {
        setError({ code: 'INTERNAL_ERROR', message: 'Erro inesperado ao inspecionar o vídeo.' });
      }
    } finally {
      setInspecting(false);
    }
  };

  const handleInspectSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    void runInspect(url);
  };

  const handleFormatChange = (nextFormat: MediaFormat) => {
    setFormat(nextFormat);
    if (media) {
      const available = media.options[nextFormat] || ['MEDIUM'];
      if (!available.includes(quality)) {
        setQuality(available[0]);
      }
    }
  };

  const handleStartConversion = async () => {
    if (!media) return;

    stopTracking();
    setError(null);
    setCreatingJob(true);

    try {
      const created = await createMediaJob({
        videoId: media.videoId,
        format,
        quality,
        turnstileToken: null
      });

      setJob({
        jobId: created.jobId,
        status: created.status,
        progressPercent: 0,
        filename: '',
        downloadUrl: null,
        expiresAt: null,
        errorCode: null
      });

      trackJobProgress(created.jobId);
    } catch (err) {
      if (err instanceof ApiError) {
        const retrySuffix = err.retryAfterSeconds
          ? ` Tente novamente em ${err.retryAfterSeconds}s.`
          : '';
        setError({ code: err.code, message: err.message + retrySuffix });
      } else {
        setError({ code: 'INTERNAL_ERROR', message: 'Não foi possível enfileirar a conversão.' });
      }
    } finally {
      setCreatingJob(false);
    }
  };

  const handleReset = () => {
    stopTracking();
    setUrl('');
    setMedia(null);
    setJob(null);
    setError(null);
  };

  const isBusy =
    inspecting ||
    creatingJob ||
    (job !== null && !isTerminalStatus(job.status));

  const statusRightText = inspecting
    ? 'Consultando /inspect...'
    : job
      ? `${STATUS_LABELS[job.status]} · ${job.progressPercent}%${streamMode !== 'idle' ? ` (${streamMode.toUpperCase()})` : ''}`
      : media
        ? `Vídeo pronto · ${format} ${QUALITY_LABELS[format][quality]}`
        : 'Aguardando link do YouTube';

  const availableQualities = media?.options[format] ?? (['LOW', 'MEDIUM', 'HIGH'] as MediaQuality[]);

  return (
    <XpWindow
      title="Pedra Media Converter — YouTube para MP3 / MP4"
      iconText="▶"
      statusLeft={
        <>
          <span className="status-dot" />
          API · {API_BASE_URL}
        </>
      }
      statusRight={statusRightText}
    >
      <div className="converter-stack">
        <form className="url-form" onSubmit={handleInspectSubmit}>
          <div className="url-input-wrap">
            <input
              type="url"
              className="url-input"
              placeholder="https://www.youtube.com/watch?v=..."
              value={url}
              onChange={(e) => setUrl(e.target.value)}
              disabled={isBusy}
              aria-label="URL do vídeo do YouTube"
            />
            {url && !isBusy && (
              <button
                type="button"
                className="url-clear-btn"
                onClick={handleReset}
                title="Limpar"
                aria-label="Limpar URL"
              >
                ×
              </button>
            )}
          </div>

          <button type="submit" className="xp-btn xp-btn--blue" disabled={isBusy}>
            {inspecting ? 'Analisando...' : 'Analisar link'}
          </button>
        </form>

        {!media && !job && (
          <div className="quick-hints">
            <span>Atalhos de teste:</span>
            <button
              type="button"
              className="hint-chip"
              disabled={isBusy}
              onClick={() => {
                const sample = 'https://www.youtube.com/watch?v=jNQXAC9IVRw';
                setUrl(sample);
                void runInspect(sample);
              }}
            >
              Me at the zoo (19s)
            </button>
            <button
              type="button"
              className="hint-chip"
              disabled={isBusy}
              onClick={() => {
                const sample = 'https://www.youtube.com/watch?v=J7Xzgcu6vVk';
                setUrl(sample);
                void runInspect(sample);
              }}
            >
              Cry For Me (3m15s)
            </button>
          </div>
        )}

        {error && (
          <div className="problem-banner" role="alert">
            <div>
              <span className="problem-code">{error.code}</span>
              <p className="problem-detail">{error.message}</p>
            </div>
            <button
              type="button"
              className="xp-btn xp-btn--ghost"
              style={{ padding: '5px 10px', fontSize: 12 }}
              onClick={() => setError(null)}
            >
              Fechar
            </button>
          </div>
        )}

        {media && (
          <div className="preview-card">
            <div className="preview-thumb-wrap">
              <img className="preview-thumb" src={media.thumbnailUrl} alt={media.title} />
              <span className="preview-duration">{formatDuration(media.durationSeconds)}</span>
            </div>

            <div className="preview-meta">
              <div>
                <h2 className="preview-title">{media.title}</h2>
                <p className="preview-author">
                  {media.author} · ID: {media.videoId}
                </p>
              </div>

              <div className="controls-grid">
                <div className="selector-group">
                  <span className="selector-label">Formato</span>
                  <div className="capsule-group" role="group" aria-label="Formato de saída">
                    <button
                      type="button"
                      className={`capsule-btn ${format === 'MP4' ? 'capsule-btn--mp4' : ''}`}
                      disabled={isBusy}
                      onClick={() => handleFormatChange('MP4')}
                    >
                      MP4 Vídeo
                    </button>
                    <button
                      type="button"
                      className={`capsule-btn ${format === 'MP3' ? 'capsule-btn--mp3' : ''}`}
                      disabled={isBusy}
                      onClick={() => handleFormatChange('MP3')}
                    >
                      MP3 Áudio
                    </button>
                  </div>

                  <span className="selector-label">Qualidade</span>
                  <div className="capsule-group" role="group" aria-label="Qualidade">
                    {availableQualities.map((q) => (
                      <button
                        key={q}
                        type="button"
                        className={`capsule-btn ${quality === q ? 'capsule-btn--quality' : ''}`}
                        disabled={isBusy}
                        onClick={() => setQuality(q)}
                      >
                        {QUALITY_LABELS[format][q]}
                      </button>
                    ))}
                  </div>
                </div>

                <button
                  type="button"
                  className={`xp-btn ${format === 'MP3' ? 'xp-btn--lime' : 'xp-btn--blue'}`}
                  disabled={isBusy}
                  onClick={() => void handleStartConversion()}
                >
                  {creatingJob
                    ? 'Enfileirando...'
                    : `Converter ${format} (${QUALITY_LABELS[format][quality]})`}
                </button>
              </div>
            </div>
          </div>
        )}

        {job && !isTerminalStatus(job.status) && (
          <div className="lcd-panel" aria-live="polite">
            <div className="lcd-header">
              <span className="lcd-stage">
                <span className="lcd-pulse" aria-hidden="true" />
                {STATUS_LABELS[job.status]}
              </span>
              <strong>{job.progressPercent}%</strong>
            </div>

            <div
              className="aqua-track"
              role="progressbar"
              aria-valuemin={0}
              aria-valuemax={100}
              aria-valuenow={job.progressPercent}
            >
              <div
                className="aqua-fill"
                style={{ width: `${Math.max(4, job.progressPercent)}%` }}
              />
            </div>

            <div className="lcd-footer">
              <span>{job.filename || `Job ${job.jobId.slice(0, 8)}...`}</span>
              <span>Canal: {streamMode === 'polling' ? 'POLLING FALLBACK' : 'SSE LIVE'}</span>
            </div>
          </div>
        )}

        {job && job.status === 'READY' && job.downloadUrl && (
          <div className="ready-card" role="status">
            <div className="ready-info">
              <span className="ready-badge">CONVERSÃO CONCLUÍDA · 100%</span>
              <p className="ready-filename">{job.filename}</p>
              <p className="ready-expiry">
                Arquivo efêmero disponível por{' '}
                <strong>{formatCountdown(job.expiresAt, nowMs)}</strong> (TTL reduzido para 2 min
                após o download).
              </p>
            </div>

            <div className="ready-actions">
              <a
                className="xp-btn xp-btn--lime"
                href={buildApiUrl(job.downloadUrl)}
                download={job.filename}
              >
                ⬇ Baixar arquivo
              </a>
              <button type="button" className="xp-btn xp-btn--ghost" onClick={handleReset}>
                Converter outro
              </button>
            </div>
          </div>
        )}
      </div>
    </XpWindow>
  );
}