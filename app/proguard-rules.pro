# Keep Parcelable models
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
