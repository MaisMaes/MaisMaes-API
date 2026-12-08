package com.maismaes.com.br.entities.denuncia;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Áudio gravado durante uma denúncia (botão de emergência).
 *
 * <p>Os bytes ficam no GridFS ({@code fileId}); este documento guarda os metadados e o resultado da
 * análise. Os campos {@code statusAnalise}, {@code analise}, {@code erroAnalise} e {@code
 * atualizadoEm} também são escritos pelo serviço maismaesanaliseaudio, então os nomes dos campos
 * fazem parte do contrato entre os dois serviços.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "audios_denuncia")
@CompoundIndex(
    name = "denuncia_tipo_sequencia",
    def = "{'denunciaId': 1, 'tipo': 1, 'sequencia': 1}")
public class AudioDenuncia {

  @Id private String id;

  private Long denunciaId;
  private String usuarioId;

  private TipoAudioDenuncia tipo;

  // Ordem do pedaço dentro da gravação (começa em 0). Nulo para o áudio COMPLETO.
  private Integer sequencia;

  private String fileId;
  private String nomeArquivo;
  private String mimeType;
  private Long tamanhoBytes;
  private Long duracaoMs;

  // Apenas no áudio COMPLETO: indica que a usuária encerrou a gravação.
  private Boolean gravacaoFinalizada;

  private StatusAnaliseAudio statusAnalise;
  private AnaliseAudio analise;
  private String erroAnalise;

  private LocalDateTime criadoEm;
  private LocalDateTime atualizadoEm;
}
