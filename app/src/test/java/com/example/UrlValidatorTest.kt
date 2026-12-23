package com.example

import android.net.Uri
import com.example.data.catalog.WebAppCatalog
import com.example.data.security.UrlValidationResult
import com.example.data.security.UrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UrlValidatorTest {

    @Test
    fun `valid bare domain is normalized to https`() {
        val result = UrlValidator.validateUserInput("youtube.com")
        assertTrue(result is UrlValidationResult.Valid)
        val valid = result as UrlValidationResult.Valid
        assertEquals("https://youtube.com", valid.normalizedUrl)
        assertEquals("youtube.com", valid.domain)
        assertFalse(valid.upgradedFromHttp)
    }

    @Test
    fun `http url is automatically upgraded to https`() {
        val result = UrlValidator.validateUserInput("http://www.example.com/app")
        assertTrue(result is UrlValidationResult.Valid)
        val valid = result as UrlValidationResult.Valid
        assertTrue(valid.normalizedUrl.startsWith("https://"))
        assertEquals("example.com", valid.domain)
        assertTrue(valid.upgradedFromHttp)
    }

    @Test
    fun `dangerous schemes are rejected`() {
        val dangerous = listOf(
            "javascript:alert(1)",
            "file:///etc/passwd",
            "data:text/html,<script>alert(1)</script>",
            "content://com.android.contacts",
            "intent://scan/#Intent;scheme=zxing;end"
        )
        for (input in dangerous) {
            val result = UrlValidator.validateUserInput(input)
            assertTrue("Expected blocked for $input", result is UrlValidationResult.Invalid)
        }
    }

    @Test
    fun `private and loopback hosts are rejected`() {
        val internal = listOf(
            "http://localhost:8080",
            "https://127.0.0.1",
            "https://10.0.0.5",
            "https://192.168.1.1",
            "https://169.254.169.254/latest/meta-data"
        )
        for (input in internal) {
            val result = UrlValidator.validateUserInput(input)
            assertTrue("Expected blocked for $input", result is UrlValidationResult.Invalid)
        }
    }

    @Test
    fun `same domain and subdomains match root domain`() {
        assertTrue(UrlValidator.isSameOrSubdomain(Uri.parse("https://m.youtube.com/watch"), "youtube.com"))
        assertTrue(UrlValidator.isSameOrSubdomain(Uri.parse("https://youtube.com"), "youtube.com"))
        assertFalse(UrlValidator.isSameOrSubdomain(Uri.parse("https://evil-youtube.com"), "youtube.com"))
    }

    @Test
    fun `all catalog entries use valid https urls`() {
        assertTrue(WebAppCatalog.allEntries.isNotEmpty())
        for (entry in WebAppCatalog.allEntries) {
            val result = UrlValidator.validateUserInput(entry.url)
            assertTrue("Catalog entry ${entry.name} invalid: ${entry.url}", result is UrlValidationResult.Valid)
        }
    }
}
