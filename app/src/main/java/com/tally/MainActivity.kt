package com.tally

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import com.tally.data.db.TxnKind
import com.tally.ui.AppNav
import com.tally.ui.theme.TallyTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** 桌面图标快捷方式带进来的记账类型；消费后清空。 */
    private val shortcutKind = MutableStateFlow<TxnKind?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            handleIntent(intent)
        }
        val darkTheme = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        enableEdgeToEdge(
            statusBarStyle = if (darkTheme) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                )
            },
            navigationBarStyle = if (darkTheme) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                )
            },
        )
        val container = (application as TallyApp).container
        setContent {
            TallyTheme {
                AppNav(
                    container = container,
                    shortcutKind = shortcutKind,
                    onShortcutHandled = { shortcutKind.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val raw = intent?.getStringExtra(EXTRA_SHORTCUT_KIND) ?: return
        val kind = runCatching { TxnKind.valueOf(raw) }.getOrNull() ?: return
        shortcutKind.value = kind
        intent.removeExtra(EXTRA_SHORTCUT_KIND)
    }

    private companion object {
        const val EXTRA_SHORTCUT_KIND = "shortcut_kind"
    }
}
