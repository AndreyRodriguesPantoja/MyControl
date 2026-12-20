package com.example.mycontrol.data

interface PairingRepository {
    /** Conecta na TV e faz ela exibir o PIN. */
    suspend fun startPairing(ip: String): Result<Unit>

    /** Envia o PIN digitado pelo usuário. */
    suspend fun submitPin(pin: String): Result<Unit>
}