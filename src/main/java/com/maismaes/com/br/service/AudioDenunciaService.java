package com.maismaes.com.br.service;

import com.maismaes.com.br.dto.AudioParaAnaliseMensagemDTO;
import com.maismaes.com.br.dto.response.AudioDenunciaResponseDTO;
import com.maismaes.com.br.dto.response.AudiosDenunciaResponseDTO;
import com.maismaes.com.br.entities.Perfil;
import com.maismaes.com.br.entities.Role;
import com.maismaes.com.br.entities.denuncia.AnaliseAudio;
import com.maismaes.com.br.entities.denuncia.AudioDenuncia;
import com.maismaes.com.br.entities.denuncia.DenunciaMulher;
import com.maismaes.com.br.entities.denuncia.StatusAnaliseAudio;
import com.maismaes.com.br.entities.denuncia.TipoAudioDenuncia;
import com.maismaes.com.br.exception.AcessoNegadoException;
import com.maismaes.com.br.exception.RecursoNaoEncontradoException;
import com.maismaes.com.br.kafka.KafkaProducerAudioService;
import com.maismaes.com.br.repository.AudioDenunciaRepository;
import com.maismaes.com.br.repository.DenunciaMulherRepository;
import com.mongodb.client.gridfs.model.GridFSFile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@RequiredArgsConstructor
@Service
public class AudioDenunciaService {

  // Os pedaços são gravados em AAC/ADTS: cada quadro ADTS é independente, então o áudio completo
  // é a simples concatenação dos bytes dos pedaços, em ordem de sequência.
  private static final String MIME_TYPE_PADRAO = "audio/aac";
  private static final String EXTENSAO_PADRAO = ".aac";

  private final AudioDenunciaRepository audioDenunciaRepository;
  private final DenunciaMulherRepository denunciaMulherRepository;
  private final GridFsTemplate gridFsTemplate;
  private final KafkaProducerAudioService kafkaProducerAudioService;

  // Serializa as operações de uma mesma denúncia (pedaços chegando em paralelo e remontagem do
  // áudio completo). Só vale para uma instância da API.
  private final ConcurrentHashMap<Long, Object> travasPorDenuncia = new ConcurrentHashMap<>();

  public AudioDenunciaResponseDTO receberParte(
      Perfil perfilLogado,
      Long denunciaId,
      Integer sequencia,
      Long duracaoMs,
      MultipartFile arquivo)
      throws IOException {
    log.info(
        "[AudioDenunciaService] receberParte - Denúncia: {} | Sequência: {} | Tamanho: {} bytes",
        denunciaId,
        sequencia,
        arquivo != null ? arquivo.getSize() : null);

    if (arquivo == null || arquivo.isEmpty()) {
      throw new RuntimeException("O arquivo de áudio é obrigatório");
    }
    if (sequencia == null || sequencia < 0) {
      throw new RuntimeException("A sequência do áudio deve ser maior ou igual a zero");
    }

    String mimeType =
        arquivo.getContentType() == null || arquivo.getContentType().isBlank()
            ? MIME_TYPE_PADRAO
            : arquivo.getContentType();
    if (!mimeType.startsWith("audio/")) {
      throw new RuntimeException("O arquivo enviado não é um áudio");
    }

    DenunciaMulher denuncia = buscarDenunciaDaUsuaria(perfilLogado, denunciaId);

    AudioDenuncia parte;
    synchronized (trava(denunciaId)) {
      Optional<AudioDenuncia> existente =
          audioDenunciaRepository.findByDenunciaIdAndTipoAndSequencia(
              denunciaId, TipoAudioDenuncia.PARCIAL, sequencia);
      if (existente.isPresent()) {
        // Reenvio do app (ex.: a resposta anterior se perdeu). Não duplica nem republica.
        log.info(
            "[AudioDenunciaService] receberParte - Pedaço {} da denúncia {} já recebido, ignorando reenvio",
            sequencia,
            denunciaId);
        return AudioDenunciaResponseDTO.fromEntity(existente.get());
      }

      String nomeArquivo =
          String.format(
              "denuncia_%d_parte_%03d%s",
              denunciaId, sequencia, extensao(arquivo.getOriginalFilename()));

      ObjectId fileId;
      try (InputStream conteudo = arquivo.getInputStream()) {
        fileId =
            gridFsTemplate.store(
                conteudo,
                nomeArquivo,
                mimeType,
                metadados(denunciaId, TipoAudioDenuncia.PARCIAL, sequencia));
      }

      LocalDateTime agora = LocalDateTime.now();
      parte =
          audioDenunciaRepository.save(
              AudioDenuncia.builder()
                  .denunciaId(denunciaId)
                  .usuarioId(denuncia.getUsuario().getId().toString())
                  .tipo(TipoAudioDenuncia.PARCIAL)
                  .sequencia(sequencia)
                  .fileId(fileId.toString())
                  .nomeArquivo(nomeArquivo)
                  .mimeType(mimeType)
                  .tamanhoBytes(arquivo.getSize())
                  .duracaoMs(duracaoMs)
                  .statusAnalise(StatusAnaliseAudio.PENDENTE)
                  .criadoEm(agora)
                  .atualizadoEm(agora)
                  .build());

      log.info(
          "[AudioDenunciaService] receberParte - Pedaço salvo. Áudio: {} | GridFS: {}",
          parte.getId(),
          fileId);

      // O áudio completo é remontado a cada pedaço para estar sempre disponível, mesmo que o app
      // seja fechado antes de finalizar a gravação.
      try {
        montarAudioCompleto(denunciaId, denuncia.getUsuario().getId().toString(), false);
      } catch (Exception ex) {
        log.error(
            "[AudioDenunciaService] receberParte - Falha ao remontar o áudio completo da denúncia {}",
            denunciaId,
            ex);
      }
    }

    publicarParaAnalise(parte);

    return AudioDenunciaResponseDTO.fromEntity(parte);
  }

  public void finalizarGravacao(Perfil perfilLogado, Long denunciaId) throws IOException {
    log.info("[AudioDenunciaService] finalizarGravacao - Denúncia: {}", denunciaId);

    DenunciaMulher denuncia = buscarDenunciaDaUsuaria(perfilLogado, denunciaId);

    synchronized (trava(denunciaId)) {
      montarAudioCompleto(denunciaId, denuncia.getUsuario().getId().toString(), true);
    }
  }

  public AudiosDenunciaResponseDTO listarAudios(Long denunciaId) {
    log.info("[AudioDenunciaService] listarAudios - Denúncia: {}", denunciaId);

    if (!denunciaMulherRepository.existsById(denunciaId)) {
      throw new RecursoNaoEncontradoException("Denúncia não encontrada");
    }

    List<AudioDenuncia> partes =
        audioDenunciaRepository.findByDenunciaIdAndTipoOrderBySequenciaAsc(
            denunciaId, TipoAudioDenuncia.PARCIAL);
    Optional<AudioDenuncia> completo =
        audioDenunciaRepository.findFirstByDenunciaIdAndTipo(
            denunciaId, TipoAudioDenuncia.COMPLETO);

    List<AudioDenunciaResponseDTO> partesDTO = new ArrayList<>();
    Long inicioMs = 0L;
    for (AudioDenuncia parte : partes) {
      partesDTO.add(AudioDenunciaResponseDTO.fromEntity(parte, inicioMs));
      inicioMs =
          inicioMs != null && parte.getDuracaoMs() != null ? inicioMs + parte.getDuracaoMs() : null;
    }

    return new AudiosDenunciaResponseDTO(
        denunciaId,
        completo.map(a -> Boolean.TRUE.equals(a.getGravacaoFinalizada())).orElse(false),
        completo.map(AudioDenunciaResponseDTO::fromEntity).orElse(null),
        partesDTO,
        resumir(partes));
  }

  public GridFsResource buscarArquivo(Perfil perfilLogado, Long denunciaId, String audioId) {
    log.info(
        "[AudioDenunciaService] buscarArquivo - Denúncia: {} | Áudio: {}", denunciaId, audioId);

    if (perfilLogado.getRole() != Role.ADMINISTRADOR) {
      buscarDenunciaDaUsuaria(perfilLogado, denunciaId);
    }

    AudioDenuncia audio = buscarAudio(denunciaId, audioId);
    return gridFsTemplate.getResource(buscarArquivoGridFs(audio.getFileId()));
  }

  public AudioDenunciaResponseDTO reprocessar(Long denunciaId, String audioId) {
    log.info("[AudioDenunciaService] reprocessar - Denúncia: {} | Áudio: {}", denunciaId, audioId);

    AudioDenuncia audio = buscarAudio(denunciaId, audioId);
    if (audio.getTipo() != TipoAudioDenuncia.PARCIAL) {
      throw new RuntimeException("Apenas os pedaços do áudio podem ser enviados para análise");
    }

    audio.setStatusAnalise(StatusAnaliseAudio.PENDENTE);
    audio.setErroAnalise(null);
    audio.setAtualizadoEm(LocalDateTime.now());
    AudioDenuncia salvo = audioDenunciaRepository.save(audio);

    publicarParaAnalise(salvo);

    return AudioDenunciaResponseDTO.fromEntity(salvo);
  }

  private void montarAudioCompleto(Long denunciaId, String usuarioId, boolean finalizar)
      throws IOException {
    List<AudioDenuncia> partes =
        audioDenunciaRepository.findByDenunciaIdAndTipoOrderBySequenciaAsc(
            denunciaId, TipoAudioDenuncia.PARCIAL);
    if (partes.isEmpty()) {
      log.info(
          "[AudioDenunciaService] montarAudioCompleto - Denúncia {} ainda não tem pedaços",
          denunciaId);
      return;
    }

    ByteArrayOutputStream conteudo = new ByteArrayOutputStream();
    Long duracaoTotalMs = 0L;
    for (AudioDenuncia parte : partes) {
      try (InputStream bytesParte =
          gridFsTemplate.getResource(buscarArquivoGridFs(parte.getFileId())).getInputStream()) {
        bytesParte.transferTo(conteudo);
      }
      duracaoTotalMs =
          duracaoTotalMs != null && parte.getDuracaoMs() != null
              ? duracaoTotalMs + parte.getDuracaoMs()
              : null;
    }

    LocalDateTime agora = LocalDateTime.now();
    AudioDenuncia completo =
        audioDenunciaRepository
            .findFirstByDenunciaIdAndTipo(denunciaId, TipoAudioDenuncia.COMPLETO)
            .orElseGet(
                () ->
                    AudioDenuncia.builder()
                        .denunciaId(denunciaId)
                        .usuarioId(usuarioId)
                        .tipo(TipoAudioDenuncia.COMPLETO)
                        .statusAnalise(StatusAnaliseAudio.NAO_APLICAVEL)
                        .gravacaoFinalizada(false)
                        .criadoEm(agora)
                        .build());

    String mimeType = partes.get(0).getMimeType();
    String nomeArquivo =
        String.format(
            "denuncia_%d_completo%s", denunciaId, extensao(partes.get(0).getNomeArquivo()));
    String fileIdAnterior = completo.getFileId();

    ObjectId novoFileId =
        gridFsTemplate.store(
            new ByteArrayInputStream(conteudo.toByteArray()),
            nomeArquivo,
            mimeType,
            metadados(denunciaId, TipoAudioDenuncia.COMPLETO, null));

    completo.setFileId(novoFileId.toString());
    completo.setNomeArquivo(nomeArquivo);
    completo.setMimeType(mimeType);
    completo.setTamanhoBytes((long) conteudo.size());
    completo.setDuracaoMs(duracaoTotalMs);
    if (finalizar) {
      completo.setGravacaoFinalizada(true);
    }
    completo.setAtualizadoEm(agora);
    audioDenunciaRepository.save(completo);

    if (fileIdAnterior != null) {
      gridFsTemplate.delete(new Query(Criteria.where("_id").is(new ObjectId(fileIdAnterior))));
    }

    log.info(
        "[AudioDenunciaService] montarAudioCompleto - Denúncia {} | {} pedaços | {} bytes | finalizada: {}",
        denunciaId,
        partes.size(),
        conteudo.size(),
        completo.getGravacaoFinalizada());
  }

  private void publicarParaAnalise(AudioDenuncia audio) {
    AudioParaAnaliseMensagemDTO mensagem =
        new AudioParaAnaliseMensagemDTO(
            audio.getId(),
            audio.getDenunciaId(),
            audio.getSequencia(),
            audio.getFileId(),
            audio.getMimeType());

    log.info(
        "[KAFKA][AudioDenunciaService] - Publicando áudio {} da denúncia {} para análise",
        audio.getId(),
        audio.getDenunciaId());
    try {
      kafkaProducerAudioService
          .sendMessage(mensagem)
          .whenComplete(
              (resultado, ex) -> {
                if (ex != null) {
                  log.error(
                      "[KAFKA][AudioDenunciaService] - Falha ao publicar áudio {} para análise",
                      audio.getId(),
                      ex);
                  marcarFalhaDePublicacao(audio.getId());
                } else {
                  log.info(
                      "[KAFKA][AudioDenunciaService] - Áudio {} publicado para análise",
                      audio.getId());
                }
              });
    } catch (Exception ex) {
      log.error(
          "[KAFKA][AudioDenunciaService] - Falha ao publicar áudio {} para análise",
          audio.getId(),
          ex);
      marcarFalhaDePublicacao(audio.getId());
    }
  }

  private void marcarFalhaDePublicacao(String audioId) {
    audioDenunciaRepository
        .findById(audioId)
        .ifPresent(
            audio -> {
              audio.setStatusAnalise(StatusAnaliseAudio.ERRO);
              audio.setErroAnalise(
                  "Não foi possível enviar o áudio para análise. Tente reprocessar.");
              audio.setAtualizadoEm(LocalDateTime.now());
              audioDenunciaRepository.save(audio);
            });
  }

  private AudiosDenunciaResponseDTO.Resumo resumir(List<AudioDenuncia> partes) {
    int analisadas = 0;
    int emAnalise = 0;
    int comErro = 0;
    List<AnaliseAudio> analises = new ArrayList<>();

    for (AudioDenuncia parte : partes) {
      if (parte.getStatusAnalise() == null) {
        continue;
      }
      switch (parte.getStatusAnalise()) {
        case CONCLUIDA -> {
          analisadas++;
          if (parte.getAnalise() != null) {
            analises.add(parte.getAnalise());
          }
        }
        case PENDENTE, PROCESSANDO -> emAnalise++;
        case ERRO -> comErro++;
        default -> {}
      }
    }

    return new AudiosDenunciaResponseDTO.Resumo(
        partes.size(),
        analisadas,
        emAnalise,
        comErro,
        analises.stream().anyMatch(a -> Boolean.TRUE.equals(a.getAgressaoDetectada())),
        analises.stream()
            .map(AnaliseAudio::getSeveridade)
            .filter(Objects::nonNull)
            .max(Comparator.naturalOrder())
            .orElse(null),
        analises.stream()
            .map(AnaliseAudio::getNivelRisco)
            .filter(Objects::nonNull)
            .max(Comparator.naturalOrder())
            .orElse(null),
        analises.stream()
            .filter(a -> a.getSinaisDetectados() != null)
            .flatMap(a -> a.getSinaisDetectados().stream())
            .distinct()
            .sorted()
            .toList());
  }

  private DenunciaMulher buscarDenunciaDaUsuaria(Perfil perfilLogado, Long denunciaId) {
    DenunciaMulher denuncia =
        denunciaMulherRepository
            .findById(denunciaId)
            .orElseThrow(() -> new RecursoNaoEncontradoException("Denúncia não encontrada"));

    if (!denuncia.getUsuario().getId().equals(perfilLogado.getUsuario().getId())) {
      throw new AcessoNegadoException("A denúncia não pertence à usuária logada");
    }
    return denuncia;
  }

  private AudioDenuncia buscarAudio(Long denunciaId, String audioId) {
    return audioDenunciaRepository
        .findByIdAndDenunciaId(audioId, denunciaId)
        .orElseThrow(() -> new RecursoNaoEncontradoException("Áudio não encontrado"));
  }

  private GridFSFile buscarArquivoGridFs(String fileId) {
    GridFSFile arquivo =
        gridFsTemplate.findOne(new Query(Criteria.where("_id").is(new ObjectId(fileId))));
    if (arquivo == null) {
      throw new RecursoNaoEncontradoException("Arquivo de áudio não encontrado");
    }
    return arquivo;
  }

  private Object trava(Long denunciaId) {
    return travasPorDenuncia.computeIfAbsent(denunciaId, id -> new Object());
  }

  private static Document metadados(Long denunciaId, TipoAudioDenuncia tipo, Integer sequencia) {
    return new Document("origem", "audio-denuncia")
        .append("denunciaId", denunciaId)
        .append("tipo", tipo.name())
        .append("sequencia", sequencia);
  }

  private static String extensao(String nomeArquivo) {
    if (nomeArquivo == null || nomeArquivo.lastIndexOf('.') < 0) {
      return EXTENSAO_PADRAO;
    }
    return nomeArquivo.substring(nomeArquivo.lastIndexOf('.')).toLowerCase();
  }
}
