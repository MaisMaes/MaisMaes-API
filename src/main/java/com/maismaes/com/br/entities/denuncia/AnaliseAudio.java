package com.maismaes.com.br.entities.denuncia;

import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Resultado da análise de um pedaço de áudio, preenchido pelo serviço maismaesanaliseaudio. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnaliseAudio {

  private Boolean agressaoDetectada;
  private SeveridadeAgressao severidade;
  private NivelRisco nivelRisco;
  private List<SinalDetectado> sinaisDetectados;
  private String transcricao;
  private String explicacao;
  private String acaoSugerida;
  private String modelo;
  private LocalDateTime analisadoEm;
}
