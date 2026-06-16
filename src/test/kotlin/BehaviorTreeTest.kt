package node

import cn.solarmoon.kbehaviortree.TreeNodeResult
import cn.solarmoon.kbehaviortree.Status
import cn.solarmoon.kbehaviortree.node.ParallelPolicy
import cn.solarmoon.kbehaviortree.node.Task
import cn.solarmoon.kbehaviortree.node.execute
import cn.solarmoon.kbehaviortree.sequenceTree
import cn.solarmoon.kbehaviortree.selectorTree
import cn.solarmoon.kbehaviortree.parallelTree
import kotlin.test.Test
import kotlin.test.assertEquals

class BehaviorTreeTest {

    // 1. 外部业务层拓展一个 MockTask，用来注入测试数据
    private data class MockTask(
        val id: String,
        val returnStatus: Status,
        val produceIntents: List<String> = emptyList()
    ) : Task

    // 2. 运行时记录器：用来抓取哪些 Task 真正被执行了（验证短路与全量轮询）
    private val executedTaskIds = mutableListOf<String>()

    // 3. 统一的任务执行器（Lambda 实体）
    private val taskExecutor: (Task) -> TreeNodeResult<String> = { task ->
        if (task is MockTask) {
            executedTaskIds.add(task.id) // 记录执行痕迹
            TreeNodeResult(task.returnStatus, task.produceIntents)
        } else {
            TreeNodeResult(Status.FAILURE)
        }
    }

    private fun resetTracker() {
        executedTaskIds.clear()
    }

    // ==================== Sequence 顺序节点测试 ====================

    @Test
    fun `Sequence should short-circuit on first FAILURE`() {
        resetTracker()

        // 💡 运用 DSL 编排：成功 -> 失败 -> 成功（第三个应该被短路）
        val tree = sequenceTree {
            +MockTask("任务A", Status.SUCCESS, listOf("意图A"))
            +MockTask("任务B", Status.FAILURE, listOf("意图B"))
            +MockTask("任务C", Status.SUCCESS, listOf("意图C"))
        }

        // 💡 修正：调用你定义的 TreeNode.execute 扩展函数
        val result = tree.execute(taskExecutor)

        assertEquals(Status.FAILURE, result.status)
        assertEquals(listOf("任务A", "任务B"), executedTaskIds) // 任务C 没有被执行
        assertEquals(listOf("意图A", "意图B"), result.intents) // 只拿到了到失败为止的意图
    }

    @Test
    fun `Sequence should short-circuit on RUNNING`() {
        resetTracker()

        // 💡 运用 DSL 编排：成功 -> 运行中 -> 成功（第三个应该被短路）
        val tree = sequenceTree {
            +MockTask("任务A", Status.SUCCESS)
            +MockTask("任务B", Status.RUNNING)
            +MockTask("任务C", Status.SUCCESS)
        }

        val result = tree.execute(taskExecutor)

        assertEquals(Status.RUNNING, result.status)
        assertEquals(listOf("任务A", "任务B"), executedTaskIds) // 任务C 被卡住
    }

    // ==================== Selector 选择节点测试 ====================

    @Test
    fun `Selector should short-circuit on first SUCCESS`() {
        resetTracker()

        // 💡 运用 DSL 编排：失败 -> 成功 -> 失败（第三个应该被短路）
        val tree = selectorTree {
            +MockTask("任务A", Status.FAILURE, listOf("意图A"))
            +MockTask("任务B", Status.SUCCESS, listOf("意图B"))
            +MockTask("任务C", Status.FAILURE, listOf("意图C"))
        }

        val result = tree.execute(taskExecutor)

        assertEquals(Status.SUCCESS, result.status)
        assertEquals(listOf("任务A", "任务B"), executedTaskIds) // 任务C 被跳过
        assertEquals(listOf("意图A", "意图B"), result.intents)
    }

    // ==================== Parallel 并行节点测试 ====================

    @Test
    fun `Parallel AND policy must execute all children without short-circuiting`() {
        resetTracker()

        // 💡 运用 DSL 编排：AND 策略下，第一个就是 FAILURE
        val tree = parallelTree(ParallelPolicy.AND) {
            +MockTask("任务A", Status.FAILURE, listOf("意图A"))
            +MockTask("任务B", Status.SUCCESS, listOf("意图B"))
        }

        val result = tree.execute(taskExecutor)

        assertEquals(Status.FAILURE, result.status)
        // 核心断言：即使 任务A 失败了，任务B 作为并行节点，也必须在这一帧被轮询执行！
        assertEquals(listOf("任务A", "任务B"), executedTaskIds)
        assertEquals(listOf("意图A", "意图B"), result.intents)
    }

    @Test
    fun `Parallel OR policy must execute all children even after a SUCCESS`() {
        resetTracker()

        // 💡 运用 DSL 编排：OR 策略下，第一个就是 SUCCESS
        val tree = parallelTree(ParallelPolicy.OR) {
            +MockTask("任务A", Status.SUCCESS, listOf("意图A"))
            +MockTask("任务B", Status.RUNNING, listOf("意图B"))
        }

        val result = tree.execute(taskExecutor)

        assertEquals(Status.SUCCESS, result.status)
        // 核心断言：即使 任务A 已经成功触发了 OR 边界，任务B 也必须被执行，不能被惰性断掉！
        assertEquals(listOf("任务A", "任务B"), executedTaskIds)
        assertEquals(listOf("意图A", "意图B"), result.intents)
    }

    @Test
    fun `Parallel should sustain RUNNING state`() {
        resetTracker()

        // 💡 运用 DSL 编排：AND 策略下，有人 SUCCESS，有人 RUNNING
        val tree = parallelTree(ParallelPolicy.AND) {
            +MockTask("任务A", Status.SUCCESS)
            +MockTask("任务B", Status.RUNNING)
        }

        val result = tree.execute(taskExecutor)
        assertEquals(Status.RUNNING, result.status)
    }
}