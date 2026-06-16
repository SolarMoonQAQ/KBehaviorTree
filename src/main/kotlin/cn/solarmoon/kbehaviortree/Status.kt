package cn.solarmoon.kbehaviortree

import kotlinx.serialization.Serializable

@Serializable
enum class Status {
    SUCCESS, RUNNING, FAILURE
}