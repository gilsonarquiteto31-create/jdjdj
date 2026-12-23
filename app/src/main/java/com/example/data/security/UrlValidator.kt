package com.example.data.security

import android.net.Uri
import android.util.Patterns
import java.util.Locale

sealed class UrlValidationResult {
    data class Valid(val normalizedUrl: String, val domain: String, val upgradedFromHttp: Boolean) : UrlValidationResult()
    data class Invalid(val message: String) : UrlValidationResult()
}

object UrlValidator {

    private val blockedSchemes = setOf(
        "javascript",
        "file",
        "data",
        "content",
        "blob",
        "vbscript",
        "about",
        "intent"
    )

    private val allowedExternalSchemes = setOf(
        "mailto",
        "tel",
        "sms"
    )

    fun validateUserInput(rawInput: String): UrlValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Invalid("Informe o endereço do site ou aplicativo web.")
        }

        val lower = trimmed.lowercase(Locale.ROOT)
        for (scheme in blockedSchemes) {
            if (lower.startsWith("$scheme:")) {
                return UrlValidationResult.Invalid("Este tipo de endereço não é permitido por segurança.")
            }
        }

        val upgraded = lower.startsWith("http://")
        val withScheme = when {
            lower.startsWith("https://") -> trimmed
            lower.startsWith("http://") -> "https://" + trimmed.substring("http://".length)
            trimmed.contains("://") -> return UrlValidationResult.Invalid("Apenas endereços seguros (https://) são suportados.")
            else -> "https://$trimmed"
        }

        val uri = try {
            Uri.parse(withScheme)
        } catch (_: Exception) {
            return UrlValidationResult.Invalid("Endereço inválido. Exemplo: exemplo.com")
        }

        val host = uri.host?.lowercase(Locale.ROOT)?.trim().orEmpty()
        if (host.isEmpty() || !host.contains(".") || !Patterns.DOMAIN_NAME.matcher(host).matches()) {
            return UrlValidationResult.Invalid("Domínio inválido. Exemplo: youtube.com")
        }

        if (isPrivateOrLoopbackHost(host)) {
            return UrlValidationResult.Invalid("Endereços internos ou locais não são suportados.")
        }

        val cleanDomain = host.removePrefix("www.")
        val normalized = uri.buildUpon()
            .scheme("https")
            .authority(uri.authority?.lowercase(Locale.ROOT))
            .build()
            .toString()

        return UrlValidationResult.Valid(
            normalizedUrl = normalized,
            domain = cleanDomain,
            upgradedFromHttp = upgraded
        )
    }

    fun isSafeWebNavigation(uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "https") return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        return host.isNotEmpty() && !isPrivateOrLoopbackHost(host)
    }

    fun isAllowedExternalScheme(uri: Uri?): Boolean {
        val scheme = uri?.scheme?.lowercase(Locale.ROOT) ?: return false
        return scheme in allowedExternalSchemes
    }

    fun isSameOrSubdomain(targetUri: Uri, rootDomain: String): Boolean {
        val host = targetUri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return false
        val cleanRoot = rootDomain.lowercase(Locale.ROOT).removePrefix("www.")
        return host == cleanRoot || host.endsWith(".$cleanRoot")
    }

    fun extractDomain(url: String): String {
        return try {
            Uri.parse(url).host?.lowercase(Locale.ROOT)?.removePrefix("www.").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun faviconUrl(domain: String): String {
        val safeDomain = Uri.encode(domain.trim().lowercase(Locale.ROOT))
        return "https://www.google.com/s2/favicons?domain=$safeDomain&sz=128"
    }

    private fun isPrivateOrLoopbackHost(host: String): Boolean {
        val clean = host.trim().lowercase(Locale.ROOT)
        if (clean == "localhost" || clean.endsWith(".localhost") || clean.endsWith(".local")) {
            return true
        }
        val ipv4Parts = clean.split(".")
        if (ipv4Parts.size == 4 && ipv4Parts.all { it.toIntOrNull() in 0..255 }) {
            val a = ipv4Parts[0].toInt()
            val b = ipv4Parts[1].toInt()
            return when {
                a == 10 -> true
                a == 127 -> true
                a == 0 -> true
                a == 169 && b == 254 -> true
                a == 172 && b in 16..31 -> true
                a == 192 && b == 168 -> true
                else -> false
            }
        }
        return false
    }
}
