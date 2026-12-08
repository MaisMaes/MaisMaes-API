package com.maismaes.com.br.dto.response;

import com.maismaes.com.br.dto.Endereco;
import com.maismaes.com.br.entities.denuncia.DenunciaMulher;
import com.maismaes.com.br.entities.denuncia.StatusDenunciaMulher;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public record DenunciaMulherResponseDTO(
    Long id,
    String nomeUsuario,
    String email,
    Endereco endereco,
    String contato,
    StatusDenunciaMulher status,
    String dataDenunciaFormatada,
    String horaDenuncia,
    LocalDateTime atualizadoEm) {

  public static DenunciaMulherResponseDTO fromEntity(DenunciaMulher denuncia) {
    LocalDateTime dataDenuncia = denuncia.getDataDenuncia();
    String dataDenunciaFormatada = "";
    String horaDenuncia = "";
    
    if (dataDenuncia != null) {
      dataDenunciaFormatada = dataDenuncia.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
      horaDenuncia = dataDenuncia.format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }
    
    return new DenunciaMulherResponseDTO(
        denuncia.getId(),
        denuncia.getNomeUsuario(),
        denuncia.getEmail(),
        denuncia.getEndereco() != null
            ? new Endereco(
                denuncia.getEndereco().getEstado(),
                denuncia.getEndereco().getBairro(),
                denuncia.getEndereco().getRua(),
                denuncia.getEndereco().getCep(),
                denuncia.getEndereco().getNumero(),
                denuncia.getEndereco().getEnderecoFormatado(),
                denuncia.getEndereco().getLatitude(),
                denuncia.getEndereco().getLongitude())
            : null,
        denuncia.getContato(),
        denuncia.getStatus(),
        dataDenunciaFormatada,
        horaDenuncia,
        denuncia.getAtualizadoEm());
  }
}
