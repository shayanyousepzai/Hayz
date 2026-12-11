package com.projectx.pa.heard

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.projectx.pa.ui.heard.PickableApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Messages screen: reading messages aloud switched on or off, and which apps. */
class MessagesViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = HeardSettings(application)

    var on by mutableStateOf(settings.on)
        private set
    var accessAllowed by mutableStateOf(settings.accessAllowed())
        private set
    var picked by mutableStateOf(settings.apps)
        private set
    var waiting by mutableIntStateOf(HeardStore.inbox.count())
        private set

    /** The apps on the phone you can open, by name. The list is looked at on the phone only. */
    var apps by mutableStateOf<List<PickableApp>>(emptyList())
        private set

    /** Reads everything afresh, for example after coming back from the phone's settings. */
    fun refresh() {
        on = settings.on
        accessAllowed = settings.accessAllowed()
        picked = settings.apps
        waiting = HeardStore.inbox.count()
        if (apps.isEmpty()) {
            viewModelScope.launch {
                apps = withContext(Dispatchers.IO) {
                    val packages = getApplication<Application>().packageManager
                    val mine = getApplication<Application>().packageName
                    packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                        .map { PickableApp(it.loadLabel(packages).toString(), it.activityInfo.packageName) }
                        .filter { it.pkg != mine }
                        .distinctBy { it.pkg }
                        .sortedBy { it.label.lowercase() }
                }
            }
        }
    }

    fun switch(value: Boolean) {
        settings.on = value
        refresh()
    }

    fun pick(pkg: String, wanted: Boolean) {
        settings.apps = if (wanted) settings.apps + pkg else settings.apps - pkg
        refresh()
    }

    fun clear() {
        HeardStore.inbox.clear()
        refresh()
    }

    /** Switches reading off and forgets the choices, for Delete all data. */
    fun erase(): Boolean {
        settings.forget()
        refresh()
        return true
    }
}
