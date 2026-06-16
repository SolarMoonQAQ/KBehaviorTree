package cn.solarmoon.kbehaviortree

import kotlinx.serialization.Serializable

@Serializable
data class TreeNodeResult<Intent>(
    val status: Status,
    val intents: List<Intent> = emptyList()
)
