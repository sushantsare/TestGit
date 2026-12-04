package com.sushant.videoplayer

import leakcanary.LeakCanary

/** Debug builds only (called by name from VpApp). LeakCanary keeps watching for leaks (audit T5), but it must not
 *  open its own storage-permission screen: on a monkey run that screen sits without focus and shows up as an ANR. */
object DebugSetup {
    @JvmStatic fun run() {
        LeakCanary.config = LeakCanary.config.copy(requestWriteExternalStoragePermission = false)
    }
}
