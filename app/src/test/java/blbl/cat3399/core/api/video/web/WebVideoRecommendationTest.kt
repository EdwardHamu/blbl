package blbl.cat3399.core.api.video.web

import blbl.cat3399.core.api.BiliApiException
import blbl.cat3399.core.api.BiliApiSource
import blbl.cat3399.core.api.video.VideoRecommendRequest
import blbl.cat3399.core.net.WbiSigner
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebVideoRecommendationTest {
    @Test
    fun recommendationUsesUnsignedEndpointAndMapsCard() = runBlocking {
        val transport = RecordingTransport(
            JSONObject(
                """
                {
                  "code": 0,
                  "message": "0",
                  "ttl": 1,
                  "data": {
                    "item": [
                      {
                        "id": 9000000012,
                        "bvid": "BV1test12345",
                        "cid": 200,
                        "goto": "av",
                        "title": "Fixture video",
                        "pic": "https://example.invalid/cover.jpg",
                        "duration": 120,
                        "owner": {"mid": 31, "name": "Fixture creator"},
                        "stat": {"view": 1200, "danmaku": 9},
                        "track_id": "fixture-track"
                      }
                    ],
                    "business_card": null
                  }
                }
                """.trimIndent(),
            ),
        )
        val request = VideoRecommendRequest(freshIdx = 3, ps = 24, fetchRow = 21)

        val page = WebVideoApi(transport).recommend(request)
        assertEquals(listOf("https://api.bilibili.com/x/web-interface/index/top/rcmd?fresh_type=3"), transport.urls)
        assertEquals(BiliApiSource.WEB, page.source)
        assertEquals(request, page.request)
        val card = page.items.single()
        assertEquals("BV1test12345", card.bvid)
        assertEquals(9_000_000_012L, card.aid)
        assertEquals(200L, card.cid)
        assertEquals("Fixture video", card.title)
        assertEquals("https://example.invalid/cover.jpg", card.coverUrl)
        assertEquals(120, card.durationSec)
        assertEquals("Fixture creator", card.ownerName)
        assertEquals(31L, card.ownerMid)
        assertEquals(1200L, card.view)
        assertEquals(9L, card.danmaku)
        assertEquals("fixture-track", card.trackId)
    }

    @Test
    fun explicitAidWinsAndOnlyAvItemsUseIdAsAFallback() = runBlocking {
        val items = JSONArray(
            """
            [
              {"bvid":"BV1test12345", "goto":"av", "aid":55, "id":99},
              {"bvid":"BV1test12346", "goto":"live", "id":100},
              {"bvid":"BV1test12347", "goto":"av", "id":0},
              {"goto":"ad", "id":102}
            ]
            """.trimIndent(),
        )
        val transport = RecordingTransport(JSONObject().put("code", 0).put("data", JSONObject().put("item", items)))

        val page = WebVideoApi(transport).recommend(VideoRecommendRequest())
        assertEquals(listOf(55L, null, null), page.items.map { it.aid })
    }

    @Test
    fun otherWebCardParsersDoNotTreatGenericIdAsAid() {
        val items = JSONArray("""[{"bvid":"BV1test12345", "goto":"av", "id":99}]""")
        assertNull(WebVideoMapper(BiliApiSource.WEB).parseVideoCards(items).single().aid)
    }

    @Test
    fun recommendationPropagatesApiErrors() = runBlocking {
        val transport = RecordingTransport(JSONObject("""{"code":-412,"message":"upstream refused"}"""))
        val error = runCatching { WebVideoApi(transport).recommend(VideoRecommendRequest()) }.exceptionOrNull()
        assertTrue(error is BiliApiException)
        assertEquals(-412, (error as BiliApiException).apiCode)
    }

    private class RecordingTransport(
        private val response: JSONObject,
    ) : WebVideoApiTransport by BiliClientWebVideoApiTransport {
        val urls = mutableListOf<String>()

        override suspend fun getJson(url: String, headers: Map<String, String>, noCookies: Boolean): JSONObject {
            urls += url
            assertEquals(
                mapOf("Accept" to "*/*", "Accept-Language" to "zh-CN,zh;q=0.9", "DNT" to "1"),
                headers,
            )
            assertFalse(noCookies)
            return response
        }

        override suspend fun ensureWbiKeys(): WbiSigner.Keys = error("Web recommendation must not fetch WBI keys")

        override fun signedWbiUrl(path: String, params: Map<String, String>, keys: WbiSigner.Keys): String =
            error("Web recommendation must not be WBI-signed")
    }
}
