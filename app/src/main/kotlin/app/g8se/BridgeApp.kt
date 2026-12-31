package app.g8se

import android.app.Application

class BridgeApp : Application() {
    val bridge by lazy { Bridge(this) }
}
