package com.maismaes.com.br.entities.denuncia;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnderecoEmbedded {
  private String estado;
  private String bairro;
  private String rua;
  private String cep;
  private String numero;
  private String enderecoFormatado;
  private Double latitude;
  private Double longitude;
}
