package `in`.melo.data

import `in`.melo.data.preferences.AppSettings
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EightDSettingsTest {

    @Test
    fun eightDIsOffUntilItIsTurnedOn() {
        val settings = AppSettings()
        assertFalse(settings.eightDEnabled)
        // The defaults the renderer starts from, so the page opens on the sound most people want.
        assertEquals(0.75f, settings.eightDIntensity, 0.0001f)
        assertEquals(8f, settings.eightDRotationSeconds, 0.0001f)
        assertEquals(0.65f, settings.eightDReverb, 0.0001f)
        assertFalse(settings.eightDIntroSeen)
    }

    @Test
    fun theStageSurvivesSavingAndReloading() {
        val settings = AppSettings(
            eightDEnabled = true,
            eightDIntensity = 0.55f,
            eightDRotationSeconds = 12f,
            eightDReverb = 0.3f,
            eightDIntroSeen = true,
        )
        val restored = AppSettings.fromJson(JSONObject(settings.toJson().toString()))
        assertTrue(restored.eightDEnabled)
        assertEquals(0.55f, restored.eightDIntensity, 0.0001f)
        assertEquals(12f, restored.eightDRotationSeconds, 0.0001f)
        assertEquals(0.3f, restored.eightDReverb, 0.0001f)
        assertTrue(restored.eightDIntroSeen)
    }

    @Test
    fun aSavedStageOutsideTheAllowedRangeIsPulledBackIn() {
        val restored = AppSettings.fromJson(
            JSONObject("""{"eightDEnabled":true,"eightDIntensity":4.2,"eightDRotationSeconds":0.5,"eightDReverb":7.5}"""),
        )
        assertTrue(restored.eightDEnabled)
        assertEquals(1f, restored.eightDIntensity, 0.0001f)
        assertEquals(5f, restored.eightDRotationSeconds, 0.0001f)
        assertEquals(1f, restored.eightDReverb, 0.0001f)

        val tooSmall = AppSettings.fromJson(
            JSONObject("""{"eightDIntensity":0.01,"eightDRotationSeconds":900,"eightDReverb":-3}"""),
        )
        assertEquals(0.35f, tooSmall.eightDIntensity, 0.0001f)
        assertEquals(20f, tooSmall.eightDRotationSeconds, 0.0001f)
        assertEquals(0f, tooSmall.eightDReverb, 0.0001f)
    }

    @Test
    fun olderSettingsWithoutTheStageKeepTheDefaults() {
        val restored = AppSettings.fromJson(JSONObject("""{"audioNormalization":true}"""))
        assertTrue(restored.audioNormalization)
        assertFalse(restored.eightDEnabled)
        assertEquals(0.75f, restored.eightDIntensity, 0.0001f)
        assertEquals(8f, restored.eightDRotationSeconds, 0.0001f)
        assertEquals(0.65f, restored.eightDReverb, 0.0001f)
        assertFalse(restored.eightDIntroSeen)
    }
}
