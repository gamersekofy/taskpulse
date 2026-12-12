# Keep Firebase Firestore model classes and DocumentId/ServerTimestamp annotations
-keep class com.example.wear.data.FirestoreProjectDoc { *; }
-keep class com.example.wear.data.FirestoreWorkItemDoc { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
}

# Keep Wear components invoked via Manifest / Wearable Data Layer reflection
-keep class com.example.wear.data.WatchWearListenerService { *; }
-keep class com.example.wear.liveupdates.WatchPomodoroForegroundService { *; }
-keep class com.example.wear.WatchMainActivity { *; }
-keep class com.example.wear.tiles.** { *; }
-keep class com.example.wear.complications.** { *; }
-keep class com.example.wear.TaskPulseWearApplication { *; }
-keep class com.example.wear.appfunctions.** { *; }
-keep class androidx.appfunctions.** { *; }

