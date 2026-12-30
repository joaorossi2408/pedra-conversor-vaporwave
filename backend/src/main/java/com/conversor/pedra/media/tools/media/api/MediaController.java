package com.conversor.pedra.media.tools.media.api;

import com.conversor.pedra.media.shared.security.ClientIpResolver;
import com.conversor.pedra.media.shared.security.TurnstileVerifier;
import com.conversor.pedra.media.tools.media.application.MediaInspectService;
import com.conversor.pedra.media.tools.media.application.MediaJobService;
import com.conversor.pedra.media.tools.media.domain.MediaJob;
import com.conversor.pedra.media.tools.media.domain.MediaMetadata;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.InputStream;
import java.nio.file.Files;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tools/media")
public class MediaController {

    private static final int STREAM_BUFFER_SIZE = 64 * 1024;

    private final MediaInspectService inspectService;
    private final MediaJobService jobService;
    private final TurnstileVerifier turnstileVerifier;
    private final ClientIpResolver ipResolver;

    public MediaController(
            MediaInspectService inspectService,
            MediaJobService jobService,
            TurnstileVerifier turnstileVerifier,
            ClientIpResolver ipResolver
    ) {
        this.inspectService = inspectService;
        this.jobService = jobService;
        this.turnstileVerifier = turnstileVerifier;
        this.ipResolver = ipResolver;
    }

    @PostMapping("/inspect")
    public InspectMediaResponse inspect(@Valid @RequestBody InspectMediaRequest request) {
        MediaMetadata metadata = inspectService.inspectByUrl(request.url());
        return InspectMediaResponse.from(metadata);
    }

    @PostMapping("/jobs")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CreateJobResponse createJob(@Valid @RequestBody CreateJobRequest request, HttpServletRequest httpRequest) {
        turnstileVerifier.verify(request.turnstileToken(), ipResolver.resolveIp(httpRequest));
        MediaJob job = jobService.createJob(request.videoId(), request.format(), request.quality());
        return CreateJobResponse.from(job);
    }

    @GetMapping("/jobs/{jobId}")
    public JobStatusResponse getJobStatus(@PathVariable UUID jobId) {
        return JobStatusResponse.from(jobService.getJob(jobId));
    }

    @GetMapping(path = "/jobs/{jobId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamJobEvents(@PathVariable UUID jobId) {
        return jobService.subscribeEvents(jobId);
    }

    @GetMapping("/jobs/{jobId}/download")
    public ResponseEntity<StreamingResponseBody> download(@PathVariable UUID jobId) {
        MediaJobService.DownloadHandle handle = jobService.prepareDownload(jobId);

        StreamingResponseBody body = outputStream -> {
            try (InputStream in = Files.newInputStream(handle.filePath())) {
                byte[] buffer = new byte[STREAM_BUFFER_SIZE];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, read);
                }
                outputStream.flush();
            }
            jobService.shortenTtlAfterDownload(jobId);
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, handle.contentType())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + handle.filename() + "\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(handle.fileSizeBytes()))
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
    }
}