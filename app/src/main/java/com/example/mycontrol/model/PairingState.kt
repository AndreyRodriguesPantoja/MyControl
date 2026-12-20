package com.example.mycontrol.model


sealed interface PairingState {
    data object EnterIp : PairingState
    data object Connecting : PairingState
    data object WaitingPin : PairingState
    data object Validating : PairingState
    data object Paired : PairingState
    data class Error(val message: String) : PairingState

    data object WaitingApproval : PairingState
}