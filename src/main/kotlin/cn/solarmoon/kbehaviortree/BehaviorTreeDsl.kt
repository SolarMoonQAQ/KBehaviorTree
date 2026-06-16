package cn.solarmoon.kbehaviortree

import cn.solarmoon.kbehaviortree.node.Parallel
import cn.solarmoon.kbehaviortree.node.ParallelPolicy
import cn.solarmoon.kbehaviortree.node.Selector
import cn.solarmoon.kbehaviortree.node.Sequence
import cn.solarmoon.kbehaviortree.node.Task
import cn.solarmoon.kbehaviortree.node.TreeNode

@DslMarker
annotation class BehaviorTreeDsl

@BehaviorTreeDsl
abstract class CompositeBuilder {
    protected val children = mutableListOf<TreeNode>()

    fun task(task: Task) {
        children.add(task)
    }

    operator fun TreeNode.unaryPlus() {
        children.add(this)
    }

    fun sequence(block: SequenceBuilder.() -> Unit) {
        children.add(SequenceBuilder().apply(block).build())
    }

    fun selector(block: SelectorBuilder.() -> Unit) {
        children.add(SelectorBuilder().apply(block).build())
    }

    fun parallel(policy: ParallelPolicy = ParallelPolicy.AND, block: ParallelBuilder.() -> Unit) {
        children.add(ParallelBuilder(policy).apply(block).build())
    }
}

class SequenceBuilder : CompositeBuilder() {
    fun build(): Sequence = Sequence(children.toList())
}

class SelectorBuilder : CompositeBuilder() {
    fun build(): Selector = Selector(children.toList())
}

class ParallelBuilder(private val policy: ParallelPolicy) : CompositeBuilder() {
    fun build(): Parallel = Parallel(children.toList(), policy)
}

fun sequenceTree(block: SequenceBuilder.() -> Unit): Sequence = SequenceBuilder().apply(block).build()
fun selectorTree(block: SelectorBuilder.() -> Unit): Selector = SelectorBuilder().apply(block).build()
fun parallelTree(policy: ParallelPolicy = ParallelPolicy.AND, block: ParallelBuilder.() -> Unit): Parallel = ParallelBuilder(policy).apply(block).build()