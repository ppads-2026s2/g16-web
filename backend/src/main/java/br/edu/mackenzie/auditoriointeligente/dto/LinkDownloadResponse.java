package br.edu.mackenzie.auditoriointeligente.dto;

import java.time.Instant;

/** Link temporário (assinado) para baixar um material do bucket privado. */
public record LinkDownloadResponse(String url, Instant expiraEm) {
}
