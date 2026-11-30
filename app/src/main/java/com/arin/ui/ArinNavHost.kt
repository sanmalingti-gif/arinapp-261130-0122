package com.arin.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.arin.chat.ChatHistoryScreen
import com.arin.chat.ChatScreen
import com.arin.data.AppContainer
import com.arin.godmode.GodmodeScreen
import com.arin.settings.SettingsScreen

@Composable
fun ArinNavHost(container: AppContainer) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "chat") {
        composable("chat") {
            ChatScreen(
                container = container,
                onSettings = { nav.navigate("settings") },
                onGodmode = { nav.navigate("godmode") },
                onHistory = { nav.navigate("chats") }
            )
        }
        composable("chats") {
            ChatHistoryScreen(
                container = container,
                onOpen = { nav.popBackStack() },
                onBack = { nav.popBackStack() }
            )
        }
        composable("settings") {
            SettingsScreen(container = container, onBack = { nav.popBackStack() })
        }
        composable("godmode") {
            GodmodeScreen(container = container, onBack = { nav.popBackStack() })
        }
    }
}
