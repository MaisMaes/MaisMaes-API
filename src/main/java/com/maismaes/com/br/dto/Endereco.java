package com.maismaes.com.br.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record Endereco(
    String estado,
    String bairro,
    String rua,
    String cep,
    String numero,
    String enderecoFormatado,
    Double latitude,
    Double longitude) {}
