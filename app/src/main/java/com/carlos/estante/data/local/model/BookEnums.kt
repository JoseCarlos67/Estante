package com.carlos.estante.data.local.model

import kotlinx.serialization.Serializable

@Serializable
enum class BookFormat(val label: String) {
    PHYSICAL("Físico"),
    KINDLE("Kindle"),
    MOBILE("Celular"),
    AUDIOBOOK("Audiobook")
}

@Serializable
enum class ReadingStatus(val label: String) {
    WANT_TO_READ("Quero ler"),
    READING("Lendo"),
    READ("Lido"),
    ABANDONED("Abandonado")
}

@Serializable
enum class HistoryEntryType(val label: String) {
    PROGRESS("Progresso"),
    NOTE("Nota"),
    STARTED("Início da leitura"),
    FINISHED("Leitura concluída"),
    STATUS_CHANGE("Mudança de status")
}
