package cn.solarmoon.kbehaviortree.node

import cn.solarmoon.kbehaviortree.TreeNodeResult
import kotlinx.serialization.Polymorphic
import kotlinx.serialization.Serializable

@Serializable
sealed interface TreeNode

@Serializable
sealed interface Composite : TreeNode

@Polymorphic
interface Task: TreeNode

fun <Intent> TreeNode.execute(taskExecutor: (Task) -> TreeNodeResult<Intent>): TreeNodeResult<Intent> = when (this) {
    is Composite -> executeComposite(this) {
        it.execute(taskExecutor)
    }
    is Task -> taskExecutor(this)
}