package io.github.quezka.herald

import android.speech.SpeechRecognizer
import io.github.quezka.herald.infra.audio.heardOnError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeardOnErrorTest {
    @Test fun `no match drops the partial so a ring tone is not an answer`() = assertNull(heardOnError(SpeechRecognizer.ERROR_NO_MATCH, "tu"))

    @Test fun `lost service keeps what was heard`() = assertEquals("va bene", heardOnError(11, "va bene"))
}
