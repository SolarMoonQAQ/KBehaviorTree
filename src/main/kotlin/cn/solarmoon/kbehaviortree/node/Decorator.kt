package cn.solarmoon.kbehaviortree.node

import cn.solarmoon.kbehaviortree.Status
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("inverter")
data class Inverter(val child: TreeNode) : Decorator

fun Inverter.execute(taskExecutor: (Task) -> Status): Status = child.execute(taskExecutor).reverse()

fun executeDecorator(node: Decorator, taskExecutor: (Task) -> Status): Status = when (node) {
    is Inverter -> node.execute(taskExecutor)
}