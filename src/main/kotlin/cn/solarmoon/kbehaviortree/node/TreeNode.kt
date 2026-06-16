package cn.solarmoon.kbehaviortree.node

import cn.solarmoon.kbehaviortree.Status
import kotlinx.serialization.Polymorphic
import kotlinx.serialization.Serializable

@Serializable
sealed interface TreeNode

@Serializable
sealed interface Composite : TreeNode
@Serializable
sealed interface Decorator : TreeNode

@Polymorphic
interface Task: TreeNode

fun TreeNode.execute(taskExecutor: (Task) -> Status): Status = when (this) {
    is Composite -> executeComposite(this) {
        it.execute(taskExecutor)
    }
    is Decorator -> executeDecorator(this, taskExecutor)
    is Task -> taskExecutor(this)
}