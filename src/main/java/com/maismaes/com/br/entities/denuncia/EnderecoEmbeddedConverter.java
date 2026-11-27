package com.maismaes.com.br.entities.denuncia;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Converter(autoApply = true)
public class EnderecoEmbeddedConverter implements AttributeConverter<EnderecoEmbedded, String> {

  private static final ObjectMapper objectMapper = new ObjectMapper();

  @Override
  public String convertToDatabaseColumn(EnderecoEmbedded attribute) {
    if (attribute == null) {
      return null;
    }
    try {
      return objectMapper.writeValueAsString(attribute);
    } catch (Exception e) {
      log.error("[EnderecoEmbeddedConverter] Erro ao serializar EnderecoEmbedded", e);
      throw new RuntimeException("Erro ao serializar EnderecoEmbedded", e);
    }
  }

  @Override
  public EnderecoEmbedded convertToEntityAttribute(String dbData) {
    if (dbData == null || dbData.isEmpty()) {
      return null;
    }
    try {
      return objectMapper.readValue(dbData, EnderecoEmbedded.class);
    } catch (Exception e) {
      log.error("[EnderecoEmbeddedConverter] Erro ao desserializar EnderecoEmbedded", e);
      throw new RuntimeException("Erro ao desserializar EnderecoEmbedded", e);
    }
  }
}
