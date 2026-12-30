import { buildApiUrl, requestJson } from '../../../shared/api/apiClient';
import type {
  CreateJobRequest,
  CreateJobResponse,
  InspectMediaResponse,
  JobStatusResponse
} from '../types';

export function inspectMedia(url: string): Promise<InspectMediaResponse> {
  return requestJson<InspectMediaResponse>('/api/v1/tools/media/inspect', {
    method: 'POST',
    body: JSON.stringify({ url })
  });
}

export function createMediaJob(payload: CreateJobRequest): Promise<CreateJobResponse> {
  return requestJson<CreateJobResponse>('/api/v1/tools/media/jobs', {
    method: 'POST',
    body: JSON.stringify(payload)
  });
}

export function getMediaJobStatus(jobId: string): Promise<JobStatusResponse> {
  return requestJson<JobStatusResponse>(`/api/v1/tools/media/jobs/${jobId}`, {
    method: 'GET'
  });
}

export function subscribeJobEvents(
  jobId: string,
  onUpdate: (snapshot: JobStatusResponse) => void,
  onError: () => void
): () => void {
  const source = new EventSource(buildApiUrl(`/api/v1/tools/media/jobs/${jobId}/events`));

  const handleEvent = (event: MessageEvent<string>) => {
    try {
      const parsed = JSON.parse(event.data) as JobStatusResponse;
      onUpdate(parsed);
    } catch {
      // Ignora payload malformado
    }
  };

  source.addEventListener('job-status', handleEvent as EventListener);
  source.onerror = () => {
    source.close();
    onError();
  };

  return () => {
    source.removeEventListener('job-status', handleEvent as EventListener);
    source.close();
  };
}