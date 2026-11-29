package com.arin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.arin.selffix.CreditSaver
import com.arin.ui.ArinNavHost
import com.arin.ui.theme.ArinTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CreditSaver.init(this)
        val container = (application as ArinApp).container
        setContent {
            ArinTheme {
                ArinNavHost(container = container)
            }
        }
    }
}
