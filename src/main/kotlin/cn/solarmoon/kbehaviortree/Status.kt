package cn.solarmoon.kbehaviortree

import kotlinx.serialization.Serializable

@Serializable
enum class Status {
    SUCCESS, RUNNING, FAILURE;

    fun reverse() = when (this) {
        SUCCESS -> FAILURE
        FAILURE -> SUCCESS
        RUNNING -> RUNNING
    }

    companion object {
        fun condition(bool: Boolean) = if (bool) SUCCESS else FAILURE
    }
}