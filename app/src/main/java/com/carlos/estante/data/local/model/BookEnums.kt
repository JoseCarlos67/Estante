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

@Serializable
enum class CharacterRole(val label: String) {
    PROTAGONIST("Protagonista"),
    ANTAGONIST("Antagonista"),
    ALLY("Aliado"),
    FAMILY("Família"),
    MENTOR("Mentor"),
    ROMANCE("Romance"),
    RIVAL("Rival"),
    HISTORICAL("Histórico / Filósofo"),
    FACTION("Facção / Grupo"),
    SUPPORTING("Secundário")
}

@Serializable
enum class RelationType(val label: String) {
    FAMILY("Família"),
    ROMANCE("Romance"),
    ALLY("Aliado"),
    CONFLICT("Conflito"),
    NEUTRAL("Outro")
}
