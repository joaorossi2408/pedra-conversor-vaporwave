export type MediaFormat = 'MP3' | 'MP4';
export type MediaQuality = 'LOW' | 'MEDIUM' | 'HIGH';
export type JobStatus =
  | 'QUEUED'
  | 'DOWNLOADING'
  | 'CONVERTING'
  | 'READY'
  | 'FAILED'
  | 'EXPIRED';

export interface InspectMediaResponse {
  videoId: string;
  title: string;
  author: string;
  durationSeconds: number;
  thumbnailUrl: string;
  options: Record<MediaFormat, MediaQuality[]>;
}

export interface CreateJobRequest {
  videoId: string;
  format: MediaFormat;
  quality: MediaQuality;
  turnstileToken?: string | null;
}

export interface CreateJobResponse {
  jobId: string;
  status: JobStatus;
  createdAt: string;
}

export interface JobStatusResponse {
  jobId: string;
  status: JobStatus;
  progressPercent: number;
  filename: string;
  downloadUrl: string | null;
  expiresAt: string | null;
  errorCode: string | null;
}

export function isTerminalStatus(status: JobStatus): boolean {
  return status === 'READY' || status === 'FAILED' || status === 'EXPIRED';
}