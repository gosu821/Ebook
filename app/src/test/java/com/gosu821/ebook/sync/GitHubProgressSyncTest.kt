package com.gosu821.ebook.sync

import com.gosu821.ebook.progress.Entry
import com.gosu821.ebook.progress.ProgressLog
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

private fun getBody(log: ProgressLog, sha: String = "sha1") =
    """{"sha":"$sha","content":"${Base64.getMimeEncoder().encodeToString(log.toJson().toByteArray())}","encoding":"base64"}"""

private fun putBodyJson(raw: String) = Json.parseToJsonElement(raw).jsonObject

private fun decodePut(raw: String): ProgressLog =
    ProgressLog.fromJson(String(Base64.getDecoder().decode(putBodyJson(raw)["content"]!!.jsonPrimitive.content)))

class GitHubProgressSyncTest {
    private val local = ProgressLog(entries = mapOf("lesson:a" to Entry("1", 100)))

    private fun sync(server: MockWebServer) = GitHubProgressSync(OkHttpClient(), server.url("").toString().trimEnd('/'))

    @Test
    fun sync_noToken() = runTest {
        MockWebServer().use { s -> assertEquals(SyncResult.NoToken, sync(s).sync(local, null)) }
    }

    @Test
    fun sync_createsFileWhen404() = runTest {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
            s.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
            s.enqueue(MockResponse().setResponseCode(201).setBody("{}"))
            val r = sync(s).sync(local, "tok") as SyncResult.Synced
            assertTrue(r.pushed)
            val get = s.takeRequest()
            assertEquals("/repos/gosu821/ebook-progress/contents/progress.json", get.path)
            assertEquals("Bearer tok", get.getHeader("Authorization"))
            assertEquals("/repos/gosu821/ebook-progress", s.takeRequest().path)
            val put = s.takeRequest()
            assertEquals("PUT", put.method)
            val body = put.body.readUtf8()
            assertFalse("sha" in putBodyJson(body))
            assertEquals(local, decodePut(body))
        }
    }

    @Test
    fun sync_mergesAndPushesWithSha() = runTest {
        MockWebServer().use { s ->
            val remote = ProgressLog(entries = mapOf("lesson:b" to Entry("1", 50)))
            s.enqueue(MockResponse().setBody(getBody(remote, sha = "abc")))
            s.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
            val r = sync(s).sync(local, "tok") as SyncResult.Synced
            assertEquals(setOf("lesson:a", "lesson:b"), r.log.entries.keys)
            s.takeRequest()
            val body = s.takeRequest().body.readUtf8()
            assertEquals("abc", putBodyJson(body)["sha"]!!.jsonPrimitive.content)
            assertEquals(r.log, decodePut(body))
        }
    }

    @Test
    fun sync_noPushWhenUnchanged() = runTest {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setBody(getBody(local)))
            val r = sync(s).sync(local, "tok") as SyncResult.Synced
            assertFalse(r.pushed)
            assertEquals(1, s.requestCount)
        }
    }

    @Test
    fun sync_retriesOnceOn409() = runTest {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setBody(getBody(ProgressLog(), sha = "s1")))
            s.enqueue(MockResponse().setResponseCode(409).setBody("{}"))
            val newer = ProgressLog(entries = mapOf("lesson:c" to Entry("1", 9)))
            s.enqueue(MockResponse().setBody(getBody(newer, sha = "s2")))
            s.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
            val r = sync(s).sync(local, "tok") as SyncResult.Synced
            assertEquals(setOf("lesson:a", "lesson:c"), r.log.entries.keys)
            assertEquals(4, s.requestCount)
        }
    }

    @Test
    fun sync_401IsAuthError() = runTest {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(401).setBody("{}"))
            assertTrue(sync(s).sync(local, "bad") is SyncResult.AuthError)
        }
    }

    @Test
    fun sync_offline() = runTest {
        val r = GitHubProgressSync(OkHttpClient(), "http://127.0.0.1:1").sync(local, "tok")
        assertEquals(SyncResult.Offline, r)
    }

    @Test
    fun sync_parsesRealGitHubShapedResponse() = runTest {
        val pretty = "{\n  \"entries\": {\n    \"lesson:bp-01\": {\n      \"d\": false,\n      \"t\": 1796788401799,\n      \"v\": \"1\"\n    }\n  },\n  \"schema\": 1\n}\n"
        val b64 = java.util.Base64.getMimeEncoder(60, "\n".toByteArray()).encodeToString(pretty.toByteArray()) + "\n"
        val body = """{"name":"progress.json","path":"progress.json","sha":"8eb3","size":${pretty.length},"encoding":"base64","type":"file","content":${Json.encodeToString(kotlinx.serialization.json.JsonPrimitive.serializer(), kotlinx.serialization.json.JsonPrimitive(b64))},"_links":{"self":"x"}}"""
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setBody(body))
            val r = sync(s).sync(ProgressLog(), "tok")
            assertTrue(r is SyncResult.Synced)
            assertEquals("1", (r as SyncResult.Synced).log.entries["lesson:bp-01"]?.v)
        }
    }

    @Test
    fun sync_unexpectedResponseIsFailedNotCrash() = runTest {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setBody("not json"))
            val r = sync(s).sync(ProgressLog(), "tok")
            assertTrue(r is SyncResult.Failed)
        }
    }

    @Test
    fun sync_readOkButWriteDenied_saysCannotWrite() = runTest {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setBody(getBody(ProgressLog(), sha = "s1")))
            s.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))
            val r = sync(s).sync(local, "tok")
            assertTrue(r is SyncResult.AuthError)
            assertTrue((r as SyncResult.AuthError).message.contains("KHÔNG GHI"))
        }
    }

    @Test
    fun sync_repoNotVisible_saysCannotSee() = runTest {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
            s.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
            val r = sync(s).sync(local, "tok")
            assertTrue((r as SyncResult.AuthError).message.contains("không thấy"))
        }
    }

    @Test
    fun sync_stripsWhitespaceInsideToken() = runTest {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setBody(getBody(local)))
            sync(s).sync(local, " to\nk ")
            assertEquals("Bearer tok", s.takeRequest().getHeader("Authorization"))
        }
    }
}
