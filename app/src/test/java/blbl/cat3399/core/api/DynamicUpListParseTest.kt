package blbl.cat3399.core.api

import blbl.cat3399.testutil.json.TestJSONArray
import blbl.cat3399.testutil.json.TestJSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicUpListParseTest {
    private class WrapObj(
        private val raw: TestJSONObject,
    ) : BiliApi.DynamicJsonObj {
        override fun optInt(name: String, fallback: Int): Int = raw.optInt(name, fallback)

        override fun optLong(name: String, fallback: Long): Long = raw.optLong(name, fallback)

        override fun optString(name: String, fallback: String): String = raw.optString(name, fallback)

        override fun optBoolean(name: String, fallback: Boolean): Boolean = raw.optBoolean(name, fallback)

        override fun optObj(name: String): BiliApi.DynamicJsonObj? = raw.optJSONObject(name)?.let(::WrapObj)

        override fun optArr(name: String): BiliApi.DynamicJsonArr? = raw.optJSONArray(name)?.let(::WrapArr)
    }

    private class WrapArr(
        private val raw: TestJSONArray,
    ) : BiliApi.DynamicJsonArr {
        override fun length(): Int = raw.length()

        override fun optObj(index: Int): BiliApi.DynamicJsonObj? = raw.optJSONObject(index)?.let(::WrapObj)
    }

    @Test
    fun parseDynamicUpListPortalResponse_parsesItemsUpdatesAndOffset() {
        val items =
            TestJSONArray()
                .put(
                    TestJSONObject()
                        .put("mid", 3747585827277197L)
                        .put("uname", "阿莉西娅诺伦")
                        .put("face", "https://i0.hdslb.com/a.jpg")
                        .put("has_update", true),
                )
                .put(
                    TestJSONObject()
                        .put("mid", 245869L)
                        .put("uname", "尚在天国EX")
                        .put("face", "https://i1.hdslb.com/b.jpg")
                        .put("has_update", false),
                )
        val root =
            TestJSONObject()
                .put("code", 0)
                .put(
                    "data",
                    TestJSONObject().put(
                        "up_list",
                        TestJSONObject()
                            .put("items", items)
                            .put("offset", "KLUv/QQA6QYAGtoBm4iMA=="),
                    ),
                )

        val page = BiliApi.parseDynamicUpListPortalResponse(WrapObj(root))
        assertEquals(2, page.items.size)
        assertEquals(3747585827277197L, page.items[0].mid)
        assertEquals("阿莉西娅诺伦", page.items[0].name)
        assertEquals("https://i0.hdslb.com/a.jpg", page.items[0].avatarUrl)
        assertEquals(setOf(3747585827277197L), page.recentUpdateMids)
        assertEquals("KLUv/QQA6QYAGtoBm4iMA==", page.nextOffset)
        assertTrue(page.hasMore)
    }

    @Test
    fun parseDynamicUpListMoreResponse_parsesStringMidAndEndState() {
        val items =
            TestJSONArray().put(
                TestJSONObject()
                    .put("mid", "3546963257591912")
                    .put("uname", "香菜啵啵奶茶_")
                    .put("face", "https://i2.hdslb.com/c.jpg")
                    .put("has_update", false),
            )
        val root =
            TestJSONObject()
                .put("code", 0)
                .put(
                    "data",
                    TestJSONObject()
                        .put("items", items)
                        .put("offset", "")
                        .put("has_more", false),
                )

        val page = BiliApi.parseDynamicUpListMoreResponse(WrapObj(root))
        assertEquals(1, page.items.size)
        assertEquals(3546963257591912L, page.items[0].mid)
        assertEquals("香菜啵啵奶茶_", page.items[0].name)
        assertTrue(page.recentUpdateMids.isEmpty())
        assertNull(page.nextOffset)
        assertFalse(page.hasMore)
    }
}
