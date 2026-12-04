package io.novelia.app.ui.main

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Stable
class MainTabBarState {
    var selectedIndex by mutableIntStateOf(0)
    var onTabAction by mutableStateOf<((index: Int, doubleClick: Boolean) -> Unit)?>(null)
}

@Stable
sealed interface MainChromeTarget {
    val key: String

    data object None : MainChromeTarget {
        override val key: String = "none"
    }

    data object Home : MainChromeTarget {
        override val key: String = "home"
    }
}
