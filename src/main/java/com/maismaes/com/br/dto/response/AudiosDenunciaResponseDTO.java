package com.maismaes.com.br.dto.response;

import com.maismaes.com.br.entities.denuncia.NivelRisco;
import com.maismaes.com.br.entities.denuncia.SeveridadeAgressao;
import com.maismaes.com.br.entities.denuncia.SinalDetectado;
import java.util.List;

public record AudiosDenunciaResponseDTO(
    Long denunciaId,
    boolean gravacaoFinalizada,
    AudioDenunciaResponseDTO completo,
    List<AudioDenunciaResponseDTO> partes,
    Resumo resumo) {

  /** Consolidação das análises de todos os pedaços, para o painel mostrar o pior cenário. */
  public record Resumo(
      int totalPartes,
      int partesAnalisadas,
      int partesEmAnalise,
      int partesComErro,
      boolean agressaoDetectada,
      SeveridadeAgressao maiorSeveridade,
      NivelRisco maiorNivelRisco,
      List<SinalDetectado> sinaisDetectados) {}
}
