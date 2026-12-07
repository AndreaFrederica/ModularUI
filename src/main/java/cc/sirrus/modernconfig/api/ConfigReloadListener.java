package cc.sirrus.modernconfig.api;

/** Callback notified whenever a ConfigFile is reloaded from disk. */
@FunctionalInterface
public interface ConfigReloadListener {
    void onReload(ConfigFile file);
}
