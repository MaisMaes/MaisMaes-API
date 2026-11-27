package com.maismaes.com.br.dto.request;

import com.maismaes.com.br.dto.Endereco;
import jakarta.validation.Valid;

public record CriarDenunciaMulherRequestDTO(@Valid Endereco endereco) {

}
