package com.zenkai.v2

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zenkai.v2.data.AppPreferences
import com.zenkai.v2.data.ZenkaiViewModel
import com.zenkai.v2.ui.AppRoot

class MainActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppPreferences.wrapContext(newBase))
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AppPreferences.applyLocale(this)
        setContent {
            val vm: ZenkaiViewModel = viewModel()
            val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
            val forceTv = intent?.getBooleanExtra("tv_mode", false) == true
            AppRoot(vm = vm, widthSizeClass = widthSizeClass, forceTv = forceTv)
        }
    }
}
