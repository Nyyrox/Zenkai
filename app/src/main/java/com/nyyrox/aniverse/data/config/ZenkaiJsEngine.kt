package com.nyyrox.aniverse.data.config

import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.define
import com.dokar.quickjs.binding.function
import com.dokar.quickjs.quickJs
import java.util.Base64
import com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor
import com.nyyrox.aniverse.data.movie.CloudStreamMovieProviders
import com.nyyrox.aniverse.data.movie.ExtractedVideoLink
import com.nyyrox.aniverse.data.movie.MovieStreamResult
import com.nyyrox.aniverse.data.movie.MovieSubtitle
import com.nyyrox.aniverse.data.manga.MangaCard
import com.nyyrox.aniverse.data.manga.MangaChapter
import com.nyyrox.aniverse.data.manga.MangaInfo
import com.nyyrox.aniverse.data.novel.NovelChapter
import com.nyyrox.aniverse.data.novel.NovelChapterContent
import com.nyyrox.aniverse.data.novel.NovelDetail
import com.nyyrox.aniverse.data.novel.NovelItem
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Layer 2 Sandboxed QuickJS Plugin Runtime & Zenkai Bridge.
 *
 * Executes hot-updatable `.js` plugins without APK rebuilds or DEX fragility:
 * - Video / Series plugins (`getStreams` / Nuvio-style JS providers)
 * - Novel / Light Novel plugins (`popularNovels`, `searchNovels`, `parseNovel`, `parseChapter` / LNReader-style JS plugins)
 *
 * Bridge APIs exposed inside QuickJS:
 * - `fetch(url, options)` / `zenkaiHost.httpRequest(method, url, body, headersJson)`
 * - `cheerio.load(html)` / `zenkaiHost.jsoupSelect(html, css, attr)`
 * - `btoa` / `atob` / `zenkaiHost.b64Encode` / `zenkaiHost.b64Decode` / `zenkaiHost.sha256`
 * - `zenkaiHost.aesDecryptCbc` / `zenkaiHost.aesDecryptGcm`
 * - `zenkaiHost.extractHost(url, referer)` (delegates directly to [CloudStreamLinkExtractor.extractAny])
 * - `zenkaiHost.multiDecrypt(endpoint, text)`
 */
object ZenkaiJsEngine {

    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"

    private val jsCookieStore = java.util.concurrent.ConcurrentHashMap<String, MutableList<okhttp3.Cookie>>()

    private val cloudflareKiller by lazy { com.lagradost.cloudstream3.network.CloudflareKiller() }

    private val jsHttpClient = ZenkaiPlayerEngine.sharedOkHttpClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .addInterceptor(cloudflareKiller)
        .cookieJar(object : okhttp3.CookieJar {
            override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
                val existing = jsCookieStore.computeIfAbsent(url.host) { java.util.Collections.synchronizedList(mutableListOf()) }
                synchronized(existing) {
                    cookies.forEach { c ->
                        existing.removeAll { it.name == c.name && it.path == c.path }
                        existing.add(c)
                    }
                }
            }
            override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> {
                val now = System.currentTimeMillis()
                val existing = jsCookieStore[url.host] ?: return emptyList()
                return synchronized(existing) {
                    existing.removeAll { it.expiresAt < now }
                    existing.filter { it.matches(url) }
                }
            }
        })
        .build()

    data class InferredJsMetadata(
        val id: String,
        val name: String,
        val version: String,
        val kind: ExtensionKind,
        val description: String = "",
        val supportedTypes: List<String> = listOf("movie", "series", "anime")
    )

    fun inferJsPluginMetadata(scriptCode: String, sourceUrl: String = ""): InferredJsMetadata {
        fun metaTag(tag: String): String? = Regex("""//\s*@$tag\s+([^\r\n]+)""", RegexOption.IGNORE_CASE)
            .find(scriptCode)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }

        fun propStr(key: String): String? = Regex("""\b$key\s*[:=]\s*["'`]([^"'`\r\n]+)["'`]""")
            .find(scriptCode)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }

        val fileNameHint = sourceUrl.substringBefore("?").substringAfterLast("/").substringBeforeLast(".")
            .replace(Regex("""[_-]+"""), " ").trim()
        val rawName = metaTag("name") ?: propStr("name") ?: fileNameHint.ifBlank { "Custom JS Plugin" }
        val rawId = (metaTag("id") ?: propStr("id") ?: rawName)
            .lowercase()
            .replace(Regex("""[^a-z0-9_]+"""), "_")
            .trim('_')
            .ifBlank { "js_plugin" }
        val version = metaTag("version") ?: propStr("version") ?: "1.0.0"
        val description = metaTag("description") ?: propStr("site") ?: ""

        val explicitKind = metaTag("kind")?.lowercase().orEmpty()
        val isManga = explicitKind.contains("manga") || explicitKind.contains("tachiyomi") || explicitKind.contains("mangayomi") ||
            Regex("""\b(?:popularManga|getPopularManga|searchManga|getMangaDetail|getChapterList|getPageList)\b""").containsMatchIn(scriptCode)
        val isNovel = !isManga && (explicitKind.contains("novel") ||
            Regex("""\b(?:popularNovels|searchNovels|parseNovel|parseChapter)\b""").containsMatchIn(scriptCode))
        val kind = when {
            isManga -> ExtensionKind.JS_MANGA_PLUGIN
            isNovel -> ExtensionKind.JS_NOVEL_PLUGIN
            else -> ExtensionKind.JS_MOVIE_PROVIDER
        }
        val parsedTypes = (metaTag("types") ?: metaTag("tvTypes"))
            ?.split(Regex("""[,|/\s]+"""))
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotBlank() }
            ?.map { if (it == "tv") "series" else it }
            ?.distinct()
            ?.takeIf { it.isNotEmpty() }
            ?: when (kind) {
                ExtensionKind.JS_MANGA_PLUGIN -> listOf("manga")
                ExtensionKind.JS_NOVEL_PLUGIN -> listOf("novel")
                else -> listOf("movie", "series", "anime")
            }

        return InferredJsMetadata(
            id = rawId,
            name = rawName,
            version = version,
            kind = kind,
            description = description,
            supportedTypes = parsedTypes
        )
    }

    internal fun normalizeEsModuleSyntax(scriptCode: String): String {
        var s = scriptCode.trim()
        // Support simple & compiled ESM syntax inside classic script evaluation
        s = s.replace(Regex("""(?m)^\s*import\s+\*\s+as\s+([A-Za-z0-9_$]+)\s+from\s+["']([^"']+)["'];?\s*$"""), "var $1 = require(\"$2\");")
        s = s.replace(Regex("""(?m)^\s*import\s+([A-Za-z0-9_$]+)\s+from\s+["']([^"']+)["'];?\s*$"""), "var $1 = require(\"$2\");")
        s = s.replace(Regex("""(?m)^\s*import\s+cheerio\s+from\s+["']cheerio["'];?\s*$"""), "")
        s = s.replace(Regex("""(?m)^\s*import\s+\*\s+as\s+cheerio\s+from\s+["']cheerio["'];?\s*$"""), "")
        s = s.replace(Regex("""(?m)^\s*export\s+default\s+"""), "module.exports = ")
        s = s.replace(Regex("""(?m)^\s*export\s+(?:async\s+)?function\s+([A-Za-z0-9_$]+)""")) { mr ->
            val asyncPrefix = if (mr.value.contains("async")) "async " else ""
            val fnName = mr.groupValues[1]
            "exports.$fnName = ${asyncPrefix}function $fnName"
        }
        s = s.replace(Regex("""(?m)^\s*export\s+(?:const|let|var)\s+([A-Za-z0-9_$]+)\s*="""), "exports.$1 =")
        s = s.replace(Regex("""(?m)^\s*export\s*\{([^}]+)\}\s*;?""")) { mr ->
            mr.groupValues[1].split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .joinToString("\n") { item ->
                    val parts = item.split(Regex("""\s+as\s+"""))
                    val local = parts.first().trim()
                    val exported = parts.last().trim()
                    if (exported == "default") "module.exports = $local;" else "exports.$exported = $local;"
                }
        }
        return s
    }

    private val JS_BRIDGE_PRELUDE = """
        var global = globalThis;
        var module = { exports: {} };
        var exports = module.exports;
        if (typeof console === 'undefined') {
            var console = { log: function(){}, warn: function(){}, error: function(){} };
        }
        var __axiosShim = (function() {
            function buildAxios(defaults) {
                var defHeaders = (defaults && defaults.headers) || {};
                var baseURL = (defaults && defaults.baseURL) || "";
                function runReq(method, url, data, cfg) {
                    var c = cfg || {};
                    var rawUrl = String(url || c.url || "");
                    var fullUrl = (baseURL && !/^https?:\/\//i.test(rawUrl))
                        ? (baseURL.replace(/\/+$/, "") + "/" + rawUrl.replace(/^\/+/, ""))
                        : rawUrl;
                    var mergedHdrs = Object.assign({}, defHeaders, c.headers || {});
                    var bodyStr = data === undefined ? (c.data === undefined ? "" : c.data) : data;
                    if (typeof bodyStr !== "string") bodyStr = JSON.stringify(bodyStr || {});
                    return zenkaiHost.httpRequest(String(method || "GET").toUpperCase(), fullUrl, bodyStr, JSON.stringify(mergedHdrs))
                        .then(function(raw) {
                            var res = JSON.parse(raw || "{}");
                            var bodyTxt = String(res.body || "");
                            var parsedData = bodyTxt;
                            try { parsedData = JSON.parse(bodyTxt); } catch (_) {}
                            return { data: parsedData, status: Number(res.status || 0), url: String(res.url || fullUrl) };
                        });
                }
                var fn = function(cfgOrUrl, optCfg) {
                    if (typeof cfgOrUrl === "string") return runReq((optCfg && optCfg.method) || "GET", cfgOrUrl, optCfg && optCfg.data, optCfg);
                    var cfg = cfgOrUrl || {};
                    return runReq(cfg.method || "GET", cfg.url || "", cfg.data, cfg);
                };
                fn.get = function(u, cfg) { return runReq("GET", u, "", cfg); };
                fn.post = function(u, d, cfg) { return runReq("POST", u, d, cfg); };
                fn.create = function(defs) { return buildAxios(defs); };
                fn.default = fn;
                return fn;
            }
            return buildAxios({});
        })();
        var __cryptoJsShim = {
            SHA256: function(v) { return { toString: function() { return zenkaiHost.sha256(String(v || "")); } }; },
            enc: {
                Utf8: { parse: function(s) { return String(s || ""); }, stringify: function(w) { return String(w || ""); } },
                Base64: { parse: function(s) { return zenkaiHost.b64Decode(String(s || "")); }, stringify: function(w) { return zenkaiHost.b64Encode(String(w || "")); } }
            },
            AES: {
                decrypt: function(cipherB64, key, cfg) {
                    var iv = (cfg && cfg.iv) ? String(cfg.iv) : "";
                    var pt = zenkaiHost.aesDecryptCbc(String(cipherB64 || ""), String(key || ""), iv);
                    return { toString: function() { return pt; } };
                }
            }
        };
        function require(mod) {
            var m = String(mod || '').toLowerCase();
            if (m.indexOf('cheerio') !== -1) return cheerio;
            if (m.indexOf('axios') !== -1) return __axiosShim;
            if (m.indexOf('node-fetch') !== -1 || m === 'fetch') return fetch;
            if (m.indexOf('crypto') !== -1) return __cryptoJsShim;
            return {};
        }
        function __zenkaiResolveTarget() {
            if (typeof DefaultExtension === "function") {
                try { return new DefaultExtension(); } catch (_) {}
            }
            var exp = (module && module.exports) || exports;
            if (exp && exp.__esModule && exp.default !== undefined) return exp.default;
            return (exp && exp.default) || (exports && exports.default) || exp || {};
        }
        function SharedPreferences() {}
        SharedPreferences.prototype.get = function(k) { return ""; };
        function MProvider() {
            this.source = (typeof mangayomiSources !== "undefined" && Array.isArray(mangayomiSources) && mangayomiSources[0]) ? mangayomiSources[0] : {};
        }
        function Client() {}
        Client.prototype.get = function(url, headers) {
            return zenkaiHost.httpRequest("GET", String(url), "", headers ? JSON.stringify(headers) : "{}")
                .then(function(raw) {
                    var res = JSON.parse(raw || "{}");
                    return { body: String(res.body || ""), statusCode: Number(res.status || 0), headers: res.headers || {} };
                });
        };
        Client.prototype.post = function(url, headers, body) {
            var bStr = typeof body === "string" ? body : JSON.stringify(body || {});
            return zenkaiHost.httpRequest("POST", String(url), bStr, headers ? JSON.stringify(headers) : "{}")
                .then(function(raw) {
                    var res = JSON.parse(raw || "{}");
                    return { body: String(res.body || ""), statusCode: Number(res.status || 0), headers: res.headers || {} };
                });
        };
        function __MyElement(wrapped) {
            this._w = wrapped;
        }
        Object.defineProperty(__MyElement.prototype, "text", {
            get: function() { return this._w ? String(this._w.text() || "") : ""; }
        });
        Object.defineProperty(__MyElement.prototype, "getSrc", {
            get: function() {
                if (!this._w) return "";
                return String(this._w.attr("src") || this._w.attr("data-src") || this._w.attr("data-lazy-src") || "");
            }
        });
        Object.defineProperty(__MyElement.prototype, "getHref", {
            get: function() { return this._w ? String(this._w.attr("href") || "") : ""; }
        });
        __MyElement.prototype.attr = function(name) { return this._w ? String(this._w.attr(name) || "") : ""; };
        __MyElement.prototype.select = function(sel) {
            if (!this._w) return [];
            var found = this._w.find(sel);
            var out = [];
            for (var i = 0; i < found.length; i++) out.push(new __MyElement(this._w._wrap(found[i])));
            return out;
        };
        __MyElement.prototype.selectFirst = function(sel) {
            var list = this.select(sel);
            return list.length > 0 ? list[0] : new __MyElement(null);
        };
        function Document(html) {
            this._$ = cheerio.load(String(html || ""));
        }
        Document.prototype.select = function(sel) {
            var found = this._$(sel);
            var out = [];
            for (var i = 0; i < found.length; i++) out.push(new __MyElement(this._$(found[i])));
            return out;
        };
        Document.prototype.selectFirst = function(sel) {
            var list = this.select(sel);
            return list.length > 0 ? list[0] : new __MyElement(null);
        };
        function btoa(str) { return zenkaiHost.b64Encode(String(str)); }
        function atob(str) { return zenkaiHost.b64Decode(String(str)); }
        function httpGet(url, headers) {
            return zenkaiHost.httpRequest("GET", String(url), "", headers ? JSON.stringify(headers) : "{}")
                .then(function(raw) {
                    var res = JSON.parse(raw || "{}");
                    return res.body || "";
                });
        }
        function httpPost(url, body, headers) {
            var bStr = typeof body === "string" ? body : JSON.stringify(body || {});
            return zenkaiHost.httpRequest("POST", String(url), bStr, headers ? JSON.stringify(headers) : "{}")
                .then(function(raw) {
                    var res = JSON.parse(raw || "{}");
                    return res.body || "";
                });
        }
        function fetch(url, init) {
            var opts = init || {};
            var method = (opts.method || "GET").toUpperCase();
            var hdrs = opts.headers ? JSON.stringify(opts.headers) : "{}";
            var body = opts.body ? (typeof opts.body === "string" ? opts.body : JSON.stringify(opts.body)) : "";
            return zenkaiHost.httpRequest(method, String(url), body, hdrs).then(function(raw) {
                var res = JSON.parse(raw || "{}");
                var bodyStr = String(res.body || "");
                return {
                    ok: !!res.ok,
                    status: Number(res.status || 0),
                    url: String(res.url || url),
                    text: function() { return Promise.resolve(bodyStr); },
                    json: function() { return Promise.resolve(JSON.parse(bodyStr || "{}")); }
                };
            });
        }
        function jsoupSelect(html, selector, attrName) {
            return JSON.parse(zenkaiHost.jsoupSelect(String(html || ""), String(selector || ""), attrName ? String(attrName) : ""));
        }
        function sha256(str) { return zenkaiHost.sha256(String(str)); }
        function aesDecrypt(b64Data, key, iv) {
            return zenkaiHost.aesDecryptCbc(String(b64Data || ""), String(key || ""), String(iv || ""));
        }
        function aesGcmDecrypt(b64Data, key, iv) {
            return zenkaiHost.aesDecryptGcm(String(b64Data || ""), String(key || ""), String(iv || ""));
        }
        function extractHost(url, referer) {
            return zenkaiHost.extractHost(String(url || ""), String(referer || ""))
                .then(function(raw) { return JSON.parse(raw || "[]"); });
        }
        function multiDecrypt(endpoint, text) {
            return zenkaiHost.multiDecrypt(String(endpoint || ""), String(text || ""));
        }
        var cheerio = {
            load: function(htmlStr) {
                var docHtml = String(htmlStr || "");
                function pathsOf(list) {
                    var out = [];
                    for (var i = 0; i < list.length; i++) {
                        if (list[i] && typeof list[i].path === "string") out.push(list[i].path);
                    }
                    return out;
                }
                function traverse(list, op, subSel) {
                    var paths = pathsOf(list);
                    if (paths.length) {
                        return wrap(JSON.parse(zenkaiHost.jsoupTraverse(docHtml, JSON.stringify(paths), op, String(subSel || ""))));
                    }
                    if (op === "find" || op === "filter") {
                        var subHtml = list.map(function(x) { return x.outerHtml || x.html || ""; }).join("\n");
                        return wrap(JSON.parse(zenkaiHost.jsoupSelect(subHtml, String(subSel || (op === "filter" ? "*" : "")), "")));
                    }
                    if (op === "children") {
                        var innerHtml = list.map(function(x) { return x.html || ""; }).join("\n");
                        var sel = subSel
                            ? String(subSel).split(",").map(function(p) { return "body > " + p.trim(); }).filter(Boolean).join(", ")
                            : "body > *";
                        return wrap(JSON.parse(zenkaiHost.jsoupSelect(innerHtml, sel || "body > *", "")));
                    }
                    return wrap([]);
                }
                function wrap(items) {
                    var arr = Array.isArray(items) ? items : [];
                    var api = {
                        length: arr.length,
                        first: function() { return wrap(arr.length ? [arr[0]] : []); },
                        last: function() { return wrap(arr.length ? [arr[arr.length - 1]] : []); },
                        eq: function(idx) { return wrap(arr[idx] ? [arr[idx]] : []); },
                        get: function(idx) { return idx === undefined ? arr : arr[idx]; },
                        text: function() { return arr.map(function(x) { return x.text || ""; }).join(" ").trim(); },
                        html: function() { return arr.length ? (arr[0].html || "") : ""; },
                        attr: function(name) {
                            if (!arr.length) return "";
                            var attrs = arr[0].attrs || {};
                            return attrs[name] || attrs[name.toLowerCase()] || "";
                        },
                        hasClass: function(cls) {
                            if (!arr.length) return false;
                            var c = String((arr[0].attrs && arr[0].attrs["class"]) || "");
                            return c.split(/\s+/).indexOf(String(cls || "")) !== -1;
                        },
                        remove: function() {
                            for (var i = 0; i < arr.length; i++) {
                                var oHtml = arr[i].outerHtml || "";
                                if (oHtml) docHtml = docHtml.split(oHtml).join("");
                            }
                            return api;
                        },
                        find: function(subSel) { return traverse(arr, "find", subSel); },
                        children: function(subSel) { return traverse(arr, "children", subSel); },
                        filter: function(subSel) { return traverse(arr, "filter", subSel); },
                        next: function(subSel) { return traverse(arr, "next", subSel); },
                        prev: function(subSel) { return traverse(arr, "prev", subSel); },
                        siblings: function(subSel) { return traverse(arr, "siblings", subSel); },
                        parent: function(subSel) { return traverse(arr, "parent", subSel); },
                        each: function(cb) {
                            for (var i = 0; i < arr.length; i++) cb.call(arr[i], i, arr[i]);
                            return api;
                        },
                        map: function(cb) {
                            var out = [];
                            for (var i = 0; i < arr.length; i++) out.push(cb.call(arr[i], i, arr[i]));
                            return { get: function() { return out; }, toArray: function() { return out; } };
                        },
                        toArray: function() { return arr; }
                    };
                    return api;
                }
                return function(selectorOrItem) {
                    if (typeof selectorOrItem === "object" && selectorOrItem !== null && selectorOrItem.html !== undefined) {
                        return wrap([selectorOrItem]);
                    }
                    return wrap(JSON.parse(zenkaiHost.jsoupSelect(docHtml, String(selectorOrItem || ""), "")));
                };
            }
        };
    """.trimIndent()

    private suspend fun executeQuickJsScript(
        pluginId: String = "",
        baseUrlHint: String = "",
        scriptCode: String,
        invocationJs: String,
        timeoutMs: Long = 16_000L
    ): String? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(timeoutMs) {
            runCatching {
                quickJs {
                    define("zenkaiHost") {
                        asyncFunction("httpRequest") { args ->
                            val method = (args.getOrNull(0) as? String ?: "GET").uppercase()
                            val rawUrl = (args.getOrNull(1) as? String ?: "").trim()
                            val url = if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
                            val body = args.getOrNull(2) as? String ?: ""
                            val hdrRaw = args.getOrNull(3) as? String ?: "{}"
                            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                                return@asyncFunction JSONObject().put("ok", false).put("status", 0).put("body", "").toString()
                            }
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val hObj = runCatching { JSONObject(hdrRaw) }.getOrDefault(JSONObject())
                                    val builder = Request.Builder().url(url).header("User-Agent", CHROME_UA)
                                    var explicitContentType = ""
                                    val keys = hObj.keys()
                                    while (keys.hasNext()) {
                                        val k = keys.next()
                                        val v = hObj.optString(k)
                                        builder.header(k, v)
                                        if (k.equals("content-type", ignoreCase = true)) {
                                            explicitContentType = v
                                        }
                                    }
                                    if (method == "POST" || method == "PUT" || method == "PATCH") {
                                        val cType = explicitContentType.ifBlank {
                                            val trimBody = body.trimStart()
                                            if (trimBody.startsWith("{") || trimBody.startsWith("[")) {
                                                "application/json; charset=utf-8"
                                            } else {
                                                "application/x-www-form-urlencoded; charset=utf-8"
                                            }
                                        }
                                        builder.method(method, body.toRequestBody(cType.toMediaType()))
                                    }
                                    jsHttpClient.newCall(builder.build()).execute().use { resp ->
                                        val maxBytes = 4L * 1024L * 1024L
                                        val bodyStr = runCatching {
                                            val src = resp.body.source()
                                            src.request(maxBytes)
                                            val avail = minOf(src.buffer.size, maxBytes)
                                            src.buffer.clone().readString(avail, Charsets.UTF_8)
                                        }.getOrDefault("")
                                        JSONObject().apply {
                                            put("ok", resp.isSuccessful)
                                            put("status", resp.code)
                                            put("url", resp.request.url.toString())
                                            put("body", bodyStr)
                                        }.toString()
                                    }
                                }.getOrElse {
                                    JSONObject().put("ok", false).put("status", 0).put("body", "").toString()
                                }
                            }
                        }

                        function("jsoupSelect") { args ->
                            val html = args.getOrNull(0) as? String ?: ""
                            val selector = args.getOrNull(1) as? String ?: ""
                            val attrName = args.getOrNull(2) as? String ?: ""
                            jsoupSelectJson(html, selector, attrName)
                        }

                        function("jsoupTraverse") { args ->
                            val html = args.getOrNull(0) as? String ?: ""
                            val pathsJson = args.getOrNull(1) as? String ?: "[]"
                            val op = args.getOrNull(2) as? String ?: ""
                            val selector = args.getOrNull(3) as? String ?: ""
                            jsoupTraverseJson(html, pathsJson, op, selector)
                        }

                        function("b64Encode") { args ->
                            val input = args.getOrNull(0) as? String ?: ""
                            Base64.getEncoder().encodeToString(input.toByteArray(Charsets.UTF_8))
                        }

                        function("b64Decode") { args ->
                            val input = args.getOrNull(0) as? String ?: ""
                            runCatching {
                                val normalized = input.trim().replace("-", "+").replace("_", "/")
                                val padLen = (4 - (normalized.length % 4)) % 4
                                val padded = normalized + "=".repeat(padLen)
                                String(Base64.getMimeDecoder().decode(padded), Charsets.UTF_8)
                            }.getOrDefault("")
                        }

                        function("sha256") { args ->
                            val input = args.getOrNull(0) as? String ?: ""
                            MessageDigest.getInstance("SHA-256")
                                .digest(input.toByteArray(Charsets.UTF_8))
                                .joinToString("") { "%02x".format(it) }
                        }

                        function("aesDecryptCbc") { args ->
                            val b64 = args.getOrNull(0) as? String ?: ""
                            val keyStr = args.getOrNull(1) as? String ?: ""
                            val ivStr = args.getOrNull(2) as? String ?: ""
                            runCatching {
                                val keyBytes = decodeKeyOrUtf8(keyStr)
                                val ivBytes = decodeKeyOrUtf8(ivStr, 16)
                                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
                                String(cipher.doFinal(Base64.getMimeDecoder().decode(b64.trim())), Charsets.UTF_8)
                            }.getOrDefault("")
                        }

                        function("aesDecryptGcm") { args ->
                            val b64 = args.getOrNull(0) as? String ?: ""
                            val keyStr = args.getOrNull(1) as? String ?: ""
                            val ivStr = args.getOrNull(2) as? String ?: ""
                            runCatching {
                                val keyBytes = decodeKeyOrUtf8(keyStr)
                                val ivBytes = decodeKeyOrUtf8(ivStr, 12)
                                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, ivBytes))
                                String(cipher.doFinal(Base64.getMimeDecoder().decode(b64.trim())), Charsets.UTF_8)
                            }.getOrDefault("")
                        }

                        asyncFunction("extractHost") { args ->
                            val targetUrl = args.getOrNull(0) as? String ?: ""
                            val referer = args.getOrNull(1) as? String ?: ""
                            val extracted = withContext(Dispatchers.IO) {
                                withTimeoutOrNull(12_000L) {
                                    CloudStreamLinkExtractor.extractAny("JSPlugin", targetUrl, referer)
                                }.orEmpty()
                            }
                            val arr = JSONArray()
                            extracted.forEach { link ->
                                arr.put(JSONObject().apply {
                                    put("url", link.url)
                                    put("label", link.label)
                                    put("quality", link.qualityLabel)
                                    put("resolutionNum", link.resolutionNum)
                                    put("format", link.format)
                                    put("headers", JSONObject(link.headers))
                                    link.sizeBytes?.let { put("size", it) }
                                    link.sizeLabel?.let { put("sizeLabel", it) }
                                    put("specTag", link.specTag)
                                })
                            }
                            arr.toString()
                        }

                        asyncFunction("multiDecrypt") { args ->
                            val endpoint = (args.getOrNull(0) as? String ?: "").trimStart('/')
                            val text = args.getOrNull(1) as? String ?: ""
                            val base = ZenkaiPluginManager.getMultiDecryptApiBase().trimEnd('/')
                            val reqUrl = "$base/$endpoint?text=${URLEncoder.encode(text, "UTF-8")}"
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val req = Request.Builder().url(reqUrl).header("User-Agent", CHROME_UA).build()
                                    jsHttpClient.newCall(req).execute().use { resp ->
                                        if (resp.isSuccessful) resp.body.string() else ""
                                    }
                                }.getOrDefault("")
                            }
                        }

                        function("getSetting") { args ->
                            when ((args.getOrNull(0) as? String ?: "").lowercase()) {
                                "showboxtoken" -> ZenkaiPluginManager.getShowboxToken()
                                "wyziesubskey" -> ZenkaiPluginManager.getWyzieSubsKey()
                                "multidecryptapibase" -> ZenkaiPluginManager.getMultiDecryptApiBase()
                                "pluginbaseurl" -> baseUrlHint
                                "pluginid" -> pluginId
                                else -> ""
                            }
                        }
                    }

                    val normalizedScript = normalizeEsModuleSyntax(scriptCode)
                    val fullJs = """
                        $JS_BRIDGE_PRELUDE
                        $normalizedScript
                        $invocationJs
                    """.trimIndent()
                    evaluate<String>(fullJs)
                }
            }.getOrNull()
        }
    }

    private fun decodeKeyOrUtf8(raw: String, expectedLen: Int? = null): ByteArray {
        val trim = raw.trim()
        val bytes = when {
            trim.matches(Regex("""^[0-9a-fA-F]+$""")) && trim.length in setOf(24, 32, 48, 64) ->
                trim.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            else -> trim.toByteArray(Charsets.UTF_8)
        }
        return if (expectedLen != null && bytes.size > expectedLen) {
            bytes.copyOf(expectedLen)
        } else {
            bytes
        }
    }

    // ── Video / Series JS Plugin Execution ────────────────────────────────────

    internal suspend fun evaluateJsMovieStreams(
        scriptCode: String,
        pluginName: String,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        imdbId: String? = null,
        title: String? = null,
        pluginId: String = "",
        anilistId: Int? = null,
        malId: Int? = null,
        kitsuId: Int? = null,
        audio: String? = null
    ): Pair<List<ExtractedVideoLink>, List<MovieSubtitle>> {
        val normType = when {
            type.equals("anime", ignoreCase = true) -> "anime"
            type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true) -> "tv"
            else -> "movie"
        }
        val argsJson = JSONObject().apply {
            put("tmdbId", tmdbId)
            put("mediaType", normType)
            put("type", normType)
            put("season", season)
            put("episode", episode)
            put("imdbId", imdbId.orEmpty())
            put("title", title.orEmpty())
            put("anilistId", anilistId ?: 0)
            put("malId", malId ?: 0)
            put("kitsuId", kitsuId ?: 0)
            put("audio", (audio ?: "sub").lowercase())
        }.toString()

        val callJs = """
            (async function() {
                var ctx = $argsJson;
                var target = __zenkaiResolveTarget();
                var expDef = (module.exports && module.exports.default) || exports.default || null;
                var fn = (typeof module.exports === 'function' ? module.exports : null)
                    || (module.exports && typeof module.exports.getStreams === 'function' ? module.exports.getStreams : null)
                    || (typeof exports.getStreams === 'function' ? exports.getStreams : null)
                    || (typeof expDef === 'function' ? expDef : null)
                    || (expDef && typeof expDef.getStreams === 'function' ? expDef.getStreams : null)
                    || (typeof getStreams === 'function' ? getStreams : null);
                var res = null;
                if (fn) {
                    res = fn.length <= 1
                        ? await fn(ctx)
                        : await fn(ctx.tmdbId, ctx.mediaType, ctx.season, ctx.episode, ctx.imdbId, ctx.title);
                }
                var noDirect = !res || (Array.isArray(res) && res.length === 0) || (res.streams && res.streams.length === 0);
                // Catalog / search contract fallback (search(query) -> load/getEpisodes -> getLinks/loadLinks)
                if (noDirect && ctx.title) {
                    var searchFn = (target && typeof target.search === 'function' ? target.search.bind(target) : null)
                        || (typeof search === 'function' ? search : null);
                    var loadFn = (target && typeof target.load === 'function' ? target.load.bind(target) : null)
                        || (typeof load === 'function' ? load : null);
                    var linksFn = (target && typeof target.getLinks === 'function' ? target.getLinks.bind(target) : null)
                        || (target && typeof target.loadLinks === 'function' ? target.loadLinks.bind(target) : null)
                        || (typeof getLinks === 'function' ? getLinks : (typeof loadLinks === 'function' ? loadLinks : null));
                    if (searchFn) {
                        var sRes = await searchFn(ctx.title, ctx);
                        var hits = Array.isArray(sRes) ? sRes : (sRes && sRes.items) || [];
                        if (hits.length > 0) {
                            var hit = hits[0];
                            var dataTarget = (hit && (hit.url || hit.path || hit.id)) || "";
                            if (loadFn && dataTarget) {
                                var detail = await loadFn(dataTarget, ctx);
                                if (detail && Array.isArray(detail.episodes) && detail.episodes.length > 0) {
                                    var epMatch = detail.episodes.find(function(e) {
                                        return Number(e.episode) === Number(ctx.episode) && (!e.season || Number(e.season) === Number(ctx.season));
                                    }) || detail.episodes.find(function(e) { return Number(e.episode) === Number(ctx.episode); }) || detail.episodes[0];
                                    dataTarget = (epMatch && (epMatch.url || epMatch.data || epMatch.id)) || dataTarget;
                                } else if (detail && (detail.dataUrl || detail.url)) {
                                    dataTarget = detail.dataUrl || detail.url;
                                }
                            }
                            if (linksFn && dataTarget) {
                                res = await linksFn(dataTarget, ctx);
                            }
                        }
                    }
                }
                if (Array.isArray(res)) return JSON.stringify({ streams: res, subtitles: [] });
                if (res && typeof res === 'object') return JSON.stringify({ streams: res.streams || (res.url ? [res] : []), subtitles: res.subtitles || [] });
                return JSON.stringify({ streams: [], subtitles: [] });
            })();
        """.trimIndent()

        val rawOut = executeQuickJsScript(pluginId = pluginId, scriptCode = scriptCode, invocationJs = callJs)
            ?: return emptyList<ExtractedVideoLink>() to emptyList()
        val root = runCatching { JSONObject(rawOut) }.getOrNull()
            ?: return emptyList<ExtractedVideoLink>() to emptyList()

        val subsOut = mutableListOf<MovieSubtitle>()
        root.optJSONArray("subtitles")?.let { sArr ->
            for (i in 0 until sArr.length()) {
                val so = sArr.optJSONObject(i) ?: continue
                val su = so.optString("url").trim()
                if (!su.startsWith("http")) continue
                val lang = so.optString("language").ifBlank { so.optString("lang", "English") }
                subsOut += MovieSubtitle(
                    id = so.optString("id").ifBlank { "js_sub_$i" },
                    label = so.optString("label").ifBlank { SubtitleRepository.normalizeLanguage(lang) },
                    language = SubtitleRepository.normalizeLanguage(lang),
                    url = su,
                    source = pluginName
                )
            }
        }

        val sArr = root.optJSONArray("streams") ?: return emptyList<ExtractedVideoLink>() to subsOut
        val directLinks = mutableListOf<ExtractedVideoLink>()
        val hostCandidates = mutableListOf<Triple<String, Int, String>>()

        for (i in 0 until sArr.length()) {
            val so = sArr.optJSONObject(i) ?: continue
            val u = so.optString("url").ifBlank { so.optString("stream") }.ifBlank { so.optString("file") }.trim()
            if (!u.startsWith("http")) continue

            val qualityStr = so.optString("quality").ifBlank { so.optString("name") }.ifBlank { so.optString("title") }
            val resNum = (so.optInt("resolutionNum", 0).takeIf { it > 0 })
                ?: CloudStreamLinkExtractor.parseResolutionOrNull("$qualityStr $u")
                ?: 1080
            val spec = so.optString("specTag").ifBlank { CloudStreamLinkExtractor.extractSpecTag("$qualityStr ${so.optString("title")}") }
            val sz = so.optLong("size", 0L).takeIf { it > 0L } ?: CloudStreamLinkExtractor.extractBytesParam(u)
            val szLabel = so.optString("sizeLabel").takeIf { it.isNotBlank() } ?: sz?.let { CloudStreamLinkExtractor.formatBytes(it) }

            val hdrs = linkedMapOf<String, String>()
            so.optJSONObject("headers")?.let { ho ->
                val ks = ho.keys()
                while (ks.hasNext()) {
                    val k = ks.next()
                    val v = ho.optString(k).trim()
                    if (v.isNotBlank()) hdrs[k] = v
                }
            }

            so.optJSONArray("subtitles")?.let { itemSubs ->
                for (j in 0 until itemSubs.length()) {
                    val subO = itemSubs.optJSONObject(j) ?: continue
                    val su = subO.optString("url").trim()
                    if (!su.startsWith("http")) continue
                    val l = subO.optString("lang").ifBlank { subO.optString("language", "English") }
                    subsOut += MovieSubtitle("js_s_${i}_$j", SubtitleRepository.normalizeLanguage(l), SubtitleRepository.normalizeLanguage(l), su, source = pluginName)
                }
            }

            val lowNoQ = u.lowercase().substringBefore("?")
            val isDirectMedia = lowNoQ.endsWith(".m3u8") || lowNoQ.endsWith(".mp4") || lowNoQ.endsWith(".mkv")
            if (!isDirectMedia && (CloudStreamMovieProviders.isSupportedHostUrl(u) || CloudStreamLinkExtractor.canHandleUrl(u.lowercase()))) {
                hostCandidates += Triple(u, resNum, spec)
            } else {
                val fmt = when {
                    so.optString("format").equals("hls", true) || u.contains(".m3u8", true) -> "hls"
                    so.optString("format").equals("mkv", true) || u.contains(".mkv", true) -> "mkv"
                    else -> "mp4"
                }
                directLinks += ExtractedVideoLink(
                    source = pluginName,
                    label = so.optString("label").ifBlank { "$pluginName · ${CloudStreamLinkExtractor.formatQualityLabel(resNum)}" },
                    url = u,
                    qualityLabel = CloudStreamLinkExtractor.formatQualityLabel(resNum),
                    resolutionNum = resNum,
                    format = fmt,
                    headers = hdrs,
                    isSeekable = true,
                    sizeBytes = sz,
                    sizeLabel = szLabel,
                    specTag = spec
                )
            }
        }

        val extractedHosts = if (hostCandidates.isNotEmpty()) {
            coroutineScope {
                hostCandidates.take(6).map { (url, resHint, spHint) ->
                    async {
                        withTimeoutOrNull(12_000L) {
                            CloudStreamLinkExtractor.extractAny(pluginName, url, resolutionHint = resHint, specHint = spHint)
                        }.orEmpty()
                    }
                }.awaitAll().flatten()
            }
        } else emptyList()

        return (directLinks + extractedHosts).distinctBy { it.url } to subsOut.distinctBy { it.url }
    }

    suspend fun resolveMovieStreams(
        plugin: InstalledExtensionPlugin,
        tmdbId: Int,
        type: String,
        season: Int = 1,
        episode: Int = 1,
        title: String? = null,
        imdbId: String? = null,
        onPartialResult: ((MovieStreamResult) -> Unit)? = null,
        anilistId: Int? = null,
        malId: Int? = null,
        kitsuId: Int? = null,
        audio: String? = null
    ): MovieStreamResult? {
        if (plugin.scriptCode.isBlank()) return null
        val ids = if ((anilistId ?: 0) > 0 && (malId == null || kitsuId == null)) {
            com.nyyrox.aniverse.data.movie.StremioAddonAdapter.lookupAnimeExternalIds(anilistId ?: 0, title)
        } else null
        val (links, subs) = evaluateJsMovieStreams(
            scriptCode = plugin.scriptCode,
            pluginName = plugin.name,
            tmdbId = tmdbId,
            type = type,
            season = season,
            episode = episode,
            imdbId = imdbId ?: ids?.imdbId,
            title = title,
            pluginId = plugin.id,
            anilistId = anilistId,
            malId = malId ?: ids?.malId,
            kitsuId = kitsuId ?: ids?.kitsuId,
            audio = audio
        )
        if (links.isEmpty()) return null
        val targetType = if (type.equals("tv", ignoreCase = true)) "tv" else "movie"
        return CloudStreamMovieProviders.buildResult(
            serverId = plugin.serverId,
            tmdbId = tmdbId,
            targetType = targetType,
            season = season,
            episode = episode,
            title = title ?: "Playing",
            imdbId = imdbId.orEmpty(),
            links = links,
            nativeSubtitles = subs,
            onPartialResult = onPartialResult
        )
    }

    // ── Novel / LNReader JS Plugin Execution ──────────────────────────────────

    private fun prefixNovelPath(pluginId: String, rawPath: String): String =
        if (rawPath.startsWith("jsnov:")) rawPath else "jsnov:$pluginId::$rawPath"

    fun parsePrefixedNovelPath(prefixed: String): Pair<String, String>? {
        if (!prefixed.startsWith("jsnov:")) return null
        val body = prefixed.removePrefix("jsnov:")
        val idx = body.indexOf("::")
        if (idx <= 0) return null
        return body.substring(0, idx) to body.substring(idx + 2)
    }

    private fun mapJsNovelList(rawJson: String?, pluginId: String, sourceId: String): List<NovelItem> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<NovelItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").ifBlank { o.optString("title") }.trim()
            val path = o.optString("path").ifBlank { o.optString("url") }.ifBlank { o.optString("link") }.ifBlank { o.optString("slug") }.trim()
            if (name.isBlank() || path.isBlank()) continue
            out += NovelItem(
                slug = prefixNovelPath(pluginId, path),
                title = name,
                cover = o.optString("cover").ifBlank { o.optString("imageUrl") },
                stats = o.optString("author").takeIf { it.isNotBlank() },
                rating = null,
                source = sourceId
            )
        }
        return out
    }

    suspend fun fetchPopularNovels(plugin: InstalledExtensionPlugin, page: Int = 1): List<NovelItem> {
        if (plugin.scriptCode.isBlank()) return emptyList()
        val callJs = """
            (async function() {
                var target = __zenkaiResolveTarget();
                if (target && typeof target.popularNovels === 'function') {
                    var list = await target.popularNovels($page, {});
                    return JSON.stringify(Array.isArray(list) ? list : []);
                }
                if (typeof popularNovels === 'function') {
                    var list2 = await popularNovels($page, {});
                    return JSON.stringify(Array.isArray(list2) ? list2 : []);
                }
                if (target && typeof target.getPopular === 'function') {
                    var res = await target.getPopular($page);
                    var items = Array.isArray(res) ? res : (res && Array.isArray(res.list) ? res.list : []);
                    return JSON.stringify(items);
                }
                return '[]';
            })();
        """.trimIndent()
        val res = executeQuickJsScript(plugin.id, plugin.sourceUrl, plugin.scriptCode, callJs)
        return mapJsNovelList(res, plugin.id, plugin.serverId)
    }

    suspend fun searchNovels(plugin: InstalledExtensionPlugin, query: String, page: Int = 1): List<NovelItem> {
        if (plugin.scriptCode.isBlank()) return emptyList()
        val qJson = JSONObject.quote(query)
        val callJs = """
            (async function() {
                var target = __zenkaiResolveTarget();
                if (target && typeof target.searchNovels === 'function') {
                    var list = await target.searchNovels($qJson, $page);
                    return JSON.stringify(Array.isArray(list) ? list : []);
                }
                if (typeof searchNovels === 'function') {
                    var list2 = await searchNovels($qJson, $page);
                    return JSON.stringify(Array.isArray(list2) ? list2 : []);
                }
                if (target && typeof target.search === 'function') {
                    var res = await target.search($qJson, $page, []);
                    var items = Array.isArray(res) ? res : (res && Array.isArray(res.list) ? res.list : []);
                    return JSON.stringify(items);
                }
                return '[]';
            })();
        """.trimIndent()
        val res = executeQuickJsScript(plugin.id, plugin.sourceUrl, plugin.scriptCode, callJs)
        return mapJsNovelList(res, plugin.id, plugin.serverId)
    }

    suspend fun fetchNovelDetailAndChapters(
        plugin: InstalledExtensionPlugin,
        novelPath: String
    ): Pair<NovelDetail, List<NovelChapter>>? {
        if (plugin.scriptCode.isBlank()) return null
        val cleanPath = parsePrefixedNovelPath(novelPath)?.second ?: novelPath
        val pJson = JSONObject.quote(cleanPath)
        val callJs = """
            (async function() {
                var target = __zenkaiResolveTarget();
                var fn = (target && typeof target.parseNovel === 'function' ? target.parseNovel.bind(target) : null)
                    || (target && typeof target.parseNovelAndChapters === 'function' ? target.parseNovelAndChapters.bind(target) : null)
                    || (target && typeof target.getDetail === 'function' ? target.getDetail.bind(target) : null)
                    || (typeof parseNovel === 'function' ? parseNovel : null);
                if (!fn) return '';
                var d = await fn($pJson);
                return d ? JSON.stringify(d) : '';
            })();
        """.trimIndent()
        val raw = executeQuickJsScript(plugin.id, plugin.sourceUrl, plugin.scriptCode, callJs) ?: return null
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val title = o.optString("name").ifBlank { o.optString("title") }.trim()
        if (title.isBlank()) return null

        val genres = mutableListOf<String>()
        when (val gVal = o.opt("genres")) {
            is JSONArray -> for (i in 0 until gVal.length()) gVal.optString(i).takeIf { it.isNotBlank() }?.let { genres += it }
            is String -> gVal.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { genres += it }
        }
        val chs = mutableListOf<NovelChapter>()
        o.optJSONArray("chapters")?.let { chArr ->
            for (i in 0 until chArr.length()) {
                val co = chArr.optJSONObject(i) ?: continue
                val cTitle = co.optString("name").ifBlank { co.optString("title", "Chapter ${i + 1}") }.trim()
                val cPath = co.optString("path").ifBlank { co.optString("url") }.trim()
                if (cPath.isBlank()) continue
                val chNumStr = co.optString("chapterNumber").trim().ifBlank {
                    val d = co.optDouble("chapterNumber", (i + 1).toDouble())
                    if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
                }
                chs += NovelChapter(
                    slug = prefixNovelPath(plugin.id, cPath),
                    title = cTitle,
                    number = chNumStr,
                    releaseTime = co.optString("releaseTime").takeIf { it.isNotBlank() }
                )
            }
        }
        val detail = NovelDetail(
            slug = prefixNovelPath(plugin.id, cleanPath),
            title = title,
            cover = o.optString("cover"),
            author = o.optString("author").takeIf { it.isNotBlank() },
            status = o.optString("status").takeIf { it.isNotBlank() },
            chaptersCount = chs.size.toString(),
            genres = genres,
            synopsis = o.optString("summary").ifBlank { o.optString("description") },
            firstChapterSlug = chs.firstOrNull()?.slug,
            source = plugin.serverId
        )
        return detail to chs
    }

    suspend fun fetchNovelChapterContent(
        plugin: InstalledExtensionPlugin,
        novelSlug: String,
        chapterPath: String
    ): NovelChapterContent? {
        if (plugin.scriptCode.isBlank()) return null
        val cleanPath = parsePrefixedNovelPath(chapterPath)?.second ?: chapterPath
        val pJson = JSONObject.quote(cleanPath)
        val callJs = """
            (async function() {
                var target = __zenkaiResolveTarget();
                var fn = (target && typeof target.parseChapter === 'function' ? target.parseChapter.bind(target) : null)
                    || (target && typeof target.getHtmlContent === 'function' ? target.getHtmlContent.bind(target) : null)
                    || (typeof parseChapter === 'function' ? parseChapter : null);
                if (!fn) return '';
                var html = await fn($pJson);
                return String(html || '');
            })();
        """.trimIndent()
        val rawHtml = executeQuickJsScript(plugin.id, plugin.sourceUrl, plugin.scriptCode, callJs)
            ?.takeIf { it.isNotBlank() } ?: return null
        val doc = Jsoup.parse(rawHtml)
        doc.select("script, style, noscript").remove()
        val paragraphs = doc.select("p, h1, h2, h3, h4, li, div")
            .filter { el -> el.tagName() != "div" || el.selectFirst("p, h1, h2, h3, h4, li, div") == null }
            .map { it.text().trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { doc.text().split(Regex("""\n+""")).map { it.trim() }.filter { it.isNotBlank() } }
        if (paragraphs.isEmpty()) return null
        return NovelChapterContent(
            novelSlug = novelSlug,
            chapterSlug = chapterPath,
            title = cleanPath.substringAfterLast("/").replace("-", " ").ifBlank { "Chapter" },
            paragraphs = paragraphs
        )
    }

    // ── Manga JS Plugin Execution ──────────────────────────────────────────────

    private fun prefixMangaPath(pluginId: String, rawPath: String): String =
        if (rawPath.startsWith("jsmanga:")) rawPath else "jsmanga:$pluginId::$rawPath"

    fun parsePrefixedMangaPath(prefixed: String): Pair<String, String>? {
        if (!prefixed.startsWith("jsmanga:")) return null
        val body = prefixed.removePrefix("jsmanga:")
        val idx = body.indexOf("::")
        if (idx <= 0) return null
        return body.substring(0, idx) to body.substring(idx + 2)
    }

    private fun mapJsMangaList(rawJson: String?, pluginId: String, sourceId: String): List<MangaCard> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val objOrArr = runCatching {
            val trimmed = rawJson.trimStart()
            if (trimmed.startsWith("{")) JSONObject(trimmed).optJSONArray("list") ?: JSONObject(trimmed).optJSONArray("items")
            else JSONArray(trimmed)
        }.getOrNull() ?: return emptyList()
        val out = mutableListOf<MangaCard>()
        for (i in 0 until objOrArr.length()) {
            val o = objOrArr.optJSONObject(i) ?: continue
            val name = o.optString("name").ifBlank { o.optString("title") }.trim()
            val path = o.optString("link").ifBlank { o.optString("url") }.ifBlank { o.optString("path") }.ifBlank { o.optString("id") }.trim()
            if (name.isBlank() || path.isBlank()) continue
            out += MangaCard(
                id = prefixMangaPath(pluginId, path),
                title = name,
                poster = o.optString("imageUrl").ifBlank { o.optString("cover") }.ifBlank { o.optString("poster") }.takeIf { it.isNotBlank() },
                type = o.optString("type").ifBlank { "Manga" },
                chapter = o.optString("latestChapter").takeIf { it.isNotBlank() },
                source = sourceId,
                description = o.optString("description").takeIf { it.isNotBlank() }
            )
        }
        return out
    }

    suspend fun fetchPopularManga(plugin: InstalledExtensionPlugin, page: Int = 1): List<MangaCard> {
        if (plugin.scriptCode.isBlank()) return emptyList()
        val callJs = """
            (async function() {
                var target = __zenkaiResolveTarget();
                var fn = (target && typeof target.getPopular === 'function' ? target.getPopular.bind(target) : null)
                    || (target && typeof target.popularManga === 'function' ? target.popularManga.bind(target) : null)
                    || (target && typeof target.getPopularManga === 'function' ? target.getPopularManga.bind(target) : null)
                    || (target && typeof target.latestUpdates === 'function' ? target.latestUpdates.bind(target) : null)
                    || (typeof popularManga === 'function' ? popularManga : null)
                    || (typeof getPopular === 'function' ? getPopular : null);
                if (!fn) return '[]';
                var list = await fn($page);
                return JSON.stringify(list || []);
            })();
        """.trimIndent()
        val res = executeQuickJsScript(plugin.id, plugin.sourceUrl, plugin.scriptCode, callJs)
        return mapJsMangaList(res, plugin.id, plugin.serverId)
    }

    suspend fun searchManga(plugin: InstalledExtensionPlugin, query: String, page: Int = 1): List<MangaCard> {
        if (plugin.scriptCode.isBlank()) return emptyList()
        val qJson = JSONObject.quote(query)
        val callJs = """
            (async function() {
                var target = __zenkaiResolveTarget();
                var fn = (target && typeof target.search === 'function' ? function(q, p) { return target.search(q, p, []); } : null)
                    || (target && typeof target.searchManga === 'function' ? target.searchManga.bind(target) : null)
                    || (target && typeof target.search === 'function' ? target.search.bind(target) : null)
                    || (typeof searchManga === 'function' ? searchManga : null)
                    || (typeof search === 'function' ? search : null);
                if (!fn) return '[]';
                var list = await fn($qJson, $page);
                return JSON.stringify(list || []);
            })();
        """.trimIndent()
        val res = executeQuickJsScript(plugin.id, plugin.sourceUrl, plugin.scriptCode, callJs)
        return mapJsMangaList(res, plugin.id, plugin.serverId)
    }

    suspend fun fetchMangaDetailAndChapters(
        plugin: InstalledExtensionPlugin,
        mangaId: String
    ): Pair<MangaInfo, List<MangaChapter>>? {
        if (plugin.scriptCode.isBlank()) return null
        val cleanPath = parsePrefixedMangaPath(mangaId)?.second ?: mangaId
        val pJson = JSONObject.quote(cleanPath)
        val callJs = """
            (async function() {
                var target = __zenkaiResolveTarget();
                var dFn = (target && typeof target.getMangaDetail === 'function' ? target.getMangaDetail.bind(target) : null)
                    || (target && typeof target.getDetail === 'function' ? target.getDetail.bind(target) : null)
                    || (target && typeof target.parseManga === 'function' ? target.parseManga.bind(target) : null)
                    || (typeof getMangaDetail === 'function' ? getMangaDetail : null)
                    || (typeof parseManga === 'function' ? parseManga : null);
                if (!dFn) return '';
                var detail = await dFn($pJson);
                if (!detail) return '';
                var chFn = (target && typeof target.getChapterList === 'function' ? target.getChapterList.bind(target) : null)
                    || (typeof getChapterList === 'function' ? getChapterList : null);
                if (chFn && (!Array.isArray(detail.chapters) || detail.chapters.length === 0)) {
                    detail.chapters = await chFn($pJson);
                }
                return JSON.stringify(detail);
            })();
        """.trimIndent()
        val raw = executeQuickJsScript(plugin.id, plugin.sourceUrl, plugin.scriptCode, callJs) ?: return null
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val title = o.optString("name").ifBlank { o.optString("title") }.trim()
        if (title.isBlank()) return null

        val genres = mutableListOf<String>()
        when (val gVal = o.opt("genre") ?: o.opt("genres")) {
            is JSONArray -> for (i in 0 until gVal.length()) gVal.optString(i).takeIf { it.isNotBlank() }?.let { genres += it }
            is String -> gVal.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { genres += it }
        }
        val authors = o.optString("author").takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList()
        val chs = mutableListOf<MangaChapter>()
        o.optJSONArray("chapters")?.let { chArr ->
            for (i in 0 until chArr.length()) {
                val co = chArr.optJSONObject(i) ?: continue
                val cTitle = co.optString("name").ifBlank { co.optString("title") }.trim().ifBlank { null }
                val cUrl = co.optString("url").ifBlank { co.optString("path") }.ifBlank { co.optString("id") }.trim()
                if (cUrl.isBlank()) continue
                val num = co.optString("chapterNumber").ifBlank { co.optString("number") }.trim()
                    .ifBlank { Regex("""\d+(?:\.\d+)?""").find(cTitle.orEmpty())?.value ?: "${i + 1}" }
                chs += MangaChapter(
                    number = num,
                    title = cTitle,
                    chapterId = prefixMangaPath(plugin.id, cUrl),
                    releaseDate = co.optString("dateUpload").ifBlank { co.optString("releaseDate") }.takeIf { it.isNotBlank() },
                    url = cUrl,
                    source = plugin.serverId
                )
            }
        }
        val info = MangaInfo(
            id = prefixMangaPath(plugin.id, cleanPath),
            title = title,
            poster = o.optString("imageUrl").ifBlank { o.optString("cover") }.ifBlank { o.optString("poster") }.takeIf { it.isNotBlank() },
            description = o.optString("description").ifBlank { o.optString("summary") },
            type = "Manga",
            status = o.optString("status").takeIf { it.isNotBlank() },
            genres = genres,
            source = plugin.serverId,
            totalChapters = chs.size,
            authors = authors
        )
        return info to chs
    }

    suspend fun fetchMangaChapterPages(
        plugin: InstalledExtensionPlugin,
        chapterId: String
    ): List<String> {
        if (plugin.scriptCode.isBlank()) return emptyList()
        val cleanPath = parsePrefixedMangaPath(chapterId)?.second ?: chapterId
        val pJson = JSONObject.quote(cleanPath)
        val callJs = """
            (async function() {
                var target = __zenkaiResolveTarget();
                var fn = (target && typeof target.getPageList === 'function' ? target.getPageList.bind(target) : null)
                    || (target && typeof target.getChapterPages === 'function' ? target.getChapterPages.bind(target) : null)
                    || (typeof getPageList === 'function' ? getPageList : null)
                    || (typeof getChapterPages === 'function' ? getChapterPages : null);
                if (!fn) return '[]';
                var pages = await fn($pJson);
                return JSON.stringify(Array.isArray(pages) ? pages : []);
            })();
        """.trimIndent()
        val raw = executeQuickJsScript(plugin.id, plugin.sourceUrl, plugin.scriptCode, callJs) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val pages = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val el = arr.opt(i)
            val u = when (el) {
                is String -> el.trim()
                is JSONObject -> el.optString("url").ifBlank { el.optString("imageUrl") }.ifBlank { el.optString("src") }.trim()
                else -> ""
            }
            if (u.startsWith("http", ignoreCase = true)) pages += u
        }
        return pages
    }

    private val jsoupDocCache = object : java.util.LinkedHashMap<String, org.jsoup.nodes.Document>(6, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, org.jsoup.nodes.Document>?): Boolean = size > 4
    }

    private fun getCachedJsoupDoc(html: String): org.jsoup.nodes.Document {
        if (html.length > 2 * 1024 * 1024) return Jsoup.parse(html)
        synchronized(jsoupDocCache) {
            jsoupDocCache[html]?.let { return it }
            val parsed = Jsoup.parse(html)
            jsoupDocCache[html] = parsed
            return parsed
        }
    }

    private fun elementToDomPath(el: org.jsoup.nodes.Element): String {
        val indices = ArrayList<Int>()
        var cur: org.jsoup.nodes.Element? = el
        while (cur?.parent() != null) {
            indices += cur.elementSiblingIndex()
            cur = cur.parent()
        }
        return indices.reversed().joinToString(".")
    }

    private fun resolveDomPath(doc: org.jsoup.nodes.Document, path: String): org.jsoup.nodes.Element? {
        if (path.isBlank()) return null
        var cur: org.jsoup.nodes.Element = doc
        for (part in path.split('.')) {
            val idx = part.toIntOrNull() ?: return null
            val children = cur.children()
            if (idx < 0 || idx >= children.size) return null
            cur = children[idx]
        }
        return cur
    }

    private fun serializeJsoupElements(
        elements: List<org.jsoup.nodes.Element>,
        attrName: String = ""
    ): String {
        val arr = JSONArray()
        val seenPaths = HashSet<String>()
        for (el in elements) {
            val path = elementToDomPath(el)
            if (!seenPaths.add(path)) continue
            val attrsObj = JSONObject()
            el.attributes().forEach { a -> attrsObj.put(a.key, a.value) }
            arr.put(JSONObject().apply {
                put("text", el.text())
                put("html", el.html())
                put("outerHtml", el.outerHtml())
                put("attrs", attrsObj)
                put("path", path)
                if (attrName.isNotBlank()) {
                    put("attr", el.attr(attrName))
                }
            })
        }
        return arr.toString()
    }

    internal fun jsoupSelectJson(html: String, selector: String, attrName: String = ""): String {
        if (html.isBlank() || selector.isBlank()) return "[]"
        return runCatching {
            val doc = getCachedJsoupDoc(html)
            serializeJsoupElements(doc.select(selector), attrName)
        }.getOrDefault("[]")
    }

    internal fun jsoupTraverseJson(html: String, pathsJson: String, op: String, selector: String = ""): String {
        if (html.isBlank()) return "[]"
        return runCatching {
            val doc = getCachedJsoupDoc(html)
            val pathArr = JSONArray(pathsJson)
            val baseEls = ArrayList<org.jsoup.nodes.Element>(pathArr.length())
            for (i in 0 until pathArr.length()) {
                resolveDomPath(doc, pathArr.optString(i))?.let { baseEls += it }
            }
            if (baseEls.isEmpty()) return@runCatching "[]"
            val cleanSel = selector.trim()
            val out = mutableListOf<org.jsoup.nodes.Element>()
            for (el in baseEls) {
                when (op) {
                    "find" -> if (cleanSel.isNotBlank()) out.addAll(el.select(cleanSel))
                    "children" -> {
                        for (c in el.children()) {
                            if (cleanSel.isBlank() || c.`is`(cleanSel)) out.add(c)
                        }
                    }
                    "filter" -> if (cleanSel.isBlank() || el.`is`(cleanSel)) out.add(el)
                    "parent" -> {
                        val p = el.parent()
                        if (p != null && p !is org.jsoup.nodes.Document && (cleanSel.isBlank() || p.`is`(cleanSel))) {
                            out.add(p)
                        }
                    }
                    "next" -> {
                        val n = el.nextElementSibling()
                        if (n != null && (cleanSel.isBlank() || n.`is`(cleanSel))) out.add(n)
                    }
                    "prev" -> {
                        val p = el.previousElementSibling()
                        if (p != null && (cleanSel.isBlank() || p.`is`(cleanSel))) out.add(p)
                    }
                    "siblings" -> {
                        for (s in el.siblingElements()) {
                            if (cleanSel.isBlank() || s.`is`(cleanSel)) out.add(s)
                        }
                    }
                }
            }
            serializeJsoupElements(out)
        }.getOrDefault("[]")
    }
}
