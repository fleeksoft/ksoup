package com.fleeksoft.ksoup.network

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.helper.DataUtil
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.parseInput
import com.fleeksoft.ksoup.parser.Parser
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.HttpHeaders

/**
 * Use to fetch and parse a HTML page.
 *
 * Use examples:
 *
 *  * `Document doc = Ksoup.parseGetRequest("http://example.com")`
 *
 * @param url URL to connect to. The protocol must be `http` or `https`.
 * @return sane HTML
 *
 */
public suspend fun Ksoup.parseGetRequest(
    url: String,
    parser: Parser = Parser.htmlParser(),
    httpClient: HttpClient? = null,
    httpRequestBuilder: HttpRequestBuilder.() -> Unit = {},
): Document = parseResponse(httpClient, parser) { client ->
    NetworkHelperKtor.get(url, client, httpRequestBuilder)
}

/**
 * Use to fetch and parse a HTML page.
 *
 * Use examples:
 *
 *  * `Document doc = Ksoup.parseSubmitRequest("http://example.com", params = mapOf("param1Key" to "param1Value"))`
 *
 * @param url URL to connect to. The protocol must be `http` or `https`.
 * @return sane HTML
 *
 */
public suspend fun Ksoup.parseSubmitRequest(
    url: String,
    params: Map<String, String> = emptyMap(),
    parser: Parser = Parser.htmlParser(),
    httpClient: HttpClient? = null,
    httpRequestBuilder: HttpRequestBuilder.() -> Unit = {},
): Document = parseResponse(httpClient, parser) { client ->
    NetworkHelperKtor.submitForm(url, params, client, httpRequestBuilder)
}

/**
 * Use to fetch and parse a HTML page.
 *
 * Use examples:
 *
 *  * `Document doc = Ksoup.parsePostRequest("http://example.com")`
 *
 * @param url URL to connect to. The protocol must be `http` or `https`.
 * @return sane HTML
 *
 */
public suspend fun Ksoup.parsePostRequest(
    url: String,
    httpRequestBuilder: HttpRequestBuilder.() -> Unit = {},
    parser: Parser = Parser.htmlParser(),
    httpClient: HttpClient? = null,
): Document = parseResponse(httpClient, parser) { client ->
    NetworkHelperKtor.post(url, client, httpRequestBuilder)
}

internal suspend fun parseResponse(
    httpClient: HttpClient?,
    parser: Parser,
    request: suspend (HttpClient) -> HttpResponse,
): Document {
    val client = httpClient ?: HttpClient(provideHttpClientEngine())
    try {
        val response = request(client)
        val charset = DataUtil.getCharsetFromContentType(response.headers[HttpHeaders.ContentType])
        return Ksoup.parseInput(
            input = response.asInputStream(),
            baseUri = response.request.url.toString(),
            charsetName = charset,
            parser = parser,
        )
    } finally {
        if (httpClient == null) client.close()
    }
}
