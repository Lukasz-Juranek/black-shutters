package com.lj.blackshutters

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat

/**
 * Android Auto: one big button per relay (e.g. the gate). A tap sends one pulse, the same way the
 * home-screen icon does: straight to the gateway at home, otherwise through Firebase.
 */
class CarService : CarAppService() {
    // Only Google's Android Auto may connect, except in debug builds (the desktop head unit).
    override fun createHostValidator(): HostValidator =
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        else HostValidator.Builder(applicationContext)
            .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
            .build()

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = RelaysScreen(carContext)
    }
}

private class RelaysScreen(ctx: CarContext) : Screen(ctx) {
    /** Id of the relay whose command is on its way; its button shows a spinner meanwhile. */
    private var sending: String? = null

    override fun onGetTemplate(): Template {
        val relays = Prefs.relays(carContext)
        if (relays.isEmpty()) {
            return MessageTemplate.Builder("Open Black Shutters on the phone once at home, so it can find the gate.")
                .setTitle("Black Shutters")
                .setHeaderAction(Action.APP_ICON)
                .build()
        }
        val icon = CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_gate)).build()
        val items = ItemList.Builder()
        relays.forEach { r ->
            val item = GridItem.Builder().setTitle(r.name)
            if (sending == r.id) item.setLoading(true) else item.setImage(icon, GridItem.IMAGE_TYPE_LARGE)
            item.setOnClickListener {
                if (sending != null) return@setOnClickListener
                sending = r.id
                invalidate()
                Remote.trigger(carContext, r.id, r.name, show = false) { message ->
                    sending = null
                    invalidate()
                    CarToast.makeText(carContext, message, CarToast.LENGTH_LONG).show()
                }
            }
            items.addItem(item.build())
        }
        return GridTemplate.Builder()
            .setTitle("Black Shutters")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(items.build())
            .build()
    }
}
