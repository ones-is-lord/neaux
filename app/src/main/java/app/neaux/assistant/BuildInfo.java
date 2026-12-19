package app.neaux.assistant;

/** Single source of the app version; read by build.sh and app/build.gradle.kts. */
final class BuildInfo {
    static final String VERSION = "0.3.5";
    static final int VERSION_CODE = 9;

    private BuildInfo() {
    }
}
