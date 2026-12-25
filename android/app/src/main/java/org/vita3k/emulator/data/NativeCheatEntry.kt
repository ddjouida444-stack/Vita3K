package org.vita3k.emulator.data

import androidx.annotation.Keep

@Keep
class NativeCheatEntry {
    @Keep
    var index: Int = 0

    @Keep
    var name: String = ""

    @Keep
    var enabled: Boolean = false

    @Keep
    var enabledOnBoot: Boolean = false

    @Keep
    var broken: Boolean = false

    @Keep
    var codePreview: String = ""
}
