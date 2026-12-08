package com.maismaes.com.br.repository;

import com.maismaes.com.br.entities.denuncia.AudioDenuncia;
import com.maismaes.com.br.entities.denuncia.TipoAudioDenuncia;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AudioDenunciaRepository extends MongoRepository<AudioDenuncia, String> {
  List<AudioDenuncia> findByDenunciaIdAndTipoOrderBySequenciaAsc(
      Long denunciaId, TipoAudioDenuncia tipo);

  Optional<AudioDenuncia> findByDenunciaIdAndTipoAndSequencia(
      Long denunciaId, TipoAudioDenuncia tipo, Integer sequencia);

  Optional<AudioDenuncia> findFirstByDenunciaIdAndTipo(Long denunciaId, TipoAudioDenuncia tipo);

  Optional<AudioDenuncia> findByIdAndDenunciaId(String id, Long denunciaId);
}
