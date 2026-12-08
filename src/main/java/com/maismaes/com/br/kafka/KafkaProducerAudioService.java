package com.maismaes.com.br.kafka;

import com.maismaes.com.br.dto.AudioParaAnaliseMensagemDTO;
import java.util.concurrent.CompletableFuture;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

@Service
public class KafkaProducerAudioService {

  private final KafkaTemplate<String, Object> kafkaTemplate;
  private final String topico;

  public KafkaProducerAudioService(
      KafkaTemplate<String, Object> kafkaTemplate,
      @Value("${audio-denuncia.kafka.topico}") String topico) {
    this.kafkaTemplate = kafkaTemplate;
    this.topico = topico;
  }

  // A chave é o id da denúncia para que os pedaços de uma mesma denúncia caiam na mesma partição.
  public CompletableFuture<SendResult<String, Object>> sendMessage(
      AudioParaAnaliseMensagemDTO message) {
    return kafkaTemplate.send(topico, String.valueOf(message.denunciaId()), message);
  }
}
