package cn.solarmoon.kbehaviortree.node

import cn.solarmoon.kbehaviortree.Status
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ParallelPolicy { AND, OR }

@Serializable
@SerialName("sequence")
data class Sequence(val children: List<TreeNode> = emptyList()) : Composite
@Serializable
@SerialName("selector")
data class Selector(val children: List<TreeNode> = emptyList()) : Composite
@Serializable
@SerialName("parallel")
data class Parallel(val children: List<TreeNode> = emptyList(), val policy: ParallelPolicy = ParallelPolicy.AND) : Composite

fun Sequence.execute(nodeExecutor: (TreeNode) -> Status): Status {
    for (child in children) {
        val status = nodeExecutor(child)
        if (status != Status.SUCCESS) {
            return status
        }
    }
    return Status.SUCCESS
}

fun Selector.execute(nodeExecutor: (TreeNode) -> Status): Status {
    for (child in children) {
        val status = nodeExecutor(child)
        if (status != Status.FAILURE) {
            return status
        }
    }
    return Status.FAILURE
}

fun Parallel.execute(nodeExecutor: (TreeNode) -> Status): Status {
    val statuses = children.map { nodeExecutor(it) }

    return when (policy) {
        ParallelPolicy.AND -> {
            if (statuses.any { it == Status.FAILURE }) Status.FAILURE
            else if (statuses.all { it == Status.SUCCESS }) Status.SUCCESS
            else Status.RUNNING
        }
        ParallelPolicy.OR -> {
            if (statuses.any { it == Status.SUCCESS }) Status.SUCCESS
            else if (statuses.all { it == Status.FAILURE }) Status.FAILURE
            else Status.RUNNING
        }
    }
}

fun executeComposite(node: Composite, nodeExecutor: (TreeNode) -> Status) = when (node) {
    is Sequence -> node.execute(nodeExecutor)
    is Selector -> node.execute(nodeExecutor)
    is Parallel -> node.execute(nodeExecutor)
}