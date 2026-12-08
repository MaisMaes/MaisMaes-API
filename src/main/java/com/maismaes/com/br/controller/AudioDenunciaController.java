package com.maismaes.com.br.controller;

import com.maismaes.com.br.dto.response.AudioDenunciaResponseDTO;
import com.maismaes.com.br.dto.response.AudiosDenunciaResponseDTO;
import com.maismaes.com.br.entities.Perfil;
import com.maismaes.com.br.entities.Role;
import com.maismaes.com.br.service.AudioDenunciaService;
import io.swagger.v3.oas.annotations.Operation;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("denuncias/{denunciaId}/audios")
public class AudioDenunciaController {

  private final AudioDenunciaService audioDenunciaService;

  @PostMapping(value = "/partes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      summary = "Enviar pedaço de áudio",
      description =
          "Recebe um pedaço da gravação da denúncia da usuária logada, salva no MongoDB e publica"
              + " para análise. Reenviar a mesma sequência não duplica o pedaço.")
  public ResponseEntity<AudioDenunciaResponseDTO> enviarParte(
      @AuthenticationPrincipal Perfil perfilLogado,
      @PathVariable Long denunciaId,
      @RequestParam("file") MultipartFile file,
      @RequestParam Integer sequencia,
      @RequestParam(required = false) Long duracaoMs)
      throws IOException {
    log.info(
        "[AudioDenunciaController] enviarParte - Denúncia: {} | Sequência: {}",
        denunciaId,
        sequencia);

    if (perfilLogado == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    AudioDenunciaResponseDTO resposta =
        audioDenunciaService.receberParte(perfilLogado, denunciaId, sequencia, duracaoMs, file);

    return ResponseEntity.status(HttpStatus.CREATED).body(resposta);
  }

  @PostMapping("/finalizar")
  @Operation(
      summary = "Finalizar gravação",
      description = "Marca a gravação da denúncia como encerrada e remonta o áudio completo.")
  public ResponseEntity<Void> finalizarGravacao(
      @AuthenticationPrincipal Perfil perfilLogado, @PathVariable Long denunciaId)
      throws IOException {
    log.info("[AudioDenunciaController] finalizarGravacao - Denúncia: {}", denunciaId);

    if (perfilLogado == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    audioDenunciaService.finalizarGravacao(perfilLogado, denunciaId);

    return ResponseEntity.noContent().build();
  }

  @GetMapping
  @Operation(
      summary = "Listar áudios da denúncia (Admin)",
      description =
          "Retorna o áudio completo, os pedaços em ordem com o resultado da análise de cada um e um"
              + " resumo consolidado. Acesso exclusivo para administrador.")
  public ResponseEntity<AudiosDenunciaResponseDTO> listarAudios(
      @AuthenticationPrincipal Perfil perfilLogado, @PathVariable Long denunciaId) {
    log.info("[AudioDenunciaController] listarAudios - Denúncia: {}", denunciaId);

    if (perfilLogado == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    if (perfilLogado.getRole() != Role.ADMINISTRADOR) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    return ResponseEntity.ok(audioDenunciaService.listarAudios(denunciaId));
  }

  @GetMapping("/{audioId}/arquivo")
  @Operation(
      summary = "Baixar áudio",
      description = "Retorna os bytes do áudio. Acesso para administrador ou dona da denúncia.")
  public ResponseEntity<Resource> baixarArquivo(
      @AuthenticationPrincipal Perfil perfilLogado,
      @PathVariable Long denunciaId,
      @PathVariable String audioId) {
    log.info(
        "[AudioDenunciaController] baixarArquivo - Denúncia: {} | Áudio: {}", denunciaId, audioId);

    if (perfilLogado == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    GridFsResource arquivo = audioDenunciaService.buscarArquivo(perfilLogado, denunciaId, audioId);

    String contentType = arquivo.getContentType();
    if (contentType == null || contentType.isBlank()) {
      contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
    }

    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(contentType))
        .header(
            HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + arquivo.getFilename() + "\"")
        .body(arquivo);
  }

  @PostMapping("/{audioId}/reprocessar")
  @Operation(
      summary = "Reprocessar análise (Admin)",
      description =
          "Envia novamente um pedaço de áudio para análise. Útil quando a análise falhou.")
  public ResponseEntity<AudioDenunciaResponseDTO> reprocessar(
      @AuthenticationPrincipal Perfil perfilLogado,
      @PathVariable Long denunciaId,
      @PathVariable String audioId) {
    log.info(
        "[AudioDenunciaController] reprocessar - Denúncia: {} | Áudio: {}", denunciaId, audioId);

    if (perfilLogado == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    if (perfilLogado.getRole() != Role.ADMINISTRADOR) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    return ResponseEntity.ok(audioDenunciaService.reprocessar(denunciaId, audioId));
  }
}
