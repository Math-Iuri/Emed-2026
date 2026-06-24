package com.emed.model;

public enum SyncStatus {
    PENDENTE,       // precisa ser enviado ao Google
    SINCRONIZADO,   // já criado no Google
    FALHA,          // tentou e falhou ( sem internet)
    CANCELADO,      // cancelado localmente e no Google
    NAO_SINCRONIZAR // não deve ser sincronizado com Google
}
