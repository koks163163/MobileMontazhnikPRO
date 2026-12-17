package ru.montazhnik.pro

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AuthResult(val token: String? = null, val message: String)

object ApiAuth {
    private const val LOGIN_URL = "https://api.di.rt.ru/mobile/v1/auth/login/"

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

            if (code in 200..299) {
                val token = json?.optString("token")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: json?.optString("access_token")?.takeIf { it.isNotBlank() && it != "null" }
                if (token != null) AuthResult(token, "Вход выполнен.")
                else AuthResult(message = "Сервер ответил без поля token. Формат ответа API нужно уточнить.")
            } else {
                val serverMessage = json?.optString("message")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: json?.optString("detail")?.takeIf { it.isNotBlank() && it != "null" }
                AuthResult(message = serverMessage ?: "Сервер отклонил вход (HTTP $code). Проверьте логин и пароль.")
            }
        } catch (_: java.net.SocketTimeoutException) {
            AuthResult(message = "Сервер не ответил вовремя. Проверьте интернет и повторите попытку.")
        } catch (_: Exception) {
            AuthResult(message = "Не удалось связаться с сервером авторизации. Проверьте подключение к интернету.")
        } finally {
            connection?.disconnect()
        }
    }
}
