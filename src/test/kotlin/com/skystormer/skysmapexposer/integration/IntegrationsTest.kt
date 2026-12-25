package com.skystormer.skysmapexposer.integration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IntegrationsTest {

    private class FakeIntegration(
        override val id: String,
        private val detected: Boolean,
        override val kind: IntegrationKind = IntegrationKind.CLIENT_MOD,
        private val failDetect: Boolean = false,
    ) : MapExposerIntegration {
        override val displayName = id
        override val description = "desc"
        override fun isDetected(): Boolean {
            if (failDetect) throw IllegalStateException("boom")
            return detected
        }
    }

    @Test
    fun `register deduplicates by id and separates detected from unsupported`() {
        Integrations.resetForTest()
        try {
            assertTrue(Integrations.register(FakeIntegration("alpha", detected = true)))
            assertFalse(Integrations.register(FakeIntegration("alpha", detected = false)))
            assertTrue(Integrations.register(FakeIntegration("beta", detected = false, kind = IntegrationKind.SERVER_PLUGIN)))
            assertTrue(Integrations.register(FakeIntegration("gamma", detected = true, failDetect = true)))

            assertEquals(listOf("alpha", "beta", "gamma"), Integrations.all().map { it.id })
            assertEquals(listOf("alpha"), Integrations.detected().map { it.id })
            assertEquals(listOf("beta", "gamma"), Integrations.notDetected().map { it.id })
        } finally {
            Integrations.resetForTest()
        }
    }
}
