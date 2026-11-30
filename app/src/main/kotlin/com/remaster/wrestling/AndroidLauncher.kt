package com.remaster.wrestling

import android.os.Bundle
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class AndroidLauncher : AndroidApplication() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = AndroidApplicationConfiguration().apply {
            useImmersiveMode = true; useAccelerometer = false; useCompass = false
            numSamples = 0; useWakelock = true
        }
        initialize(WrestlingGame(), c)
    }
}
