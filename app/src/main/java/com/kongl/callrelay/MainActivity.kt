package com.kongl.callrelay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kongl.callrelay.core.Prefs
import com.kongl.callrelay.ui.PhoneScreen
import com.kongl.callrelay.ui.RelayTheme
import com.kongl.callrelay.ui.RoleSelectScreen
import com.kongl.callrelay.ui.TabletScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        var role by mutableStateOf(Prefs.role(this))
        setContent {
            RelayTheme {
                when (role) {
                    "phone" -> PhoneScreen(onSwitchRole = {
                        Prefs.setRole(this, "")
                        role = ""
                    })
                    "tablet" -> TabletScreen(onSwitchRole = {
                        Prefs.setRole(this, "")
                        role = ""
                    })
                    else -> RoleSelectScreen(onSelected = { selected ->
                        Prefs.setRole(this, selected)
                        role = selected
                    })
                }
            }
        }
    }
}
