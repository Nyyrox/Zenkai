package com.lagradost.cloudstream3.utils

import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.util.TypedValue
import android.view.View
import android.view.inputmethod.InputMethodManager

object UIHelper {
    val Int.toPx: Int
        get() = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            this.toFloat(),
            Resources.getSystem().displayMetrics
        ).toInt()

    fun hideKeyboard(view: View?) {
        val v = view ?: return
        val imm = v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(v.windowToken, 0)
    }

    fun dismissSafe(dialog: android.app.Dialog?) {
        runCatching { dialog?.dismiss() }
    }

    fun showProgress(activity: Activity?, show: Boolean) {}
}

object AppContextUtils {
    fun loadResult(
        url: String,
        apiName: String,
        startAction: String = "",
        episode: Int = 0,
        season: Int = 0
    ) {
        // Handled natively by Zenkai's PlayerScreen / MovieDetailsScreen
    }

    fun loadRepository(url: String) {}
}
