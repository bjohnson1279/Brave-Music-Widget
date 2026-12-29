package com.bravemusicwidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView

class SetupActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)
        findViewById<View>(R.id.grant_access).setOnClickListener { openAccessSettings() }
        findViewById<View>(R.id.app_info).setOnClickListener {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }
        val widgets = AppWidgetManager.getInstance(this)
        findViewById<View>(R.id.add_widget).apply {
            visibility = if (widgets.isRequestPinAppWidgetSupported) View.VISIBLE else View.GONE
            setOnClickListener {
                widgets.requestPinAppWidget(ComponentName(context, MusicWidgetProvider::class.java), null, null)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = BraveMedia.hasAccess(this)
        findViewById<TextView>(R.id.access_status).setText(if (granted) R.string.status_on else R.string.status_off)
        MusicWidgetProvider.updateAll(this)
    }

    private fun openAccessSettings() {
        val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        // Android 11+ can open this app's own switch; some makers leave that page out.
        val detail = Intent("android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS").putExtra(
            "android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME",
            BraveMedia.listenerComponent(this).flattenToString(),
        )
        try {
            startActivity(detail)
        } catch (_: ActivityNotFoundException) {
            startActivity(list)
        }
    }
}
