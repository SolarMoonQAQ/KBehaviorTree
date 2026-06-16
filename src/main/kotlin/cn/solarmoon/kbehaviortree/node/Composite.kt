package cn.solarmoon.kbehaviortree.node

import cn.solarmoon.kbehaviortree.TreeNodeResult
import cn.solarmoon.kbehaviortree.Status
import kotlinx.serialization.Serializable

@Serializable
enum class ParallelPolicy { AND, OR }

@Serializable
data class Sequence(val children: List<TreeNode> = emptyList()) : Composite
@Serializable
data class Selector(val children: List<TreeNode> = emptyList()) : Composite
@Serializable
data class Parallel(val children: List<TreeNode> = emptyList(), val policy: ParallelPolicy = ParallelPolicy.AND) : Composite

fun <Intent> Sequence.execute(nodeExecutor: (TreeNode) -> TreeNodeResult<Intent>): TreeNodeResult<Intent> {
    val accumulatedIntents = mutableListOf<Intent>()
    for (child in children) {
        val result = nodeExecutor(child)
        accumulatedIntents.addAll(result.intents)
        if (result.status != Status.SUCCESS) {
            return TreeNodeResult(result.status, accumulatedIntents)
        }
    }
    return TreeNodeResult(Status.SUCCESS, accumulatedIntents)
}

fun <Intent> Selector.execute(nodeExecutor: (TreeNode) -> TreeNodeResult<Intent>): TreeNodeResult<Intent> {
    val accumulatedIntents = mutableListOf<Intent>()
    for (child in children) {
        val result = nodeExecutor(child)
        accumulatedIntents.addAll(result.intents)
        if (result.status != Status.FAILURE) {
            return TreeNodeResult(result.status, accumulatedIntents)
        }
    }
    return TreeNodeResult(Status.FAILURE, accumulatedIntents)
}

fun <Intent> Parallel.execute(nodeExecutor: (TreeNode) -> TreeNodeResult<Intent>): TreeNodeResult<Intent> {
    val results = children.map { nodeExecutor(it) }

    val allIntents = results.flatMap { it.intents }
    val statuses = results.map { it.status }

    return when (policy) {
        ParallelPolicy.AND -> {
            if (statuses.any { it == Status.FAILURE }) TreeNodeResult(Status.FAILURE, allIntents)
            else if (statuses.all { it == Status.SUCCESS }) TreeNodeResult(Status.SUCCESS, allIntents)
            else TreeNodeResult(Status.RUNNING, allIntents)
        }
        ParallelPolicy.OR -> {
            if (statuses.any { it == Status.SUCCESS }) TreeNodeResult(Status.SUCCESS, allIntents)
            else if (statuses.all { it == Status.FAILURE }) TreeNodeResult(Status.FAILURE, allIntents)
            else TreeNodeResult(Status.RUNNING, allIntents)
        }
    }
}

fun <Intent> executeComposite(node: Composite, nodeExecutor: (TreeNode) -> TreeNodeResult<Intent>) = when (node) {
    is Sequence -> node.execute(nodeExecutor)
    is Selector -> node.execute(nodeExecutor)
    is Parallel -> node.execute(nodeExecutor)
}