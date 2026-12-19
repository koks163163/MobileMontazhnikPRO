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
                    val nested = value.opt(nestedKeys.next())
                    findToken(nested)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until value.length()) {
                    findToken(value.opt(i))?.let { return it }
                }
            }
        }
        return null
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

            val payload = JSONObject()
                .put("login", login)
                .put("password", password)
                .toString()

            connection.outputStream.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()
            val parsedValue: Any? = json ?: runCatching { org.json.JSONTokener(body).nextValue() }.getOrNull()

            if (code in 200..299) {
                val token = findToken(parsedValue)
                if (token != null) AuthResult(token, "Вход выполнен.")
                else {
                    val shape = describeShape(parsedValue).take(500)
                    AuthResult(message = "HTTP $code: сервер ответил успешно, но токен не найден. Структура ответа (без значений): $shape")
                }
            } else {
                val serverMessage = json?.optString("message")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: json?.optString("detail")?.takeIf { it.isNotBlank() && it != "null" }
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
