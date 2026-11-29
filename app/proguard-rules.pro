# SceneView / Filament, Hilt and Room supply consumer rules in their artifacts.
# WorkManager persists this class name across app updates and instantiates its constructor.
-keep class com.dwellora.app.core.background.WorkspaceCareWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
