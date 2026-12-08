package com.maismaes.com.br.entities.denuncia;

public enum StatusAnaliseAudio {
  PENDENTE,
  PROCESSANDO,
  CONCLUIDA,
  ERRO,
  // Usado no áudio COMPLETO, que não é enviado para análise (os pedaços já são analisados).
  NAO_APLICAVEL
}
