package com.littleblackbox.app.ui

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.snapshots.SnapshotStateList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 二级页面回退栈的编解码与保存器测试。 */
class ScreenEncodingTest {

    private val allScreens: List<Screen> = listOf(
        Screen.Post(1234567890123L),
        Screen.Topic(42L, "原神"),
        Screen.Topic(7L, ""),
        Screen.User("19162052", "盒友"),
        Screen.User("u:1", ""),
        Screen.Game(730L, "反恐精英：全球攻势", "pc"),
        Screen.Game(2507950L, "", "console"),
        Screen.AllCategories,
        Screen.Following,
        Screen.Followers,
        Screen.FavFolders,
        Screen.FavFolderLinks("folder_1", "我的收藏: 游戏 / 测试"),
        Screen.Publish(),
        Screen.Publish(9988776655L),
        Screen.Publish(9988776655L, asDraft = true),
        Screen.Login,
        Screen.Settings,
        Screen.About,
        Screen.Messages,
        Screen.History,
        Screen.Drafts,
        Screen.Changelog,
        Screen.GameLibrary,
        Screen.Web("https://www.xiaoheihe.cn/app/bbs/link/abc123", "帖子详情"),
        Screen.Web("https://github.com/lishuocoder/WanJu/releases", ""),
    )

    @Test
    fun encodeThenDecode_roundTripsEveryScreen() {
        for (screen in allScreens) {
            assertEquals(screen, decodeScreen(screen.encodeToString()))
        }
    }

    @Test
    fun encode_keepsSpecialCharactersInNames() {
        val topic = Screen.Topic(9L, "名称里有 : | , 和 空格")
        val user = Screen.User("12", "昵称|带竖线:和冒号")
        assertEquals(topic, decodeScreen(topic.encodeToString()))
        assertEquals(user, decodeScreen(user.encodeToString()))
    }

    @Test
    fun decode_unknownOrMalformedReturnsNull() {
        assertNull(decodeScreen(""))
        assertNull(decodeScreen("unknown:1"))
        assertNull(decodeScreen("post"))
        assertNull(decodeScreen("post\u001Fnot_a_number"))
        assertNull(decodeScreen("topic\u001Fxx\u001Fname"))
        assertNull(decodeScreen("web"))
        assertNull(decodeScreen("web\u001F\u001F标题"))
    }

    @Test
    fun stackSaver_savesAndRestoresWholeStack() {
        val stack: SnapshotStateList<Screen> = androidx.compose.runtime.mutableStateListOf(
            Screen.Post(1L),
            Screen.Topic(2L, "话题"),
            Screen.Login,
        )
        val scope = object : SaverScope {
            override fun canBeSaved(value: Any): Boolean = true
        }
        val saved = with(ScreenStackSaver) {
            with(scope) { save(stack) }
        } as? List<*>
        assertEquals(3, saved?.size)
        val restored = ScreenStackSaver.restore(saved!!)
        assertEquals(stack.toList(), restored?.toList())
    }
}
