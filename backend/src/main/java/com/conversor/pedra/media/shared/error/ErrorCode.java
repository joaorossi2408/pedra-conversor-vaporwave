package com.conversor.pedra.media.shared.error;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    INVALID_URL(HttpStatus.BAD_REQUEST, "A URL informada e invalida ou nao pertence a um dominio permitido."),
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Dados invalidos na requisicao."),
    CAPTCHA_FAILED(HttpStatus.FORBIDDEN, "Falha na verificacao de seguranca."),
    JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "Conversao nao encontrada."),
    JOB_NOT_READY(HttpStatus.CONFLICT, "O arquivo ainda nao esta pronto para download."),
    JOB_EXPIRED(HttpStatus.GONE, "O arquivo expirou e ja foi removido do servidor."),
    VIDEO_TOO_LONG(HttpStatus.UNPROCESSABLE_CONTENT, "O video excede o limite maximo de 30 minutos."),
    LIVE_STREAM_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_CONTENT, "Transmissoes ao vivo nao sao suportadas."),
    MEDIA_UNAVAILABLE(HttpStatus.UNPROCESSABLE_CONTENT, "Nao foi possivel acessar este video ou o arquivo excede o tamanho maximo."),
    RATE_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "Muitas requisicoes. Tente novamente em instantes."),
    QUEUE_FULL(HttpStatus.SERVICE_UNAVAILABLE, "Fila cheia ou armazenamento temporariamente indisponivel."),
    EXTRACTOR_ERROR(HttpStatus.BAD_GATEWAY, "Erro ao processar a midia no extrator externo."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno inesperado.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() { return status; }
    public String defaultMessage() { return defaultMessage; }
}