package io.github.mihaianon00.dexmate.core

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NightscoutTest {
    private lateinit var server: MockWebServer
    private val client = NightscoutClient(allowHttpForTests = true)
    private val one = """[{"date":1,"sgv":100,"direction":"Flat"}]"""

    @Before fun start() { server = MockWebServer().apply { start() } }
    @After fun stop() { server.shutdown() }

    private fun url() = server.url("/").toString()
    private fun enqueue(code: Int, body: String = "") = server.enqueue(MockResponse().setResponseCode(code).setBody(body))

    @Test fun requestsSgvJsonWithCount6() {
        enqueue(200, one)
        client.fetch(url(), null, false)
        assertEquals("/api/v1/entries/sgv.json?count=6", server.takeRequest().path)
    }

    @Test fun hashesPlainSecret() {
        enqueue(200, one)
        client.fetch(url(), "hunter2", false)
        val req = server.takeRequest()
        assertEquals("f3bbbd66a63d4bf1747940578ec3d0103530e21d", req.getHeader("api-secret"))
        assertNull(req.requestUrl!!.queryParameter("token"))
    }

    @Test fun sendsAccessTokenAsQuery() {
        enqueue(200, one)
        client.fetch(url(), "reader-0123456789abcdef", false)
        val req = server.takeRequest()
        assertEquals("reader-0123456789abcdef", req.requestUrl!!.queryParameter("token"))
        assertNull(req.getHeader("api-secret"))
    }

    @Test fun fallsBackToPublicOn401() {
        enqueue(401)
        enqueue(200, one)
        val r = client.fetch(url(), "wrong", false)
        assertEquals(FetchResult.Ok(listOf(Sgv(1, 100.0, "Flat")), secretRejected = true), r)
        server.takeRequest()
        assertNull(server.takeRequest().getHeader("api-secret"))
    }

    @Test fun skipsSecretWhenRejectedBefore() {
        enqueue(200, one)
        val r = client.fetch(url(), "wrong", true)
        assertEquals(1, server.requestCount)
        assertNull(server.takeRequest().getHeader("api-secret"))
        assertEquals(true, (r as FetchResult.Ok).secretRejected)
    }

    @Test fun deniedWithoutSecret() {
        enqueue(401)
        assertEquals(FetchResult.Failed(FetchError.AccessDenied), client.fetch(url(), null, false))
    }

    @Test fun deniedEvenAfterRetry() {
        enqueue(401)
        enqueue(401)
        assertEquals(FetchResult.Failed(FetchError.AccessDenied), client.fetch(url(), "wrong", false))
    }

    @Test fun httpError() {
        enqueue(503)
        assertEquals(FetchResult.Failed(FetchError.Http(503)), client.fetch(url(), null, false))
    }

    @Test fun emptyArray() {
        enqueue(200, "[]")
        assertEquals(FetchResult.Failed(FetchError.NoReadings), client.fetch(url(), null, false))
    }

    @Test fun oneEntryNoDirectionFloatSgv() {
        enqueue(200, """[{"date":5,"sgv":101.0}]""")
        val r = client.fetch(url(), null, false) as FetchResult.Ok
        assertEquals(listOf(Sgv(5, 101.0, null)), r.entries)
        assertNull(deltaMgdl(r.entries))
    }

    @Test fun skipsEntriesWithoutSgv() {
        enqueue(200, """[{"date":2,"mbg":90},{"date":1,"sgv":100}]""")
        val r = client.fetch(url(), null, false) as FetchResult.Ok
        assertEquals(listOf(Sgv(1, 100.0, null)), r.entries)
    }

    @Test fun newestFirstAndDelta() {
        enqueue(200, """[{"date":1,"sgv":100},{"date":2,"sgv":104}]""")
        val r = client.fetch(url(), null, false) as FetchResult.Ok
        assertEquals(2L, r.entries.first().timeMs)
        assertEquals(4.0, deltaMgdl(r.entries)!!, 1e-9)
    }

    @Test fun badJson() {
        enqueue(200, "<html>")
        assertEquals(FetchResult.Failed(FetchError.BadResponse), client.fetch(url(), null, false))
    }

    @Test fun networkError() {
        val dead = url()
        server.shutdown()
        assertEquals(FetchResult.Failed(FetchError.Network), client.fetch(dead, null, false))
    }

    @Test fun normalizesUrl() {
        assertEquals("https://example.org", normalizeUrl(" example.org/ "))
        assertEquals("https://a.b", normalizeUrl("https://a.b//"))
        assertNull(normalizeUrl("  "))
    }

    @Test fun refusesHttp() {
        assertEquals(FetchResult.Failed(FetchError.InsecureUrl), NightscoutClient().fetch("http://a.b", null, false))
    }

    @Test fun missingUrl() {
        assertEquals(FetchResult.Failed(FetchError.NoUrl), client.fetch("", null, false))
    }

    @Test fun sha1Hex() = assertTrue(sha1Hex("hunter2") == "f3bbbd66a63d4bf1747940578ec3d0103530e21d")
}
