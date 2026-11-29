package org.localpairer;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/** Installs process-wide settings before any activity starts. */
public class PairerApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AndroidTlsPolicy.install(this);
        BiometricLock.resetForProcess(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityStarted(Activity activity) {
                BiometricLock.onActivityStarted();
            }

            @Override
            public void onActivityStopped(Activity activity) {
                BiometricLock.onActivityStopped();
            }

            @Override public void onActivityCreated(Activity activity, Bundle state) { }
            @Override public void onActivityResumed(Activity activity) { }
            @Override public void onActivityPaused(Activity activity) { }
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
            @Override public void onActivityDestroyed(Activity activity) { }
        });
    }
}
