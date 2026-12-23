package io.astrbot.android

import android.app.Activity
import android.app.Application
import android.os.Bundle
import io.astrbot.android.runtime.AppVisibility

class ManagerApplication : Application(), Application.ActivityLifecycleCallbacks {
    override fun onCreate() {
        super.onCreate()
        AppText.initialize(this)
        getSharedPreferences("manager", MODE_PRIVATE).edit().putBoolean("desired_NAPCAT", false).apply()
        PersonalizationStore.load(this)
        IconManager.ensure(this, PersonalizationStore.state.value.icon)
        registerActivityLifecycleCallbacks(this)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        AppText.invalidate()
    }

    override fun onActivityStarted(activity: Activity) = AppVisibility.started(activity)
    override fun onActivityStopped(activity: Activity) = AppVisibility.stopped(activity)
    override fun onActivityDestroyed(activity: Activity) = AppVisibility.stopped(activity)
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
