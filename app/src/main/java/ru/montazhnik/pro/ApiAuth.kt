package ru.montazhnik.pro

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AuthResult(val token: String? = null, val message: String)

object ApiAuth {
    private const val LOGIN_URL = "https://api.di.rt.ru/mobile/v1/auth/login/"
    private val tokenKeys = setOf("token", "access_token", "accessToken", "auth_token", "authToken")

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
                while (nestedKeys.hasNext()) {
                    findToken(value.opt(nestedKeys.next()))?.let { return it }
                }
            }
            is JSONArray -> for (i in 0 until value.length()) {
                findToken(value.opt(i))?.let { return it }
            }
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
        textField(data, "status")?.let { parts += "Статус ответа: $it" }
        textField(root, "error")?.let { parts += "Ошибка: $it" }
        textField(message, "request_id")?.let { parts += "ID запроса: $it" }
        return parts.joinToString(". ").takeIf { it.isNotBlank() }
    }

    private fun describeShape(value: Any?, depth: Int = 0): String {
        if (depth > 3) return "…"
        return when (value) {
            is JSONObject -> {
                val parts = mutableListOf<String>()
                val keys = value.keys()
                while (keys.hasNext() && parts.size < 20) {
                    val key = keys.next()
                    val child = value.opt(key)
                    val description = when (child) {
                        is JSONObject, is JSONArray -> describeShape(child, depth + 1)
                        else -> child?.javaClass?.simpleName ?: "null"
                    }
                    parts += "$key:$description"
                }
                "{${parts.joinToString(",")}}"
            }
            is JSONArray -> if (value.length() == 0) "[]" else "[${describeShape(value.opt(0), depth + 1)}]"
            else -> value?.javaClass?.simpleName ?: "null"
        }
    }

    fun login(login: String, password: String): AuthResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(LOGIN_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 20000
                doOutput = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }

            val payload = JSONObject().put("login", login).put("password", password).toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val parsed: Any? = runCatching { org.json.JSONTokener(body).nextValue() }.getOrNull()
            val json = parsed as? JSONObject

            if (code in 200..299) {
                val token = findToken(parsed)
                if (token != null) AuthResult(token, "Вход выполнен.")
                else {
                    val serverMessage = describeServerMessage(parsed)
                    AuthResult(message = if (serverMessage != null)
                        "HTTP $code. Серверное сообщение: $serverMessage"
                    else
                        "HTTP $code: токен не найден. Структура ответа: ${describeShape(parsed).take(500)}")
                }
            } else {
                val serverMessage = describeServerMessage(parsed)
                    ?: textField(json, "message")
                    ?: textField(json, "detail")
                AuthResult(message = serverMessage ?: "Сервер ответил HTTP $code. Это не ошибка TLS или подключения.")
            }
        } catch (e: java.net.UnknownHostException) {
            AuthResult(message = "Не найден адрес сервера (DNS): ${e.localizedMessage ?: "UnknownHostException"}")
        } catch (e: javax.net.ssl.SSLException) {
            AuthResult(message = "Ошибка защищённого соединения TLS: ${e.localizedMessage ?: e.javaClass.simpleName}")
        } catch (e: java.net.SocketTimeoutException) {
            AuthResult(message = "Тайм-аут соединения: сервер не ответил за отведённое время.")
        } catch (e: Exception) {
            val detail = e.localizedMessage?.take(180) ?: e.javaClass.simpleName
            AuthResult(message = "Сетевая ошибка (${e.javaClass.simpleName}): $detail")
        } finally {
            connection?.disconnect()
        }
    }
}
