package com.littleblackbox.app.ui.components.liquid

import android.os.Build

internal fun isMiuixRuntimeShaderAvailable(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
