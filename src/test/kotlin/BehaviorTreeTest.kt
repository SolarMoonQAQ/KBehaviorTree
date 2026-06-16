package cn.solarmoon.kbehaviortree

import cn.solarmoon.kbehaviortree.node.ParallelPolicy
import cn.solarmoon.kbehaviortree.node.Task
import cn.solarmoon.kbehaviortree.node.execute
import kotlin.test.Test
import kotlin.test.assertEquals

class BehaviorTreeLogicTest {

    // 1. 模拟任务节点
    private data class MockTask(val id: String, val returnStatus: Status) : Task

    // 2. 执行追踪器
    private val executedTaskIds = mutableListOf<String>()

    // 3. 匹配源码签名的执行器： (Task) -> Status
    private val taskExecutor: (Task) -> Status = { task ->
        if (task is MockTask) {
            executedTaskIds.add(task.id)
            task.returnStatus
        } else {
            Status.FAILURE
        }
    }

    private fun resetTracker() {
        executedTaskIds.clear()
    }

    // ==========================================
    // Sequence (顺序节点) 测试
    // 标准：依次执行，遇到 FAILURE 或 RUNNING 立即返回。全部 SUCCESS 才返回 SUCCESS。
    // ==========================================

    @Test
    fun `Sequence - All SUCCESS returns SUCCESS`() {
        resetTracker()
        val tree = sequenceTree {
            +MockTask("A", Status.SUCCESS)
            +MockTask("B", Status.SUCCESS)
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.SUCCESS, result)
        assertEquals(listOf("A", "B"), executedTaskIds)
    }

    @Test
    fun `Sequence - Short-circuits on FAILURE`() {
        resetTracker()
        val tree = sequenceTree {
            +MockTask("A", Status.SUCCESS)
            +MockTask("B", Status.FAILURE)
            +MockTask("C", Status.SUCCESS) // 应被跳过
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.FAILURE, result)
        assertEquals(listOf("A", "B"), executedTaskIds)
    }

    @Test
    fun `Sequence - Short-circuits on RUNNING`() {
        resetTracker()
        val tree = sequenceTree {
            +MockTask("A", Status.SUCCESS)
            +MockTask("B", Status.RUNNING)
            +MockTask("C", Status.SUCCESS) // 应被跳过
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.RUNNING, result)
        assertEquals(listOf("A", "B"), executedTaskIds)
    }

    // ==========================================
    // Selector (选择节点) 测试
    // 标准：依次执行，遇到 SUCCESS 或 RUNNING 立即返回。全部 FAILURE 才返回 FAILURE。
    // ==========================================

    @Test
    fun `Selector - All FAILURE returns FAILURE`() {
        resetTracker()
        val tree = selectorTree {
            +MockTask("A", Status.FAILURE)
            +MockTask("B", Status.FAILURE)
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.FAILURE, result)
        assertEquals(listOf("A", "B"), executedTaskIds)
    }

    @Test
    fun `Selector - Short-circuits on SUCCESS`() {
        resetTracker()
        val tree = selectorTree {
            +MockTask("A", Status.FAILURE)
            +MockTask("B", Status.SUCCESS)
            +MockTask("C", Status.FAILURE) // 应被跳过
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.SUCCESS, result)
        assertEquals(listOf("A", "B"), executedTaskIds)
    }

    @Test
    fun `Selector - Short-circuits on RUNNING`() {
        resetTracker()
        val tree = selectorTree {
            +MockTask("A", Status.FAILURE)
            +MockTask("B", Status.RUNNING)
            +MockTask("C", Status.SUCCESS) // 应被跳过
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.RUNNING, result)
        assertEquals(listOf("A", "B"), executedTaskIds)
    }

    // ==========================================
    // Parallel (并行节点) 测试
    // 标准：无短路逻辑，总是会 map 遍历所有子节点。
    // AND 策略：有 FAILURE 则 FAILURE，全 SUCCESS 则 SUCCESS，否则 RUNNING。
    // OR 策略：有 SUCCESS 则 SUCCESS，全 FAILURE 则 FAILURE，否则 RUNNING。
    // ==========================================

    @Test
    fun `Parallel AND - Evaluates all, returns FAILURE if any fails`() {
        resetTracker()
        val tree = parallelTree(ParallelPolicy.AND) {
            +MockTask("A", Status.SUCCESS)
            +MockTask("B", Status.FAILURE)
            +MockTask("C", Status.SUCCESS) // 不短路，必须执行
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.FAILURE, result)
        assertEquals(listOf("A", "B", "C"), executedTaskIds) // 验证没有短路
    }

    @Test
    fun `Parallel AND - Returns RUNNING if no FAILURE and not all SUCCESS`() {
        resetTracker()
        val tree = parallelTree(ParallelPolicy.AND) {
            +MockTask("A", Status.SUCCESS)
            +MockTask("B", Status.RUNNING)
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.RUNNING, result)
        assertEquals(listOf("A", "B"), executedTaskIds)
    }

    @Test
    fun `Parallel OR - Evaluates all, returns SUCCESS if any succeeds`() {
        resetTracker()
        val tree = parallelTree(ParallelPolicy.OR) {
            +MockTask("A", Status.FAILURE)
            +MockTask("B", Status.SUCCESS)
            +MockTask("C", Status.FAILURE) // 不短路，必须执行
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.SUCCESS, result)
        assertEquals(listOf("A", "B", "C"), executedTaskIds) // 验证没有短路
    }

    @Test
    fun `Parallel OR - Returns RUNNING if no SUCCESS and not all FAILURE`() {
        resetTracker()
        val tree = parallelTree(ParallelPolicy.OR) {
            +MockTask("A", Status.FAILURE)
            +MockTask("B", Status.RUNNING)
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.RUNNING, result)
        assertEquals(listOf("A", "B"), executedTaskIds)
    }

    // ==========================================
    // 嵌套组合 (Nested Composites) 测试
    // 测试 DSL 嵌套构建及深度执行是否正常
    // ==========================================

    @Test
    fun `Nested Composites - Selector containing Sequence`() {
        resetTracker()
        val tree = selectorTree {
            sequence {
                +MockTask("A1", Status.SUCCESS)
                +MockTask("A2", Status.FAILURE) // 导致第一颗树 Sequence 返回 FAILURE
            }
            sequence {
                +MockTask("B1", Status.SUCCESS)
                +MockTask("B2", Status.SUCCESS) // 第二颗树返回 SUCCESS
            }
            +MockTask("C1", Status.FAILURE) // Selector 短路，不执行
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.SUCCESS, result)
        // 验证执行轨迹
        assertEquals(listOf("A1", "A2", "B1", "B2"), executedTaskIds)
    }
}