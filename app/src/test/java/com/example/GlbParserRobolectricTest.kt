package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.avatar.GlbParser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlbParserRobolectricTest {

    @Test
    fun `bundled zak_avatar glb parses with articulated nodes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val model = context.assets.open("models/zak_avatar.glb").use { stream ->
            GlbParser.parse(stream).getOrThrow()
        }
        assertFalse(model.isFallbackPlaceholder)
        val names = model.nodes.map { it.name }.toSet()
        assertTrue(names.contains("Head"))
        assertTrue(names.contains("Torso"))
        assertTrue(names.contains("Jaw"))
        assertTrue(names.contains("LeftEye"))
        assertTrue(names.contains("RightEye"))
        assertTrue(model.totalTriangles > 1000)
    }
}
