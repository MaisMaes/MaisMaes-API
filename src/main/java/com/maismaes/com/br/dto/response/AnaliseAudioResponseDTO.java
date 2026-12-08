package com.maismaes.com.br.dto.response;

import com.maismaes.com.br.entities.denuncia.AnaliseAudio;
import com.maismaes.com.br.entities.denuncia.NivelRisco;
import com.maismaes.com.br.entities.denuncia.SeveridadeAgressao;
import com.maismaes.com.br.entities.denuncia.SinalDetectado;
import java.time.LocalDateTime;
import java.util.List;

public record AnaliseAudioResponseDTO(
    Boolean agressaoDetectada,
    SeveridadeAgressao severidade,
    NivelRisco nivelRisco,
    List<SinalDetectado> sinaisDetectados,
    String transcricao,
    String explicacao,
    String acaoSugerida,
    String modelo,
    LocalDateTime analisadoEm) {

  public static AnaliseAudioResponseDTO fromEntity(AnaliseAudio analise) {
    if (analise == null) {
      return null;
    }
    return new AnaliseAudioResponseDTO(
        analise.getAgressaoDetectada(),
        analise.getSeveridade(),
        analise.getNivelRisco(),
        analise.getSinaisDetectados() != null ? analise.getSinaisDetectados() : List.of(),
        analise.getTranscricao(),
        analise.getExplicacao(),
        analise.getAcaoSugerida(),
        analise.getModelo(),
        analise.getAnalisadoEm());
  }
}
