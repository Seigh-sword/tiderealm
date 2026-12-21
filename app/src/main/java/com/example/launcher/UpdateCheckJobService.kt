package com.example.launcher

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Battery-friendly background update checker powered by Android's native JobScheduler.
 * Checks Seigh-sword/tiderealm (and trusted pinned custom profiles) periodically when
 * online, stores release metadata in TDRB binary, and posts a real Android OS notification
 * with the release changelog whenever a newer version is published.
 */
class UpdateCheckJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val ctx = applicationContext
        serviceScope.launch {
            try {
                val store = LauncherBinaryStore(ctx)
                val cfg = store.loadConfig()
                if (cfg.offlineMode || !cfg.osNotificationsEnabled) {
                    jobFinished(params, false)
                    return@launch
                }

                val currentTag = LauncherVersion.normalizeTag(BuildConfig.VERSION_NAME)
                val profiles = store.loadProfiles(currentTag, "")
                val relMap = store.loadReleasesByProfile().toMutableMap()
                val updater = GitHubUpdater(ctx, store)
                val notifier = LauncherNotifier(ctx)
                val targets = profiles.filter { it.isBuiltIn || (it.pinned && it.trustedRepo) }
                var latestNotified = cfg.lastNotifiedTag
                var foundAnyUpdate = false

                for (prof in targets) {
                    val existing = relMap[prof.id].orEmpty()
                    val res = updater.fetchReleases(prof.repo, prof.includePrereleases, existing)
                    if (res is FetchReleasesResult.Success) {
                        relMap[prof.id] = res.releases
                        val newer = res.latestRelease?.takeIf {
                            LauncherVersion.compare(it.tagName, currentTag) > 0
                        }
                        if (newer != null) {
                            val key = "${prof.id}:${newer.tagName}"
                            if (latestNotified != key) {
                                notifier.postUpdateAvailable(prof.id, prof.name, newer)
                                latestNotified = key
                                foundAnyUpdate = true

                                val existingNotifs = store.loadNotifications()
                                val item = LauncherNotification(
                                    id = "bg_${System.currentTimeMillis()}",
                                    title = "Update Available: ${newer.tagName}",
                                    body = "${prof.name} (${res.repo}) — tap to read changelog.",
                                    kind = "update"
                                )
                                store.saveNotifications((listOf(item) + existingNotifs).take(40))
                            }
                        }
                    }
                }

                store.saveReleasesByProfile(relMap)
                store.saveConfig(
                    cfg.copy(
                        lastCheckedAt = System.currentTimeMillis(),
                        lastNotifiedTag = latestNotified,
                        lastStatus = if (foundAnyUpdate) "New update found in background!" else cfg.lastStatus
                    )
                )
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        serviceScope.cancel()
        return true
    }

    companion object {
        private const val JOB_ID = 42071
        private const val INTERVAL_MS = 6L * 60L * 60L * 1000L // Every 6 hours

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            val existing = scheduler.getPendingJob(JOB_ID)
            if (existing != null) return
            val component = ComponentName(context, UpdateCheckJobService::class.java)
            val info = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(INTERVAL_MS)
                .setPersisted(true)
                .build()
            runCatching { scheduler.schedule(info) }
        }

        fun cancel(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            runCatching { scheduler.cancel(JOB_ID) }
        }
    }
}
