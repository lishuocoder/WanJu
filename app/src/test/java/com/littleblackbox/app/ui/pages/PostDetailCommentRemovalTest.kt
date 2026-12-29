package com.littleblackbox.app.ui.pages

import com.littleblackbox.app.data.Comment
import com.littleblackbox.app.data.CommentFloor
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.PostDetail
import com.littleblackbox.app.data.UserBrief
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 评论删除后的本地移除规则（不再重新拉取第一页，避免丢失已翻出的楼层）：
 * - 删整条楼层：按 root.id 移除并把 totalFloorNum 减一；
 * - 删楼中楼回复：只在已展开的楼中楼里移除，并把所在楼层的 childNum 减一。
 */
class PostDetailCommentRemovalTest {

    private fun comment(id: Long, childNum: Int = 0) = Comment(
        id = id,
        user = UserBrief("", "", ""),
        text = "c$id",
        childNum = childNum,
    )

    private fun detail(vararg floors: CommentFloor, total: Int = floors.size) = PostDetail(
        link = LinkItem(linkId = 1L),
        floors = floors.toList(),
        totalFloorNum = total,
    )

    @Test
    fun removeDeletedFloor_removesFloorAndDecrementsTotal() {
        val d = detail(CommentFloor(comment(10, childNum = 2), emptyList()), CommentFloor(comment(11), emptyList()), total = 5)
        val removed = removeDeletedFloor(d, 10L)!!
        assertEquals(listOf(11L), removed.floors.map { it.root.id })
        assertEquals(4, removed.totalFloorNum)
        // 不修改原对象
        assertEquals(2, d.floors.size)
    }

    @Test
    fun removeDeletedFloor_returnsNullWhenAbsentOrNoDetail() {
        val d = detail(CommentFloor(comment(10), emptyList()))
        assertNull(removeDeletedFloor(d, 999L))
        assertNull(removeDeletedFloor(null, 10L))
    }

    @Test
    fun removeDeletedFloor_totalNeverGoesNegative() {
        val d = detail(CommentFloor(comment(10), emptyList()), total = 0)
        assertEquals(0, removeDeletedFloor(d, 10L)!!.totalFloorNum)
    }

    @Test
    fun removeDeletedReply_removesFromExpandedSubRepliesAndReturnsFloorId() {
        val states = mutableMapOf(
            10L to SubState(expanded = true, replies = listOf(comment(101), comment(102))),
            20L to SubState(expanded = true, replies = listOf(comment(201))),
        )
        val floorId = removeDeletedReply(states, 102L)
        assertEquals(10L, floorId)
        assertEquals(listOf(101L), states.getValue(10L).replies.map { it.id })
        assertEquals(listOf(201L), states.getValue(20L).replies.map { it.id })
        // 保留其余展开状态
        assertEquals(true, states.getValue(10L).expanded)
    }

    @Test
    fun removeDeletedReply_returnsNullWhenNotExpanded() {
        val states = mutableMapOf(10L to SubState(expanded = false))
        assertNull(removeDeletedReply(states, 101L))
    }

    @Test
    fun decrementFloorChildNum_decrementsOnlyTargetFloor() {
        val d = detail(
            CommentFloor(comment(10, childNum = 3), emptyList()),
            CommentFloor(comment(20, childNum = 1), emptyList()),
        )
        val updated = decrementFloorChildNum(d, 10L)!!
        assertEquals(2, updated.floors[0].root.childNum)
        assertEquals(1, updated.floors[1].root.childNum)
        // 已经是 0 时不再减
        val zero = decrementFloorChildNum(updated.copy(floors = listOf(CommentFloor(comment(10, childNum = 0), emptyList()))), 10L)!!
        assertEquals(0, zero.floors[0].root.childNum)
        assertNull(decrementFloorChildNum(null, 10L))
    }
}
