package com.jootaanim.vcpnote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = VcpStore(applicationContext)
        setContent {
            VcpTheme {
                VcpApp(store = store)
            }
        }
    }
}
