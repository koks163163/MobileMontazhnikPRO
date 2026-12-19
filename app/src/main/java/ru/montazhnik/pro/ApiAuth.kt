package ru.montazhnik.pro

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Macroregion(val id: String, val name: String, val code: String)
data class AuthResult(val token: String? = null, val message: String)

object ApiAuth {
    private const val BASE_URL = "https://api.di.rt.ru/mobile/v1/auth/"
    private val tokenKeys = setOf("token", "access_token", "accessToken", "auth_token", "authToken")

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Di-Platform", "android")
            setRequestProperty("Di-App-Version", "4.1.0")
        }

    private fun collectRegions(value: Any?, out: MutableList<Macroregion>) {
        when (value) {
            is JSONObject -> {
                val name = value.optString("name").trim()
                val code = value.optString("code").trim()
                val idValue = value.opt("id")
                val id = if (idValue == null || idValue == JSONObject.NULL) "" else idValue.toString()
                if (name.isNotEmpty() && name != "null" && code.isNotEmpty() && code != "null") {
                    if (out.none { it.code == code }) out += Macroregion(id, name, code)
                } else {
                    val keys = value.keys()
                    while (keys.hasNext()) collectRegions(value.opt(keys.next()), out)
                }
            }
            is JSONArray -> for (i in 0 until value.length()) collectRegions(value.opt(i), out)
        }
    }

    fun loadMacroregions(): List<Macroregion> {
        val c = open(BASE_URL + "regions/")
        try {
            c.requestMethod = "GET"
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("Список макрорегионов: HTTP $code")
            val parsed = org.json.JSONTokener(body).nextValue()
            val found = mutableListOf<Macroregion>()
            collectRegions(parsed, found)
            if (found.isEmpty()) throw IllegalStateException("Сервер вернул список макрорегионов в неизвестном формате.")
            return found.sortedBy { it.name }
        } finally {
            c.disconnect()
        }
    }

    private fun findToken(value: Any?): String? {
        when (value) {
            is JSONObject -> {
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key in tokenKeys) {
                        val candidate = value.optString(key).trim()
                        if (candidate.isNotEmpty() && candidate != "null") return candidate
                    }
                }
                val nestedKeys = value.keys()
                while (nestedKeys.hasNext()) findToken(value.opt(nestedKeys.next()))?.let { return it }
            }
            is JSONArray -> for (i in 0 until value.length()) findToken(value.opt(i))?.let { return it }
        }
        return null
    }

    private fun textField(obj: JSONObject?, key: String): String? =
        obj?.optString(key)?.trim()?.takeIf { it.isNotEmpty() && it != "null" && it != "undefined" }

    private fun describeServerMessage(value: Any?): String? {
        val root = value as? JSONObject ?: return null
        val data = root.optJSONObject("data")
        val message = data?.optJSONObject("message") ?: root.optJSONObject("message")
        val parts = mutableListOf<String>()
        textField(message, "title")?.let { parts += it }
        textField(message, "text")?.let { parts += it }
        textField(message, "status")?.let { parts += "Статус: $it" }
        textField(message, "type")?.let { parts += "Тип: $it" }
        textField(root, "error")?.let { parts += "Ошибка: $it" }
        textField(message, "request_id")?.let { parts += "ID запроса: $it" }
        return parts.joinToString(". ").takeIf { it.isNotBlank() }
    }

    fun login(login: String, password: String, regionCode: String): AuthResult {
        var c: HttpURLConnection? = null
        return try {
            c = open(BASE_URL + "login/").apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Di-Macroregion", regionCode)
            }
            val payload = JSONObject().put("login", login).put("password", password).toString()
            c.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val status = c.responseCode
            val stream = if (status in 200..299) c.inputStream else c.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val parsed = runCatching { org.json.JSONTokener(body).nextValue() }.getOrNull()
            val token = findToken(parsed)
            if (status in 200..299 && token != null) AuthResult(token, "Вход выполнен.")
            else AuthResult(message = "HTTP $status. " + (describeServerMessage(parsed) ?: "Сервер не вернул токен авторизации."))
        } catch (e: Exception) {
            AuthResult(message = "Ошибка запроса: ${e.localizedMessage ?: e.javaClass.simpleName}")
        } finally {
            c?.disconnect()
        }
    }
}
