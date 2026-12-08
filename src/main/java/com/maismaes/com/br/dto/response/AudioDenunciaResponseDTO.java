package com.maismaes.com.br.dto.response;

import com.maismaes.com.br.entities.denuncia.AudioDenuncia;
import com.maismaes.com.br.entities.denuncia.StatusAnaliseAudio;
import com.maismaes.com.br.entities.denuncia.TipoAudioDenuncia;
import java.time.LocalDateTime;

/**
 * @param inicioMs posição do pedaço dentro da gravação completa, somando a duração dos pedaços
 *     anteriores. Nulo quando algum pedaço anterior não informou a duração.
 * @param urlArquivo caminho relativo do endpoint que devolve os bytes do áudio (exige token).
 */
public record AudioDenunciaResponseDTO(
    String id,
    Long denunciaId,
    TipoAudioDenuncia tipo,
    Integer sequencia,
    String nomeArquivo,
    String mimeType,
    Long tamanhoBytes,
    Long duracaoMs,
    Long inicioMs,
    Boolean gravacaoFinalizada,
    StatusAnaliseAudio statusAnalise,
    AnaliseAudioResponseDTO analise,
    String erroAnalise,
    String urlArquivo,
    LocalDateTime criadoEm,
    LocalDateTime atualizadoEm) {

  public static AudioDenunciaResponseDTO fromEntity(AudioDenuncia audio, Long inicioMs) {
    return new AudioDenunciaResponseDTO(
        audio.getId(),
        audio.getDenunciaId(),
        audio.getTipo(),
        audio.getSequencia(),
        audio.getNomeArquivo(),
        audio.getMimeType(),
        audio.getTamanhoBytes(),
        audio.getDuracaoMs(),
        inicioMs,
        audio.getGravacaoFinalizada(),
        audio.getStatusAnalise(),
        AnaliseAudioResponseDTO.fromEntity(audio.getAnalise()),
        audio.getErroAnalise(),
        "/denuncias/" + audio.getDenunciaId() + "/audios/" + audio.getId() + "/arquivo",
        audio.getCriadoEm(),
        audio.getAtualizadoEm());
  }

  public static AudioDenunciaResponseDTO fromEntity(AudioDenuncia audio) {
    return fromEntity(audio, null);
  }
}
