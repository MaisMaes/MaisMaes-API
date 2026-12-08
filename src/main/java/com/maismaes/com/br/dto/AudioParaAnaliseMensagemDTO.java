package com.maismaes.com.br.dto;

/**
 * Mensagem publicada no Kafka para o serviço maismaesanaliseaudio. Leva apenas referências: o
 * consumidor lê os bytes do GridFS pelo {@code fileId} e atualiza o documento {@code audioId} da
 * coleção audios_denuncia.
 */
public record AudioParaAnaliseMensagemDTO(
    String audioId, Long denunciaId, Integer sequencia, String fileId, String mimeType) {}
